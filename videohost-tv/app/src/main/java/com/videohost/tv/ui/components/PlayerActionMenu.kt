package com.videohost.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.videohost.tv.R
import com.videohost.tv.ui.theme.UTubeColors

/**
 * Full player action menu, reachable with the TV remote: Menu key, or a
 * long-press on OK. Every action in the player is available here, so no
 * action depends on hidden remote keys.
 */
@Composable
fun PlayerActionMenu(
    isPlaying: Boolean,
    speedLabel: String,
    subtitlesLabel: String,
    watched: Boolean,
    favorite: Boolean,
    canGoPrevious: Boolean,
    canGoNext: Boolean,
    onPlayPause: () -> Unit,
    onCycleSpeed: () -> Unit,
    onCycleSubtitles: () -> Unit,
    onToggleWatched: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x99000000)),
            contentAlignment = Alignment.Center,
        ) {
            PlayerMenuContent(
                isPlaying = isPlaying,
                speedLabel = speedLabel,
                subtitlesLabel = subtitlesLabel,
                watched = watched,
                favorite = favorite,
                canGoPrevious = canGoPrevious,
                canGoNext = canGoNext,
                onPlayPause = onPlayPause,
                onCycleSpeed = onCycleSpeed,
                onCycleSubtitles = onCycleSubtitles,
                onToggleWatched = onToggleWatched,
                onToggleFavorite = onToggleFavorite,
                onPrevious = onPrevious,
                onNext = onNext,
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
private fun PlayerMenuContent(
    isPlaying: Boolean,
    speedLabel: String,
    subtitlesLabel: String,
    watched: Boolean,
    favorite: Boolean,
    canGoPrevious: Boolean,
    canGoNext: Boolean,
    onPlayPause: () -> Unit,
    onCycleSpeed: () -> Unit,
    onCycleSubtitles: () -> Unit,
    onToggleWatched: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    var selectedIndex by remember { mutableStateOf(0) }
    val items = buildList {
        add("play")
        add("speed")
        add("subtitles")
        add("watched")
        add("favorite")
        if (canGoPrevious) add("previous")
        if (canGoNext) add("next")
        add("close")
    }

    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {
        }
    }
    LaunchedEffect(items.size) {
        if (selectedIndex >= items.size) selectedIndex = 0
    }

    Column(
        modifier = Modifier
            .width(560.dp)
            .background(UTubeColors.SurfaceVariant, RoundedCornerShape(14.dp))
            .border(1.dp, UTubeColors.BrandRed, RoundedCornerShape(14.dp))
            .padding(24.dp)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { e ->
                if (e.type == KeyEventType.KeyUp) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.DirectionUp -> {
                        selectedIndex = (selectedIndex - 1).coerceAtLeast(0)
                        true
                    }
                    Key.DirectionDown -> {
                        selectedIndex = (selectedIndex + 1).coerceAtMost(items.size - 1)
                        true
                    }
                    Key.DirectionCenter, Key.Enter -> {
                        when (items[selectedIndex]) {
                            "play" -> onPlayPause()
                            "speed" -> onCycleSpeed()
                            "subtitles" -> onCycleSubtitles()
                            "watched" -> onToggleWatched()
                            "favorite" -> onToggleFavorite()
                            "previous" -> onPrevious()
                            "next" -> onNext()
                            "close" -> onDismiss()
                        }
                        true
                    }
                    Key.Back -> {
                        onDismiss()
                        true
                    }
                    else -> false
                }
            },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.player_action_menu),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))

        var idx = 0
        MenuRow(
            label = if (isPlaying) stringResource(R.string.player_pause) else stringResource(R.string.player_resume),
            selected = selectedIndex == idx,
            accent = UTubeColors.TextPrimary,
        ); idx++
        MenuRow(
            label = stringResource(R.string.player_speed, speedLabel),
            selected = selectedIndex == idx,
            accent = UTubeColors.TextPrimary,
        ); idx++
        MenuRow(
            label = stringResource(R.string.player_subtitles, subtitlesLabel),
            selected = selectedIndex == idx,
            accent = UTubeColors.TextPrimary,
        ); idx++
        MenuRow(
            label = stringResource(
                R.string.player_watched_toggle,
                stringResource(if (watched) R.string.player_on else R.string.player_off),
            ),
            selected = selectedIndex == idx,
            accent = if (watched) UTubeColors.Success else UTubeColors.TextPrimary,
        ); idx++
        MenuRow(
            label = stringResource(
                R.string.player_favorite_toggle,
                stringResource(if (favorite) R.string.player_on else R.string.player_off),
            ),
            selected = selectedIndex == idx,
            accent = if (favorite) UTubeColors.Favorite else UTubeColors.TextPrimary,
        ); idx++
        if (canGoPrevious) {
            MenuRow(
                label = stringResource(R.string.player_previous),
                selected = selectedIndex == idx,
                accent = UTubeColors.TextPrimary,
            ); idx++
        }
        if (canGoNext) {
            MenuRow(
                label = stringResource(R.string.player_next),
                selected = selectedIndex == idx,
                accent = UTubeColors.TextPrimary,
            ); idx++
        }
        MenuRow(
            label = stringResource(R.string.action_close),
            selected = selectedIndex == idx,
            accent = UTubeColors.TextMuted,
        )
    }
}

@Composable
private fun MenuRow(label: String, selected: Boolean, accent: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(
                if (selected) UTubeColors.CardFocused else Color.Transparent,
                RoundedCornerShape(8.dp),
            )
            .border(
                width = if (selected) 2.dp else 0.dp,
                color = if (selected) accent else Color.Transparent,
                shape = RoundedCornerShape(8.dp),
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = accent,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}
