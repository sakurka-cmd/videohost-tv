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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.videohost.tv.R
import com.videohost.tv.data.model.VideoItem
import com.videohost.tv.ui.theme.UTubeColors

/**
 * Context menu for a video card. Opens via long-press OK or the Menu key.
 * Fully D-pad controlled: Up/Down selects, OK activates, Back dismisses.
 */
@Composable
fun VideoContextMenu(
    video: VideoItem,
    watched: Boolean,
    favorite: Boolean,
    onToggleWatched: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlay: () -> Unit,
    onDismiss: () -> Unit,
    canDeleteVideos: Boolean = false,
    onDeleteVideo: () -> Unit = {},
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
            MenuContent(
                video = video,
                watched = watched,
                favorite = favorite,
                canDeleteVideos = canDeleteVideos,
                onToggleWatched = onToggleWatched,
                onToggleFavorite = onToggleFavorite,
                onPlay = {
                    onPlay()
                    onDismiss()
                },
                onDeleteVideo = {
                    onDismiss()
                    onDeleteVideo()
                },
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
private fun MenuContent(
    video: VideoItem,
    watched: Boolean,
    favorite: Boolean,
    canDeleteVideos: Boolean,
    onToggleWatched: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlay: () -> Unit,
    onDeleteVideo: () -> Unit,
    onDismiss: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    var selectedIndex by remember { mutableStateOf(0) }
    val items = buildList {
        add("watched")
        add("favorite")
        add("play")
        if (canDeleteVideos) add("delete")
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
            .width(520.dp)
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
                            "watched" -> onToggleWatched()
                            "favorite" -> onToggleFavorite()
                            "play" -> onPlay()
                            "delete" -> onDeleteVideo()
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
            text = video.title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (!video.publishedAt.isNullOrEmpty()) {
            Text(
                text = video.publishedAt.take(10),
                style = MaterialTheme.typography.labelSmall,
                color = UTubeColors.TextMuted,
            )
        }
        Spacer(Modifier.height(8.dp))

        var idx = 0
        val watchedLabel = if (watched) {
            stringResource(R.string.menu_watched_on)
        } else {
            stringResource(R.string.menu_watched_off)
        }
        MenuRow(
            label = watchedLabel,
            selected = selectedIndex == idx,
            accent = if (watched) UTubeColors.Success else UTubeColors.TextPrimary,
        ); idx++

        val favoriteLabel = if (favorite) {
            stringResource(R.string.menu_favorite_on)
        } else {
            stringResource(R.string.menu_favorite_off)
        }
        MenuRow(
            label = favoriteLabel,
            selected = selectedIndex == idx,
            accent = if (favorite) UTubeColors.Favorite else UTubeColors.TextPrimary,
        ); idx++

        MenuRow(
            label = stringResource(R.string.menu_play),
            selected = selectedIndex == idx,
            accent = UTubeColors.BrandRed,
        ); idx++

        if (canDeleteVideos) {
            MenuRow(
                label = stringResource(R.string.menu_delete),
                selected = selectedIndex == idx,
                accent = UTubeColors.ErrorRed,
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
