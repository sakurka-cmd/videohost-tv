package com.videohost.tv.ui.screens.home

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.videohost.tv.R
import com.videohost.tv.data.api.MarkUpdateRequest
import com.videohost.tv.data.api.VideoHostApi
import com.videohost.tv.data.api.VideoHostRepository
import com.videohost.tv.data.model.AllMarksEntry
import com.videohost.tv.data.model.PlaylistFull
import com.videohost.tv.data.model.PlaylistGroup
import com.videohost.tv.data.model.VideoItem
import com.videohost.tv.data.model.WatchProgress
import com.videohost.tv.logging.AppLogger
import com.videohost.tv.ui.components.ConfirmDialog
import com.videohost.tv.ui.components.VideoContextMenu
import com.videohost.tv.ui.theme.UTubeColors
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val CARD_WIDTH_DP = 300
private const val CARD_HEIGHT_DP = 169
private const val SCREEN_H_PADDING_DP = 32

@Composable
fun HomeScreen(
    repo: VideoHostRepository,
    onPlayVideo: (
        playlistId: String?,
        videoId: String,
        allIds: List<String>,
        allTitles: List<String>,
        allHasSubtitles: List<Boolean>,
        allSubtitleLanguages: List<List<String>>,
    ) -> Unit,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var playlists by remember { mutableStateOf<List<PlaylistFull>>(emptyList()) }
    var allVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var continueWatching by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var marksMap by remember { mutableStateOf<Map<String, AllMarksEntry>>(emptyMap()) }
    var progressMap by remember { mutableStateOf<Map<String, WatchProgress>>(emptyMap()) }
    var playlistGroups by remember { mutableStateOf<List<PlaylistGroup>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var sortDesc by remember { mutableStateOf(false) }
    var hideWatched by remember { mutableStateOf(false) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var canDeleteVideos by remember { mutableStateOf(false) }
    var baseUrl by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }

    var contextMenuVideo by remember { mutableStateOf<VideoItem?>(null) }
    var pendingDeleteVideo by remember { mutableStateOf<VideoItem?>(null) }
    var pendingMarkAllPlaylist by remember { mutableStateOf<PlaylistFull?>(null) }

    LaunchedEffect(Unit) {
        sortDesc = repo.getSortDesc()
        hideWatched = repo.getHideWatched()
    }

    suspend fun loadProgress(api: VideoHostApi, vids: List<VideoItem>): Map<String, WatchProgress> =
        coroutineScope {
            try {
                val bulk = api.getMyProgress()
                return@coroutineScope bulk.progress.associate { entry ->
                    entry.videoId to WatchProgress(
                        positionSec = entry.positionSec,
                        durationSec = entry.durationSec,
                        updatedAt = entry.updatedAt,
                    )
                }
            } catch (e: Exception) {
                AppLogger.i("HomeScreen", "bulk progress unavailable: ${e.message}")
            }
            vids.chunked(8).flatMap { chunk ->
                chunk.map { v ->
                    async {
                        try {
                            val p = api.getProgress(v.id)
                            if (p.positionSec > 0f) v.id to p else null
                        } catch (_: Exception) {
                            null
                        }
                    }
                }.awaitAll()
            }.filterNotNull().toMap()
        }

    fun computeContinue(vids: List<VideoItem>, progress: Map<String, WatchProgress>): List<VideoItem> {
        return vids.mapNotNull { v ->
            val p = progress[v.id] ?: return@mapNotNull null
            val dur = p.durationSec?.takeIf { it > 0f } ?: v.duration?.takeIf { it > 0f }
            val pos = p.positionSec
            when {
                pos <= 5f -> null
                dur != null && pos >= dur * 0.95f -> null
                else -> v
            }
        }.sortedByDescending { progress[it.id]?.updatedAt ?: "" }
            .take(20)
    }

    suspend fun reloadMarks() {
        try {
            val marks = repo.getApi().getAllMarks().marks.associateBy { it.videoId }
            if (marksMap != marks) marksMap = marks
        } catch (e: Exception) {
            AppLogger.w("HomeScreen", "reloadMarks failed: ${e.message}")
        }
    }

    suspend fun loadAll(initial: Boolean, silent: Boolean = false) {
        if (initial) {
            loading = true
            error = null
        }
        try {
            baseUrl = repo.serverUrlFlow.first()
            val api = repo.getApi()
            val me = api.me()
            if (!me.isApproved) {
                error = context.getString(R.string.home_not_approved)
                loading = false
                return
            }
            canDeleteVideos = me.canDeleteVideos
            AppLogger.i("HomeScreen", "user=${me.username} role=${me.role} canDeleteVideos=${me.canDeleteVideos}")
            val pls = api.listPlaylists()
            val vids = api.listVideos()
            val groups = try {
                api.listPlaylistGroups()
            } catch (e: Exception) {
                AppLogger.w("HomeScreen", "listPlaylistGroups failed: ${e.message}")
                playlistGroups
            }
            val marks = try {
                api.getAllMarks().marks.associateBy { it.videoId }
            } catch (e: Exception) {
                AppLogger.w("HomeScreen", "getAllMarks failed: ${e.message}")
                marksMap
            }
            val progress = loadProgress(api, vids)
            val cont = computeContinue(vids, progress)

            if (playlists != pls) playlists = pls
            if (allVideos != vids) allVideos = vids
            if (playlistGroups != groups) playlistGroups = groups
            if (marksMap != marks) marksMap = marks
            if (progressMap != progress) progressMap = progress
            if (continueWatching != cont) continueWatching = cont
            error = null
            loading = false
            AppLogger.i("HomeScreen", "loaded ${pls.size} playlists, ${vids.size} videos")
        } catch (e: Exception) {
            AppLogger.e("HomeScreen", "load failed", e)
            if (!silent || allVideos.isEmpty()) {
                error = context.getString(R.string.home_loading_error, e.message ?: "—")
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadAll(initial = true)
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30000)
            if (!loading) loadAll(initial = false, silent = true)
        }
    }

    fun rowFilter(videos: List<VideoItem>): List<VideoItem> {
        var out = videos
        if (favoritesOnly) out = out.filter { marksMap[it.id]?.myFavorite == true }
        if (hideWatched) out = out.filter { marksMap[it.id]?.myWatched != true }
        return out
    }

    fun sortedPlaylistVideos(pl: PlaylistFull): List<VideoItem> {
        return if (sortDesc) {
            pl.items.sortedByDescending { it.order }.map { it.video }
        } else {
            pl.items.sortedBy { it.order }.map { it.video }
        }
    }

    fun playList(playlistId: String?, videos: List<VideoItem>, video: VideoItem) {
        val queue = videos.ifEmpty { listOf(video) }
        onPlayVideo(
            playlistId,
            video.id,
            queue.map { it.id },
            queue.map { it.title },
            queue.map { it.hasSubtitles },
            queue.map { it.subtitleLanguages },
        )
    }

    val continueFiltered = if (favoritesOnly) {
        continueWatching.filter { marksMap[it.id]?.myFavorite == true }
    } else {
        continueWatching
    }
    val recentlyFiltered = rowFilter(allVideos.take(20))
    val knownGroupIds = playlistGroups.map { it.id }.toSet()
    val ungroupedRows = playlists
        .filter { it.groupId == null || it.groupId !in knownGroupIds }
        .mapNotNull { pl ->
            val vids = rowFilter(sortedPlaylistVideos(pl))
            if (vids.isEmpty()) null else pl to vids
        }
    val groupedRows = playlistGroups.mapNotNull { g ->
        val rows = playlists.filter { it.groupId == g.id }.mapNotNull { pl ->
            val vids = rowFilter(sortedPlaylistVideos(pl))
            if (vids.isEmpty()) null else pl to vids
        }
        if (rows.isEmpty()) null else g to rows
    }
    val hasContent = continueFiltered.isNotEmpty() || recentlyFiltered.isNotEmpty() ||
        ungroupedRows.isNotEmpty() || groupedRows.isNotEmpty()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(UTubeColors.Background),
    ) {
        when {
            loading -> HomeSkeleton()
            error != null -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Text(
                        text = error ?: "",
                        color = UTubeColors.TextPrimary,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { scope.launch { loadAll(initial = true) } },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = UTubeColors.BrandRed,
                                contentColor = Color.White,
                            ),
                        ) {
                            Text(stringResource(R.string.action_retry))
                        }
                        Button(
                            onClick = onOpenSettings,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = UTubeColors.SurfaceVariant,
                                contentColor = UTubeColors.TextPrimary,
                            ),
                        ) {
                            Text(stringResource(R.string.home_server_settings))
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    repo.clearSession()
                                    onLogout()
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = UTubeColors.SurfaceVariant,
                                contentColor = UTubeColors.TextPrimary,
                            ),
                        ) {
                            Text(stringResource(R.string.home_change_account))
                        }
                    }
                }
            }
            else -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header: logo, title, brand hint, search/settings.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = SCREEN_H_PADDING_DP.dp,
                                end = SCREEN_H_PADDING_DP.dp,
                                top = 24.dp,
                                bottom = 10.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(
                            model = R.mipmap.ic_launcher,
                            contentDescription = stringResource(R.string.app_name),
                            modifier = Modifier.size(44.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.app_name),
                                color = UTubeColors.TextPrimary,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                stringResource(R.string.home_first_run_hint),
                                color = UTubeColors.TextMuted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            HeaderButton(
                                label = stringResource(R.string.action_search),
                                active = searchOpen,
                                onClick = { searchOpen = true },
                            )
                            HeaderButton(
                                label = stringResource(R.string.action_settings),
                                active = false,
                                onClick = onOpenSettings,
                            )
                        }
                    }

                    // Filter bar.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SCREEN_H_PADDING_DP.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HeaderButton(
                            label = stringResource(if (sortDesc) R.string.home_sort_new else R.string.home_sort_old),
                            active = false,
                            onClick = {
                                sortDesc = !sortDesc
                                scope.launch { repo.setSortDesc(sortDesc) }
                            },
                        )
                        HeaderToggle(
                            label = stringResource(R.string.home_hide_watched),
                            active = hideWatched,
                            onClick = {
                                hideWatched = !hideWatched
                                scope.launch { repo.setHideWatched(hideWatched) }
                            },
                        )
                        HeaderToggle(
                            label = stringResource(R.string.home_favorites),
                            active = favoritesOnly,
                            onClick = { favoritesOnly = !favoritesOnly },
                        )
                        Spacer(Modifier.weight(1f))
                        if (favoritesOnly) {
                            Text(
                                stringResource(R.string.home_favorites) + " · " + marksMap.values.count { it.myFavorite },
                                color = UTubeColors.Favorite,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.focusGroup().fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp),
                    ) {
                        if (!hasContent) {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(top = 80.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (favoritesOnly) {
                                            stringResource(R.string.home_no_favorites)
                                        } else {
                                            stringResource(R.string.home_empty)
                                        },
                                        color = UTubeColors.TextSecondary,
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                }
                            }
                        }

                        if (continueFiltered.isNotEmpty()) {
                            item {
                                VideoRow(
                                    title = stringResource(R.string.home_continue_watching),
                                    videos = continueFiltered,
                                    baseUrl = baseUrl,
                                    marksMap = marksMap,
                                    progressMap = progressMap,
                                    showProgressTime = true,
                                    onItemClick = { v -> playList(null, continueFiltered, v) },
                                    onItemLongPress = { v -> contextMenuVideo = v },
                                )
                            }
                        }

                        if (recentlyFiltered.isNotEmpty()) {
                            item {
                                VideoRow(
                                    title = stringResource(R.string.home_recently_added),
                                    videos = recentlyFiltered,
                                    baseUrl = baseUrl,
                                    marksMap = marksMap,
                                    progressMap = progressMap,
                                    onItemClick = { v -> playList(null, recentlyFiltered, v) },
                                    onItemLongPress = { v -> contextMenuVideo = v },
                                )
                            }
                        }

                        for ((pl, plVideos) in ungroupedRows) {
                            item(key = "playlist-${pl.id}") {
                                val unwatched = plVideos.count { marksMap[it.id]?.myWatched != true }
                                VideoRow(
                                    title = pl.name,
                                    videos = plVideos,
                                    baseUrl = baseUrl,
                                    marksMap = marksMap,
                                    progressMap = progressMap,
                                    onItemClick = { v -> playList(pl.id, plVideos, v) },
                                    onItemLongPress = { v -> contextMenuVideo = v },
                                    onMarkAllWatched = if (unwatched > 0) {
                                        { pendingMarkAllPlaylist = pl }
                                    } else null,
                                    unwatchedCount = unwatched,
                                )
                            }
                        }

                        for ((group, rows) in groupedRows) {
                            item(key = "group-${group.id}") {
                                GroupHeader(group = group)
                            }
                            for ((pl, plVideos) in rows) {
                                item(key = "playlist-${pl.id}") {
                                    val unwatched = plVideos.count { marksMap[it.id]?.myWatched != true }
                                    VideoRow(
                                        title = pl.name,
                                        videos = plVideos,
                                        baseUrl = baseUrl,
                                        marksMap = marksMap,
                                        progressMap = progressMap,
                                        onItemClick = { v -> playList(pl.id, plVideos, v) },
                                        onItemLongPress = { v -> contextMenuVideo = v },
                                        onMarkAllWatched = if (unwatched > 0) {
                                            { pendingMarkAllPlaylist = pl }
                                        } else null,
                                        unwatchedCount = unwatched,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Context menu overlay
        contextMenuVideo?.let { v ->
            val marks = marksMap[v.id]
            VideoContextMenu(
                video = v,
                watched = marks?.myWatched == true,
                favorite = marks?.myFavorite == true,
                onToggleWatched = {
                    scope.launch {
                        try {
                            val api = repo.getApi()
                            val current = marksMap[v.id]?.myWatched == true
                            api.putMarks(v.id, MarkUpdateRequest(watched = !current))
                            reloadMarks()
                            AppLogger.i("HomeScreen", "toggle watched for ${v.id} → ${!current}")
                        } catch (e: Exception) {
                            AppLogger.e("HomeScreen", "toggle watched failed", e)
                        }
                    }
                },
                onToggleFavorite = {
                    scope.launch {
                        try {
                            val api = repo.getApi()
                            val current = marksMap[v.id]?.myFavorite == true
                            api.putMarks(v.id, MarkUpdateRequest(favorite = !current))
                            reloadMarks()
                            AppLogger.i("HomeScreen", "toggle favorite for ${v.id} → ${!current}")
                        } catch (e: Exception) {
                            AppLogger.e("HomeScreen", "toggle favorite failed", e)
                        }
                    }
                },
                onPlay = {
                    val list = continueWalkingListFor(v, continueWatching, allVideos, playlists)
                    playList(null, list, v)
                },
                canDeleteVideos = canDeleteVideos,
                onDeleteVideo = { pendingDeleteVideo = v },
                onDismiss = { contextMenuVideo = null },
            )
        }

        if (searchOpen) {
            SearchOverlay(
                allVideos = allVideos,
                marksMap = marksMap,
                baseUrl = baseUrl,
                favoritesOnly = favoritesOnly,
                onToggleFavorites = { favoritesOnly = it },
                onPlay = { video, results ->
                    searchOpen = false
                    playList(null, results, video)
                },
                onDismiss = { searchOpen = false },
            )
        }
    }

    pendingDeleteVideo?.let { v ->
        ConfirmDialog(
            title = stringResource(R.string.confirm_delete_title),
            message = stringResource(R.string.confirm_delete_text, v.title),
            confirmLabel = stringResource(R.string.action_delete),
            dismissLabel = stringResource(R.string.action_cancel),
            destructive = true,
            onConfirm = {
                pendingDeleteVideo = null
                val videoId = v.id
                val videoTitle = v.title
                scope.launch {
                    try {
                        val api = repo.getApi()
                        api.deleteVideo(videoId)
                        AppLogger.i("HomeScreen", "Deleted video $videoId ($videoTitle)")
                        allVideos = allVideos.filter { it.id != videoId }
                        continueWatching = continueWatching.filter { it.id != videoId }
                        progressMap = progressMap.filterKeys { it != videoId }
                        marksMap = marksMap.filterKeys { it != videoId }
                        playlists = playlists.map { pl ->
                            pl.copy(items = pl.items.filter { it.video.id != videoId })
                        }.filter { it.items.isNotEmpty() }
                    } catch (e: Exception) {
                        AppLogger.e("HomeScreen", "Delete video $videoId failed", e)
                        loadAll(initial = false, silent = true)
                    }
                }
            },
            onDismiss = { pendingDeleteVideo = null },
        )
    }

    pendingMarkAllPlaylist?.let { pl ->
        ConfirmDialog(
            title = stringResource(R.string.confirm_mark_all_title),
            message = stringResource(R.string.confirm_mark_all_text, pl.name),
            confirmLabel = stringResource(R.string.home_mark_all_watched),
            dismissLabel = stringResource(R.string.action_cancel),
            destructive = false,
            onConfirm = {
                pendingMarkAllPlaylist = null
                scope.launch {
                    try {
                        repo.getApi().markAllWatched(pl.id)
                        reloadMarks()
                    } catch (e: Exception) {
                        AppLogger.e("HomeScreen", "markAllWatched ${pl.id} failed", e)
                    }
                }
            },
            onDismiss = { pendingMarkAllPlaylist = null },
        )
    }
}

private fun continueWalkingListFor(
    v: VideoItem,
    continueWatching: List<VideoItem>,
    allVideos: List<VideoItem>,
    playlists: List<PlaylistFull>,
): List<VideoItem> {
    if (continueWatching.any { it.id == v.id }) return continueWatching
    if (allVideos.any { it.id == v.id }) return allVideos
    for (pl in playlists) {
        val plVids = pl.items.map { it.video }
        if (plVids.any { it.id == v.id }) return plVids
    }
    return listOf(v)
}

@Composable
private fun HeaderButton(label: String, active: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (active) UTubeColors.BrandRed else UTubeColors.SurfaceVariant,
            contentColor = if (active) Color.White else UTubeColors.TextPrimary,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        modifier = Modifier.height(44.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun HeaderToggle(label: String, active: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (active) UTubeColors.BrandRed else UTubeColors.SurfaceVariant,
            contentColor = if (active) Color.White else UTubeColors.TextPrimary,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        modifier = Modifier.height(44.dp),
    ) {
        Text(if (active) "✓ $label" else label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun HomeSkeleton() {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val shimmer by transition.animateFloat(
        initialValue = 0.30f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "skeletonAlpha",
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = SCREEN_H_PADDING_DP.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .alpha(shimmer)
                    .background(UTubeColors.SurfaceVariant, RoundedCornerShape(8.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier
                    .width(180.dp)
                    .height(30.dp)
                    .alpha(shimmer)
                    .background(UTubeColors.SurfaceVariant, RoundedCornerShape(6.dp)),
            )
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .width(110.dp)
                    .height(44.dp)
                    .alpha(shimmer)
                    .background(UTubeColors.SurfaceVariant, RoundedCornerShape(8.dp)),
            )
        }
        repeat(3) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier
                        .width(220.dp)
                        .height(24.dp)
                        .alpha(shimmer)
                        .background(UTubeColors.SurfaceVariant, RoundedCornerShape(6.dp)),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().clipToBounds(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    repeat(6) {
                        Box(
                            Modifier
                                .width(CARD_WIDTH_DP.dp)
                                .height(CARD_HEIGHT_DP.dp)
                                .alpha(shimmer)
                                .background(UTubeColors.SurfaceVariant, RoundedCornerShape(10.dp)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupHeader(group: PlaylistGroup) {
    val groupColor = try {
        Color(android.graphics.Color.parseColor(group.color))
    } catch (_: Exception) {
        Color(0xFF6366F1)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = SCREEN_H_PADDING_DP.dp, end = SCREEN_H_PADDING_DP.dp, top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!group.icon.isNullOrEmpty()) {
            Text(group.icon, color = groupColor, fontSize = 22.sp)
            Spacer(Modifier.width(8.dp))
        }
        Text(
            group.name.uppercase(),
            color = groupColor,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun VideoRow(
    title: String,
    videos: List<VideoItem>,
    onItemClick: (VideoItem) -> Unit,
    baseUrl: String = "",
    marksMap: Map<String, AllMarksEntry> = emptyMap(),
    progressMap: Map<String, WatchProgress> = emptyMap(),
    showProgressTime: Boolean = false,
    onItemLongPress: (VideoItem) -> Unit = {},
    onMarkAllWatched: (() -> Unit)? = null,
    unwatchedCount: Int = 0,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = SCREEN_H_PADDING_DP.dp, end = SCREEN_H_PADDING_DP.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                color = UTubeColors.TextPrimary,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            if (onMarkAllWatched != null && unwatchedCount > 0) {
                Button(
                    onClick = onMarkAllWatched,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = UTubeColors.SurfaceVariant,
                        contentColor = UTubeColors.TextPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(40.dp),
                ) {
                    Text(
                        stringResource(R.string.home_mark_all_watched) + " ($unwatchedCount)",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
        LazyRow(
            modifier = Modifier.focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(horizontal = SCREEN_H_PADDING_DP.dp, vertical = 12.dp),
        ) {
            items(videos, key = { it.id }) { v ->
                VideoCard(
                    video = v,
                    onClick = { onItemClick(v) },
                    onLongPress = { onItemLongPress(v) },
                    modifier = Modifier.size(width = CARD_WIDTH_DP.dp, height = CARD_HEIGHT_DP.dp),
                    baseUrl = baseUrl,
                    watched = marksMap[v.id]?.myWatched == true,
                    favorite = marksMap[v.id]?.myFavorite == true,
                    progress = progressMap[v.id],
                    showProgressTime = showProgressTime,
                )
            }
        }
    }
}

@Composable
private fun VideoCard(
    video: VideoItem,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
    baseUrl: String = "",
    watched: Boolean = false,
    favorite: Boolean = false,
    progress: WatchProgress? = null,
    showProgressTime: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val focusScale by animateFloatAsState(
        targetValue = if (isFocused) 1.08f else 1.0f,
        animationSpec = tween(durationMillis = 140),
        label = "cardFocusScale",
    )
    val scope = rememberCoroutineScope()
    var centerKeyDown by remember { mutableStateOf(false) }
    var longPressFired by remember { mutableStateOf(false) }
    var holdJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    val shape = RoundedCornerShape(10.dp)
    val watchedDesc = stringResource(R.string.badge_watched)
    val favoriteDesc = stringResource(R.string.badge_favorite)

    Card(
        modifier = modifier
            .graphicsLayer {
                scaleX = focusScale
                scaleY = focusScale
            }
            .border(
                width = if (isFocused) 3.dp else 0.dp,
                color = if (isFocused) UTubeColors.BrandRed else Color.Transparent,
                shape = shape,
            )
            .onPreviewKeyEvent { e ->
                when {
                    e.type == KeyEventType.KeyDown && e.key == Key.Menu -> {
                        AppLogger.i("VideoCard", "Menu key for video ${video.id}")
                        onLongPress()
                        true
                    }
                    e.key == Key.DirectionCenter || e.key == Key.Enter -> {
                        if (e.type == KeyEventType.KeyDown) {
                            if (!centerKeyDown) {
                                centerKeyDown = true
                                longPressFired = false
                                holdJob?.cancel()
                                holdJob = scope.launch {
                                    delay(600)
                                    longPressFired = true
                                    centerKeyDown = false
                                    AppLogger.i("VideoCard", "long-press OK for video ${video.id}")
                                    onLongPress()
                                }
                            }
                            true
                        } else if (e.type == KeyEventType.KeyUp) {
                            centerKeyDown = false
                            holdJob?.cancel(); holdJob = null
                            if (!longPressFired) onClick()
                            longPressFired = false
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (isFocused) UTubeColors.CardFocused else UTubeColors.SurfaceVariant,
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isFocused) 14.dp else 2.dp,
            focusedElevation = 14.dp,
        ),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val thumbUrl = if (baseUrl.isNotEmpty()) {
                "$baseUrl/api/videos/${video.id}/thumbnail"
            } else {
                video.thumbnail?.takeIf { it.startsWith("http") }
            }
            if (thumbUrl != null) {
                AsyncImage(
                    model = thumbUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (watched) 0.55f else 1f),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF2F2F35)),
                )
            }

            if (watched) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(28.dp)
                        .background(Color(0xE610B981), RoundedCornerShape(6.dp))
                        .semantics { contentDescription = watchedDesc },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✓", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
            if (favorite) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .background(UTubeColors.Favorite, RoundedCornerShape(bottomEnd = 8.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .semantics { contentDescription = favoriteDesc },
                ) {
                    Text("★", color = Color.Black, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Color(0xB3000000))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        video.title,
                        color = UTubeColors.TextPrimary,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    val durationText = video.duration?.takeIf { it > 0f }?.let { formatDuration(it) }
                    if (durationText != null) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            durationText,
                            color = UTubeColors.TextPrimary,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                val dateText = video.publishedAt?.takeIf { it.isNotEmpty() }?.let { formatPubDate(it) } ?: ""
                val progressText = if (showProgressTime && progress != null && progress.positionSec > 0f) {
                    formatProgressText(progress, video)
                } else null
                val subLine = listOfNotNull(
                    dateText.takeIf { it.isNotEmpty() },
                    progressText,
                ).joinToString(" · ")
                if (subLine.isNotEmpty()) {
                    Text(
                        text = subLine,
                        color = UTubeColors.TextMuted,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            val fraction = progressFraction(progress, video)
            if (fraction != null && fraction in 0.005f..0.995f) {
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(4.dp),
                    color = UTubeColors.BrandRed,
                    trackColor = Color.White.copy(alpha = 0.2f),
                )
            }
        }
    }
}

private fun progressFraction(progress: WatchProgress?, video: VideoItem): Float? {
    if (progress == null) return null
    val pos = progress.positionSec
    if (pos <= 0f) return null
    val dur = progress.durationSec?.takeIf { it > 0f } ?: video.duration?.takeIf { it > 0f } ?: return null
    return (pos / dur).coerceIn(0f, 1f)
}

private fun formatProgressText(progress: WatchProgress, video: VideoItem): String? {
    val pos = progress.positionSec
    if (pos <= 0f) return null
    val dur = progress.durationSec?.takeIf { it > 0f } ?: video.duration?.takeIf { it > 0f } ?: return null
    return "${formatDuration(pos)} / ${formatDuration(dur)}"
}

fun formatDuration(seconds: Float): String {
    val total = seconds.toLong()
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
    else String.format("%02d:%02d", m, s)
}

private fun formatPubDate(iso: String): String {
    return try {
        val input = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US)
        val output = java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale("ru"))
        val date = input.parse(iso.take(19))
        if (date != null) output.format(date) else ""
    } catch (_: Exception) {
        ""
    }
}
