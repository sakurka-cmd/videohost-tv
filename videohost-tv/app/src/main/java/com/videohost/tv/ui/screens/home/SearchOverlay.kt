package com.videohost.tv.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.videohost.tv.R
import com.videohost.tv.data.model.AllMarksEntry
import com.videohost.tv.data.model.VideoItem
import com.videohost.tv.ui.theme.UTubeColors

@Composable
fun SearchOverlay(
    allVideos: List<VideoItem>,
    marksMap: Map<String, AllMarksEntry>,
    baseUrl: String,
    favoritesOnly: Boolean,
    onToggleFavorites: (Boolean) -> Unit,
    onPlay: (VideoItem, List<VideoItem>) -> Unit,
    onDismiss: () -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    var query by remember { mutableStateOf("") }
    val searchFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        try { searchFocus.requestFocus() } catch (_: Exception) {}
    }

    val results = remember(query, favoritesOnly, allVideos, marksMap) {
        val q = query.trim()
        allVideos.filter { v ->
            (q.isEmpty() || v.title.contains(q, ignoreCase = true)) &&
                (!favoritesOnly || marksMap[v.id]?.myFavorite == true)
        }
    }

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
                .background(UTubeColors.Background)
                .onPreviewKeyEvent { e ->
                    if (e.type == KeyEventType.KeyDown && e.key == Key.Back) {
                        onDismiss()
                        true
                    } else {
                        false
                    }
                }
                .padding(horizontal = 48.dp, vertical = 32.dp),
        ) {
            Column(Modifier.fillMaxSize()) {
                Text(
                    text = stringResource(R.string.action_search),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text(stringResource(R.string.home_search_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                        modifier = Modifier.weight(1f).focusRequester(searchFocus),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = UTubeColors.SurfaceVariant,
                            unfocusedContainerColor = UTubeColors.SurfaceVariant,
                            focusedTextColor = UTubeColors.TextPrimary,
                            unfocusedTextColor = UTubeColors.TextPrimary,
                            focusedLabelColor = UTubeColors.TextPrimary,
                            unfocusedLabelColor = UTubeColors.TextSecondary,
                            cursorColor = UTubeColors.TextPrimary,
                        ),
                    )
                    Button(
                        onClick = { onToggleFavorites(!favoritesOnly) },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (favoritesOnly) UTubeColors.BrandRed else UTubeColors.SurfaceVariant,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier.height(56.dp),
                    ) {
                        Text(
                            stringResource(R.string.home_favorites),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.home_first_run_hint),
                    color = UTubeColors.TextMuted,
                    style = MaterialTheme.typography.labelSmall,
                )
                Spacer(Modifier.height(12.dp))

                if (results.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (favoritesOnly && query.isBlank()) {
                                stringResource(R.string.home_no_favorites)
                            } else {
                                stringResource(R.string.home_no_results)
                            },
                            color = UTubeColors.TextSecondary,
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().focusGroup(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 8.dp),
                    ) {
                        items(results, key = { it.id }) { video ->
                            SearchResultRow(
                                video = video,
                                baseUrl = baseUrl,
                                watched = marksMap[video.id]?.myWatched == true,
                                favorite = marksMap[video.id]?.myFavorite == true,
                                onClick = {
                                    keyboard?.hide()
                                    onPlay(video, results)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    video: VideoItem,
    baseUrl: String,
    watched: Boolean,
    favorite: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isFocused) 3.dp else 0.dp,
                color = if (isFocused) UTubeColors.BrandRed else Color.Transparent,
                shape = RoundedCornerShape(10.dp),
            ),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isFocused) UTubeColors.CardFocused else UTubeColors.SurfaceVariant,
        ),
        onClick = onClick,
        interactionSource = interactionSource,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier.size(width = 176.dp, height = 99.dp).background(Color(0xFF2F2F35), RoundedCornerShape(6.dp)),
            ) {
                val thumbUrl = if (baseUrl.isNotEmpty()) "$baseUrl/api/videos/${video.id}/thumbnail" else null
                if (thumbUrl != null) {
                    AsyncImage(
                        model = thumbUrl,
                        contentDescription = video.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (favorite) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .background(UTubeColors.Favorite, RoundedCornerShape(bottomEnd = 6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text("★", color = Color.Black, style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (watched) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .background(Color(0xCC10B981), RoundedCornerShape(bottomStart = 6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text("✓", color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                val duration = video.duration?.takeIf { it > 0f }
                if (duration != null) {
                    Text(
                        text = formatDuration(duration),
                        style = MaterialTheme.typography.labelSmall,
                        color = UTubeColors.TextSecondary,
                    )
                }
            }
        }
    }
}
