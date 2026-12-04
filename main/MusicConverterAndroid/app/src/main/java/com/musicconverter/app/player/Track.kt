package com.musicconverter.app.player

import android.net.Uri

data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val uri: Uri,
    val albumId: Long,
    val displayName: String
)

data class CratePlaylist(
    val name: String,
    val trackIds: List<Long>
)

data class PlayerUiState(
    val library: List<Track> = emptyList(),
    val queue: List<Track> = emptyList(),
    val currentTrack: Track? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = 0,
    val favourites: Set<Long> = emptySet(),
    val playlists: List<CratePlaylist> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)
