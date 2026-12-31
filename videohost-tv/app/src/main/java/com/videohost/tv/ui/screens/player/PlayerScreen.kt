package com.videohost.tv.ui.screens.player

import android.net.Uri
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.PlayerView
import com.videohost.tv.BuildConfig
import com.videohost.tv.R
import com.videohost.tv.data.api.MarkUpdateRequest
import com.videohost.tv.data.api.VideoHostRepository
import com.videohost.tv.data.api.WatchProgressUpdate
import com.videohost.tv.ui.components.PlayerActionMenu
import com.videohost.tv.ui.theme.UTubeColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.net.URLEncoder

val PLAYBACK_SPEEDS = floatArrayOf(0.5f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

enum class MarkField { WATCHED, FAVORITE }

private fun subtitleLanguagesFor(target: PlaybackTarget, index: Int): List<String> {
    val langs = target.allVideoSubtitleLanguages.getOrNull(index)
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        ?.distinct()
        ?: emptyList()
    if (langs.isNotEmpty()) return langs
    val hasSubs = target.allVideoHasSubtitles.getOrNull(index) == true
    return if (hasSubs) listOf("ru") else emptyList()
}

@Composable
fun PlayerScreen(repo: VideoHostRepository, target: PlaybackTarget, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val initialIndex = remember { target.allVideoIds.indexOf(target.videoId).coerceAtLeast(0) }
    var currentPlayer by remember { mutableStateOf<ExoPlayer?>(null) }
    var currentIndex by remember { mutableStateOf(initialIndex) }
    var currentVideoId by remember { mutableStateOf(target.videoId) }
    var currentTitle by remember {
        mutableStateOf(target.allVideoTitles.getOrNull(initialIndex) ?: "")
    }
    var subtitleLanguages by remember { mutableStateOf(subtitleLanguagesFor(target, initialIndex)) }
    // null = subtitles off; otherwise ISO language code ("ru", "en", ...).
    var subtitleMode by remember { mutableStateOf<String?>(null) }
    var speedIdx by remember { mutableStateOf(1) }
    var speedOverlay by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var lastInteraction by remember { mutableStateOf(System.currentTimeMillis()) }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(0L) }
    var isBuffering by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var watched by remember { mutableStateOf(false) }
    var favorite by remember { mutableStateOf(false) }
    var myWatched by remember { mutableStateOf(false) }
    var myFavorite by remember { mutableStateOf(false) }
    var autoplayNext by remember { mutableStateOf(true) }
    var showActionMenu by remember { mutableStateOf(false) }
    val retryFocus = remember { FocusRequester() }

    // ── Continuous seek state (long-press LEFT/RIGHT) ───────────────────
    var seekDirection by remember { mutableStateOf(0) }
    var seekDeltaSec by remember { mutableStateOf(10) }
    var seekIndicatorVisible by remember { mutableStateOf(false) }
    var seekIndicatorDirection by remember { mutableStateOf(0) }
    var continuousSeekStarted by remember { mutableStateOf(false) }
    var pressedSeekDirection by remember { mutableStateOf(0) }
    var seekHoldJob by remember { mutableStateOf<Job?>(null) }
    var hideIndicatorJob by remember { mutableStateOf<Job?>(null) }

    // ── Long-press OK state (opens the action menu) ─────────────────────
    var centerDown by remember { mutableStateOf(false) }
    var centerLongPressed by remember { mutableStateOf(false) }
    var centerHoldJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(currentVideoId) {
        try {
            val mark = repo.getApi().getMarks(currentVideoId)
            watched = mark.watched
            favorite = mark.favorite
            myWatched = mark.myWatched
            myFavorite = mark.myFavorite
        } catch (_: Exception) {
            watched = false
            favorite = false
            myWatched = false
            myFavorite = false
        }
    }

    fun toggleMark(field: MarkField) {
        val newValue = when (field) {
            MarkField.WATCHED -> !myWatched
            MarkField.FAVORITE -> !myFavorite
        }
        when (field) {
            MarkField.WATCHED -> { myWatched = newValue; watched = watched || newValue }
            MarkField.FAVORITE -> { myFavorite = newValue; favorite = favorite || newValue }
        }
        scope.launch {
            try {
                val api = repo.getApi()
                val updated = api.putMarks(
                    currentVideoId,
                    MarkUpdateRequest(
                        watched = if (field == MarkField.WATCHED) newValue else null,
                        favorite = if (field == MarkField.FAVORITE) newValue else null,
                    ),
                )
                watched = updated.watched
                favorite = updated.favorite
                myWatched = updated.myWatched
                myFavorite = updated.myFavorite
            } catch (_: Exception) {
                when (field) {
                    MarkField.WATCHED -> { myWatched = !newValue; watched = watched && !newValue }
                    MarkField.FAVORITE -> { myFavorite = !newValue; favorite = favorite && !newValue }
                }
            }
        }
    }

    fun cycleSubtitles() {
        val options: List<String?> = listOf<String?>(null) + subtitleLanguages
        val current = options.indexOf(subtitleMode).coerceAtLeast(0)
        subtitleMode = options[(current + 1) % options.size]
    }

    fun cycleSpeed() {
        speedIdx = (speedIdx + 1) % PLAYBACK_SPEEDS.size
        scope.launch { repo.setPlaybackSpeed(target.playlistId, PLAYBACK_SPEEDS[speedIdx]) }
    }

    LaunchedEffect(Unit) {
        autoplayNext = repo.getAutoplayNext()
        val saved = repo.getPlaybackSpeed(target.playlistId)
        val idx = PLAYBACK_SPEEDS.indexOfFirst { kotlin.math.abs(it - saved) < 0.01f }
        if (idx >= 0) speedIdx = idx
    }

    LaunchedEffect(lastInteraction, controlsVisible, isPlaying) {
        while (true) {
            delay(1000)
            if (System.currentTimeMillis() - lastInteraction > 5000 && isPlaying && !showActionMenu && playerError == null) {
                controlsVisible = false
                speedOverlay = false
            }
        }
    }

    LaunchedEffect(currentPlayer) {
        while (true) {
            delay(500)
            currentPlayer?.let {
                positionMs = it.currentPosition
                durationMs = it.duration.takeIf { d -> d > 0 } ?: 0L
                isPlaying = it.isPlaying
            }
        }
    }

    LaunchedEffect(speedIdx, currentPlayer) {
        currentPlayer?.let { it.playbackParameters = it.playbackParameters.withSpeed(PLAYBACK_SPEEDS[speedIdx]) }
    }

    // Apply subtitle selection in-place (no player rebuild needed).
    LaunchedEffect(subtitleMode, subtitleLanguages, currentPlayer) {
        currentPlayer?.let { player ->
            (player.trackSelector as? DefaultTrackSelector)?.let { ts ->
                ts.parameters = ts.buildUponParameters()
                    .setPreferredTextLanguage(subtitleMode ?: subtitleLanguages.firstOrNull() ?: "ru")
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, subtitleMode == null)
                    .build()
            }
        }
    }

    fun cancelSeekHold() {
        seekHoldJob?.cancel(); seekHoldJob = null
        hideIndicatorJob?.cancel(); hideIndicatorJob = null
        seekDirection = 0
        seekDeltaSec = 10
        continuousSeekStarted = false
        pressedSeekDirection = 0
        seekIndicatorVisible = false
    }

    fun startSeekHold(direction: Int) {
        if (pressedSeekDirection == direction) return
        if (pressedSeekDirection != 0) {
            seekHoldJob?.cancel()
            seekDirection = 0
            continuousSeekStarted = false
        }
        pressedSeekDirection = direction
        continuousSeekStarted = false
        seekDeltaSec = 10
        seekHoldJob?.cancel()
        seekHoldJob = scope.launch {
            delay(400)
            continuousSeekStarted = true
            seekIndicatorDirection = direction
            seekIndicatorVisible = true
            seekDirection = direction
        }
    }

    fun endSeekHold(direction: Int) {
        if (pressedSeekDirection != direction) return
        val wasContinuous = continuousSeekStarted
        pressedSeekDirection = 0
        seekHoldJob?.cancel(); seekHoldJob = null
        seekDirection = 0
        if (!wasContinuous) {
            currentPlayer?.let { p ->
                val newPos = if (direction < 0) {
                    (p.currentPosition - 10_000).coerceAtLeast(0)
                } else {
                    (p.currentPosition + 10_000).coerceAtMost(p.duration.coerceAtLeast(0))
                }
                p.seekTo(newPos)
                positionMs = newPos
            }
            seekIndicatorDirection = direction
            seekIndicatorVisible = true
        }
        hideIndicatorJob?.cancel()
        hideIndicatorJob = scope.launch {
            delay(500)
            seekIndicatorVisible = false
            continuousSeekStarted = false
            seekDeltaSec = 10
        }
    }

    var switchToRef: ((Int) -> Unit)? = null

    suspend fun buildPlayer(videoId: String, langs: List<String>, mode: String?): ExoPlayer {
        playerError = null
        val baseUrl = repo.getServerUrl()
        val sessionCookie = repo.getSessionCookie()
        val requestHeaders = mutableMapOf(
            "User-Agent" to "UTube/${BuildConfig.VERSION_NAME}",
        )
        if (sessionCookie.isNotEmpty()) {
            requestHeaders["Cookie"] = "vh_session=$sessionCookie"
        }
        val httpFactory = OkHttpDataSource.Factory(okhttp3.OkHttpClient.Builder().build()).apply {
            setDefaultRequestProperties(requestHeaders)
        }
        val dsFactory = DefaultDataSource.Factory(context, httpFactory)
        val streamUrl = "$baseUrl/api/videos/$videoId/stream"

        val mediaItemBuilder = MediaItem.Builder().setUri(streamUrl).setMimeType("video/mp4")
        if (langs.isNotEmpty()) {
            val configs = langs.map { lang ->
                val encodedLang = URLEncoder.encode(lang, "UTF-8")
                val label = when (lang) {
                    "ru" -> context.getString(R.string.player_subtitles_ru)
                    "en" -> context.getString(R.string.player_subtitles_en)
                    else -> lang.uppercase()
                }
                MediaItem.SubtitleConfiguration.Builder(
                    Uri.parse("$baseUrl/api/videos/$videoId/subtitles?lang=$encodedLang")
                )
                    .setMimeType(MimeTypes.TEXT_VTT)
                    .setLanguage(lang)
                    .setLabel(label)
                    .build()
            }
            mediaItemBuilder.setSubtitleConfigurations(configs)
        }
        val mediaItem = mediaItemBuilder.build()

        val trackSelector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setPreferredTextLanguage(mode ?: langs.firstOrNull() ?: "ru")
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, mode == null)
                .build()
        }
        val mediaSource = DefaultMediaSourceFactory(dsFactory).createMediaSource(mediaItem)
        val player = ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dsFactory))
            .build()
        player.setMediaSource(mediaSource)
        player.prepare()
        player.playWhenReady = true
        isBuffering = true
        player.playbackParameters = player.playbackParameters.withSpeed(PLAYBACK_SPEEDS[speedIdx])
        var endedHandled = false
        player.addListener(object : Player.Listener {
            override fun onPlayerError(e: androidx.media3.common.PlaybackException) {
                android.util.Log.e("UTube", "Player error: $videoId", e)
                isBuffering = false
                playerError = e.message ?: context.getString(R.string.player_error_title)
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (currentPlayer !== player) return
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_ENDED && !endedHandled) {
                    endedHandled = true
                    scope.launch {
                        try {
                            val api = repo.getApi()
                            api.putProgress(
                                videoId,
                                WatchProgressUpdate(
                                    (player.duration.takeIf { it > 0 } ?: 0L) / 1000f,
                                    player.duration.takeIf { it > 0 }?.let { it / 1000f },
                                ),
                            )
                            api.deleteProgress(videoId)
                            val updated = api.putMarks(videoId, MarkUpdateRequest(watched = true))
                            if (currentVideoId == videoId) {
                                watched = updated.watched
                                myWatched = updated.myWatched
                            }
                        } catch (_: Exception) {
                            try { repo.getApi().deleteProgress(videoId) } catch (_: Exception) {}
                        }
                        if (currentPlayer !== player) return@launch
                        if (autoplayNext) {
                            val n = currentIndex + 1
                            if (n < target.allVideoIds.size) {
                                switchToRef?.invoke(n)
                            } else {
                                onClose()
                            }
                        } else {
                            player.playWhenReady = false
                        }
                    }
                }
            }
        })
        scope.launch {
            try {
                val p = repo.getApi().getProgress(videoId)
                if (p.positionSec > 5f) player.seekTo((p.positionSec * 1000).toLong())
            } catch (_: Exception) {
            }
        }
        scope.launch {
            while (true) {
                delay(5000)
                if (currentPlayer !== player || player.playbackState == Player.STATE_ENDED) break
                try {
                    repo.getApi().putProgress(
                        videoId,
                        WatchProgressUpdate(
                            player.currentPosition / 1000f,
                            player.duration.takeIf { it > 0 }?.let { it / 1000f },
                        ),
                    )
                } catch (_: Exception) {
                }
            }
        }
        return player
    }

    LaunchedEffect(Unit) {
        currentPlayer = buildPlayer(currentVideoId, subtitleLanguages, subtitleMode)
    }

    fun saveProgressAndClose() {
        cancelSeekHold()
        centerHoldJob?.cancel(); centerHoldJob = null
        val vid = currentVideoId
        val pos = currentPlayer?.currentPosition?.div(1000f) ?: positionMs / 1000f
        val dur = currentPlayer?.duration?.takeIf { it > 0 }?.div(1000f)
            ?: durationMs.takeIf { it > 0 }?.div(1000f)
        val playerToRelease = currentPlayer
        currentPlayer = null
        scope.launch {
            withTimeoutOrNull(1500) {
                try {
                    repo.getApi().putProgress(vid, WatchProgressUpdate(pos, dur))
                } catch (_: Exception) {
                }
            }
            try { playerToRelease?.release() } catch (_: Exception) {}
            onClose()
        }
    }

    fun switchTo(idx: Int) {
        if (idx < 0 || idx >= target.allVideoIds.size) return
        cancelSeekHold()
        centerHoldJob?.cancel(); centerHoldJob = null
        centerDown = false
        centerLongPressed = false
        playerError = null
        currentIndex = idx
        val newId = target.allVideoIds[idx]
        currentVideoId = newId
        currentTitle = target.allVideoTitles.getOrNull(idx) ?: ""
        val newLangs = subtitleLanguagesFor(target, idx)
        val newMode = subtitleMode?.takeIf { it in newLangs }
        subtitleLanguages = newLangs
        subtitleMode = newMode
        currentPlayer?.release()
        currentPlayer = null
        scope.launch { currentPlayer = buildPlayer(newId, newLangs, newMode) }
    }
    switchToRef = { idx -> switchTo(idx) }

    fun retryPlayback() {
        playerError = null
        val vid = currentVideoId
        val langs = subtitleLanguages
        val mode = subtitleMode
        currentPlayer?.release()
        currentPlayer = null
        scope.launch { currentPlayer = buildPlayer(vid, langs, mode) }
    }

    fun fmt(ms: Long): String {
        if (ms <= 0) return "0:00"
        val s = ms / 1000
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "$h:${m.toString().padStart(2, '0')}:${sec.toString().padStart(2, '0')}"
        else "$m:${sec.toString().padStart(2, '0')}"
    }

    LaunchedEffect(seekDirection, currentPlayer) {
        if (seekDirection == 0) return@LaunchedEffect
        val player = currentPlayer ?: return@LaunchedEffect
        var tickCount = 0
        while (seekDirection != 0) {
            val delta = seekDeltaSec * 1000L * seekDirection
            val newPos = (player.currentPosition + delta).coerceIn(0, player.duration.coerceAtLeast(0))
            player.seekTo(newPos)
            positionMs = newPos
            lastInteraction = System.currentTimeMillis()
            tickCount++
            if (tickCount % 5 == 0 && seekDeltaSec < 30) {
                seekDeltaSec = (seekDeltaSec + 10).coerceAtMost(30)
            }
            if (newPos <= 0 && seekDirection < 0) break
            if (newPos >= player.duration && seekDirection > 0 && player.duration > 0) break
            delay(200)
        }
    }

    LaunchedEffect(playerError) {
        if (playerError != null) {
            try { retryFocus.requestFocus() } catch (_: Exception) {}
        }
    }

    val hasSubsNow = currentIndex >= 0 && currentIndex < target.allVideoHasSubtitles.size &&
        (target.allVideoHasSubtitles[currentIndex] || subtitleLanguages.isNotEmpty())
    val subtitleValueLabel = when (subtitleMode) {
        null -> stringResource(R.string.player_subtitles_off)
        "ru" -> stringResource(R.string.player_subtitles_ru)
        "en" -> stringResource(R.string.player_subtitles_en)
        else -> subtitleMode?.uppercase() ?: stringResource(R.string.player_subtitles_off)
    }
    val nextTitle = if (currentIndex + 1 < target.allVideoIds.size) {
        target.allVideoTitles.getOrNull(currentIndex + 1)
    } else null
    val showNextHint = autoplayNext && !nextTitle.isNullOrEmpty() && playerError == null &&
        durationMs > 0 && positionMs > 0 && durationMs - positionMs in 1..10_000

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                controlsVisible = !controlsVisible
                lastInteraction = System.currentTimeMillis()
            }
            .onPreviewKeyEvent { e ->
                // Error overlay: let focused Material buttons handle OK/Enter.
                if (playerError != null) {
                    if (e.type == KeyEventType.KeyUp && e.key == Key.Back) {
                        saveProgressAndClose()
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }
                if (showActionMenu) return@onPreviewKeyEvent false

                // D-pad LEFT/RIGHT: seek, hold accelerates.
                if (e.key == Key.DirectionLeft || e.key == Key.DirectionRight) {
                    lastInteraction = System.currentTimeMillis()
                    controlsVisible = true
                    val dir = if (e.key == Key.DirectionLeft) -1 else 1
                    if (e.type == KeyEventType.KeyDown) {
                        startSeekHold(dir)
                        return@onPreviewKeyEvent true
                    }
                    if (e.type == KeyEventType.KeyUp) {
                        endSeekHold(dir)
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }

                // OK/Enter: tap = play/pause, hold 550ms = actions menu.
                if (e.key == Key.DirectionCenter || e.key == Key.Enter) {
                    lastInteraction = System.currentTimeMillis()
                    controlsVisible = true
                    if (e.type == KeyEventType.KeyDown) {
                        if (!centerDown) {
                            centerDown = true
                            centerLongPressed = false
                            centerHoldJob?.cancel()
                            centerHoldJob = scope.launch {
                                delay(550)
                                centerLongPressed = true
                                centerDown = false
                                showActionMenu = true
                            }
                        }
                        return@onPreviewKeyEvent true
                    }
                    if (e.type == KeyEventType.KeyUp) {
                        centerDown = false
                        centerHoldJob?.cancel(); centerHoldJob = null
                        if (centerLongPressed) {
                            centerLongPressed = false
                            return@onPreviewKeyEvent true
                        }
                        cancelSeekHold()
                        currentPlayer?.let { it.playWhenReady = !it.playWhenReady }
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }

                if (e.type != KeyEventType.KeyUp) return@onPreviewKeyEvent false
                lastInteraction = System.currentTimeMillis()
                controlsVisible = true
                when (e.key) {
                    Key.DirectionUp -> {
                        cancelSeekHold()
                        switchTo(currentIndex - 1)
                        true
                    }
                    Key.DirectionDown -> {
                        cancelSeekHold()
                        switchTo(currentIndex + 1)
                        true
                    }
                    Key.Menu -> {
                        cancelSeekHold()
                        showActionMenu = true
                        true
                    }
                    Key.ChannelUp -> {
                        toggleMark(MarkField.WATCHED)
                        true
                    }
                    Key.ChannelDown -> {
                        toggleMark(MarkField.FAVORITE)
                        true
                    }
                    Key.Captions, Key.T -> {
                        if (hasSubsNow) cycleSubtitles()
                        true
                    }
                    Key.MediaPlay, Key.MediaPause, Key.MediaPlayPause -> {
                        currentPlayer?.let { it.playWhenReady = !it.playWhenReady }
                        true
                    }
                    Key.Back -> {
                        saveProgressAndClose()
                        true
                    }
                    else -> false
                }
            },
    ) {
        currentPlayer?.let { player ->
            AndroidView(
                factory = { ctx -> PlayerView(ctx).apply { useController = false } },
                update = { playerView -> playerView.player = player },
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (controlsVisible && !showActionMenu && playerError == null) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(UTubeColors.Scrim)
                    .padding(horizontal = 32.dp, vertical = 12.dp),
            ) {
                if (currentTitle.isNotEmpty()) {
                    Text(
                        text = currentTitle,
                        color = UTubeColors.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isPlaying) "\u23F8" else "\u25B6",
                            color = UTubeColors.TextPrimary,
                            fontSize = 22.sp,
                            modifier = Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { currentPlayer?.let { it.playWhenReady = !it.playWhenReady } },
                        )
                        Text(
                            text = "${PLAYBACK_SPEEDS[speedIdx]}x",
                            color = if (speedIdx > 1) UTubeColors.BrandRed else UTubeColors.TextPrimary,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                cycleSpeed()
                                speedOverlay = true
                            },
                        )
                        if (hasSubsNow) {
                            Text(
                                text = if (subtitleMode != null) "CC ✓" else "CC",
                                color = if (subtitleMode != null) UTubeColors.BrandRed else UTubeColors.TextMuted,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { cycleSubtitles() },
                            )
                        }
                        Text(
                            text = if (myWatched) "✓ Просм." else "✓",
                            color = if (myWatched) UTubeColors.Success else UTubeColors.TextMuted,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { toggleMark(MarkField.WATCHED) },
                        )
                        Text(
                            text = if (myFavorite) "★ Избр." else "★",
                            color = if (myFavorite) UTubeColors.Favorite else UTubeColors.TextMuted,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { toggleMark(MarkField.FAVORITE) },
                        )
                    }
                    Text(
                        text = "${fmt(positionMs)} / ${fmt(durationMs)}",
                        color = UTubeColors.TextPrimary,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                if (durationMs > 0) {
                    LinearProgressIndicator(
                        progress = { (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(4.dp).padding(top = 2.dp),
                        color = UTubeColors.BrandRed,
                        trackColor = Color.White.copy(alpha = 0.25f),
                    )
                }
                Text(
                    text = stringResource(R.string.player_hint),
                    color = UTubeColors.TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }

        if (playerError != null) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .background(UTubeColors.SurfaceVariant, RoundedCornerShape(14.dp))
                    .border(1.dp, UTubeColors.BrandRed, RoundedCornerShape(14.dp))
                    .padding(28.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.player_error_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = playerError ?: "",
                        color = UTubeColors.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { retryPlayback() },
                            modifier = Modifier.height(52.dp).focusRequester(retryFocus),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = UTubeColors.BrandRed,
                                contentColor = Color.White,
                            ),
                        ) {
                            Text(stringResource(R.string.player_retry), style = MaterialTheme.typography.labelLarge)
                        }
                        Button(
                            onClick = { saveProgressAndClose() },
                            modifier = Modifier.height(52.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = UTubeColors.Surface,
                                contentColor = UTubeColors.TextPrimary,
                            ),
                        ) {
                            Text(stringResource(R.string.player_exit), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        } else if (isBuffering) {
            CircularProgressIndicator(
                color = UTubeColors.BrandRed,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        if (showNextHint) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 32.dp, bottom = if (controlsVisible) 150.dp else 32.dp)
                    .background(UTubeColors.Scrim, RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(
                    text = stringResource(R.string.player_next_title, nextTitle ?: ""),
                    color = UTubeColors.TextPrimary,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (speedOverlay) {
            LaunchedEffect(speedOverlay) {
                delay(2000)
                speedOverlay = false
            }
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp)
                    .background(UTubeColors.Scrim, RoundedCornerShape(10.dp))
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.player_speed_overlay, PLAYBACK_SPEEDS[speedIdx].toString()),
                    color = UTubeColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        if (seekIndicatorVisible) {
            val infiniteTransition = rememberInfiniteTransition(label = "seekPulse")
            val pulseAlpha by infiniteTransition.animateFloat(
                initialValue = 0.65f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(tween(350), RepeatMode.Reverse),
                label = "seekPulseAlpha",
            )
            val indicatorAlpha = if (continuousSeekStarted) pulseAlpha else 1.0f
            val arrow = if (seekIndicatorDirection < 0) "◀◀" else "▶▶"
            Box(
                Modifier
                    .align(Alignment.Center)
                    .background(UTubeColors.Scrim, RoundedCornerShape(12.dp))
                    .padding(horizontal = 32.dp, vertical = 16.dp)
                    .alpha(indicatorAlpha),
            ) {
                Text(
                    text = "$arrow ${seekDeltaSec}s",
                    color = Color.White,
                    fontSize = 28.sp,
                )
            }
        }
    }

    if (showActionMenu) {
        PlayerActionMenu(
            isPlaying = isPlaying,
            speedLabel = "${PLAYBACK_SPEEDS[speedIdx]}x",
            subtitlesLabel = subtitleValueLabel,
            watched = myWatched,
            favorite = myFavorite,
            canGoPrevious = currentIndex > 0,
            canGoNext = currentIndex + 1 < target.allVideoIds.size,
            onPlayPause = { currentPlayer?.let { it.playWhenReady = !it.playWhenReady } },
            onCycleSpeed = { cycleSpeed() },
            onCycleSubtitles = { if (hasSubsNow) cycleSubtitles() },
            onToggleWatched = { toggleMark(MarkField.WATCHED) },
            onToggleFavorite = { toggleMark(MarkField.FAVORITE) },
            onPrevious = { switchTo(currentIndex - 1); showActionMenu = false },
            onNext = { switchTo(currentIndex + 1); showActionMenu = false },
            onDismiss = { showActionMenu = false },
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            currentPlayer?.release()
            currentPlayer = null
        }
    }
}
