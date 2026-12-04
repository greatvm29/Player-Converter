package com.musicconverter.app.player

import android.app.Application
import android.content.ComponentName
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class CratePlayerViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MusicLibraryRepository(application)
    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var controller: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null

    init {
        connectController()
        refreshLibrary()
        viewModelScope.launch {
            while (true) {
                updatePlaybackState()
                delay(400)
            }
        }
    }

    private fun connectController() {
        val token = SessionToken(
            getApplication(),
            ComponentName(getApplication(), CratePlaybackService::class.java)
        )
        val future = MediaController.Builder(getApplication(), token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                val mediaController = future.get()
                controller = mediaController
                mediaController.addListener(object : Player.Listener {
                    override fun onEvents(player: Player, events: Player.Events) {
                        updatePlaybackState()
                    }
                })
                updatePlaybackState()
            }.onFailure {
                _state.value = _state.value.copy(error = "Could not connect to the playback service.")
            }
        }, MoreExecutors.directExecutor())
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            runCatching { repository.scan() }
                .onSuccess { tracks ->
                    _state.value = _state.value.copy(
                        library = tracks,
                        favourites = repository.favourites(),
                        playlists = repository.playlists(),
                        isLoading = false
                    )
                    updatePlaybackState()
                }
                .onFailure {
                    _state.value = _state.value.copy(
                        isLoading = false,
                        error = it.message ?: "Could not scan the music library."
                    )
                }
        }
    }

    private fun mediaItem(track: Track): MediaItem =
        MediaItem.Builder()
            .setMediaId(track.id.toString())
            .setUri(track.uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .setAlbumTitle(track.album)
                    .setArtworkUri(
                        android.content.ContentUris.withAppendedId(
                            android.net.Uri.parse("content://media/external/audio/albumart"),
                            track.albumId
                        )
                    )
                    .build()
            )
            .build()

    fun playTrack(track: Track) {
        val player = controller ?: return
        val tracks = _state.value.library
        val index = tracks.indexOfFirst { it.id == track.id }
        if (index < 0) return
        player.setMediaItems(tracks.map(::mediaItem), index, 0L)
        player.prepare()
        player.play()
        updatePlaybackState()
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0) {
        val player = controller ?: return
        if (tracks.isEmpty()) return
        player.setMediaItems(tracks.map(::mediaItem), startIndex.coerceIn(tracks.indices), 0L)
        player.prepare()
        player.play()
        updatePlaybackState()
    }

    fun togglePlayPause() {
        controller?.let { if (it.isPlaying) it.pause() else it.play() }
        updatePlaybackState()
    }

    fun next() {
        controller?.let { if (it.hasNextMediaItem()) it.seekToNextMediaItem() }
        updatePlaybackState()
    }

    fun previous() {
        controller?.let {
            if (it.currentPosition > 3000L) it.seekTo(0L)
            else if (it.hasPreviousMediaItem()) it.seekToPreviousMediaItem()
        }
        updatePlaybackState()
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
        updatePlaybackState()
    }

    fun toggleShuffle() {
        controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
        updatePlaybackState()
    }

    fun cycleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
        updatePlaybackState()
    }

    fun addToQueue(track: Track) {
        controller?.addMediaItem(mediaItem(track))
        updatePlaybackState()
    }

    fun playNext(track: Track) {
        controller?.let { player ->
            val index = (player.currentMediaItemIndex + 1).coerceAtLeast(0)
            player.addMediaItem(index, mediaItem(track))
        }
        updatePlaybackState()
    }

    fun removeQueueItem(index: Int) {
        controller?.let { if (index in 0 until it.mediaItemCount) it.removeMediaItem(index) }
        updatePlaybackState()
    }

    fun moveQueueItem(from: Int, to: Int) {
        controller?.let { if (from in 0 until it.mediaItemCount && to in 0 until it.mediaItemCount) it.moveMediaItem(from, to) }
        updatePlaybackState()
    }

    fun toggleFavourite(track: Track) {
        val updated = track.id !in _state.value.favourites
        repository.setFavourite(track.id, updated)
        _state.value = _state.value.copy(
            favourites = if (updated) _state.value.favourites + track.id
            else _state.value.favourites - track.id
        )
    }

    fun createPlaylist(name: String, tracks: List<Track>) {
        repository.savePlaylist(name, tracks.map { it.id })
        _state.value = _state.value.copy(playlists = repository.playlists())
    }

    fun deletePlaylist(name: String) {
        repository.deletePlaylist(name)
        _state.value = _state.value.copy(playlists = repository.playlists())
    }

    fun tracksForPlaylist(playlist: CratePlaylist): List<Track> {
        val byId = _state.value.library.associateBy { it.id }
        return playlist.trackIds.mapNotNull(byId::get)
    }

    private fun updatePlaybackState() {
        val player = controller ?: return
        val tracksById = _state.value.library.associateBy { it.id }
        val queue = (0 until player.mediaItemCount).mapNotNull { index ->
            player.getMediaItemAt(index).mediaId.toLongOrNull()?.let(tracksById::get)
        }
        val current = player.currentMediaItem?.mediaId?.toLongOrNull()?.let(tracksById::get)
        _state.value = _state.value.copy(
            queue = queue,
            currentTrack = current,
            isPlaying = player.isPlaying,
            isBuffering = player.playbackState == Player.STATE_BUFFERING,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = player.duration.takeIf { it > 0L } ?: 0L,
            shuffleEnabled = player.shuffleModeEnabled,
            repeatMode = player.repeatMode
        )
    }

    override fun onCleared() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
        super.onCleared()
    }
}
