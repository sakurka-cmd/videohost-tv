package com.videohost.tv.ui.screens.player

import kotlinx.serialization.Serializable

@Serializable
data class PlaybackTarget(
    val playlistId: String?,     // null when playing from "all videos" list
    val videoId: String,
    val allVideoIds: List<String>,  // ordered list of video IDs for next/prev navigation
    val allVideoTitles: List<String> = emptyList(),  // titles aligned with allVideoIds
    // Per-video subtitle availability flags aligned with allVideoIds.
    // True at index i means allVideoIds[i] has a VTT subtitle file on the server
    // and the player should expose the Subtitles actions.
    val allVideoHasSubtitles: List<Boolean> = emptyList(),
    // Per-video subtitle languages aligned with allVideoIds. Empty languages
    // fall back to ["ru"] when the has-subtitles flag is true.
    val allVideoSubtitleLanguages: List<List<String>> = emptyList(),
)
