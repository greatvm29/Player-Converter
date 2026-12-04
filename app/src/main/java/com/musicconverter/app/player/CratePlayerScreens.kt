package com.musicconverter.app.player

import android.media.audiofx.Equalizer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.media3.common.Player
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.musicconverter.app.Crate

@Composable
fun CrateLibraryScreen(vm: CratePlayerViewModel, onOpenPlayer: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var section by remember { mutableStateOf("Songs") }
    var showCreate by remember { mutableStateOf(false) }
    var playlistName by remember { mutableStateOf("") }

    val filtered = state.library.filter {
        query.isBlank() || listOf(it.title, it.artist, it.album).any { value ->
            value.contains(query, ignoreCase = true)
        }
    }

    Column(Modifier.fillMaxSize().background(Crate.Ink).padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("CRATE", color = Crate.Amber, fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
                Text("Your library", color = Crate.Text, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = vm::refreshLibrary) { Text("↻", color = Crate.Text, fontSize = 24.sp) }
        }
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search songs, artists, albums") },
            singleLine = true,
            shape = RoundedCornerShape(18.dp)
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Songs", "Albums", "Artists", "Playlists", "Favourites").forEach { label ->
                FilterChip(selected = section == label, onClick = { section = label }, label = { Text(label) })
            }
        }
        Spacer(Modifier.height(8.dp))
        when (section) {
            "Albums" -> {
                val albums = filtered.distinctBy { it.albumId }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp)) {
                    items(albums, key = { "album-${it.albumId}" }) { track ->
                        LibraryTrackRow(track, false, { vm.playTracks(filtered.filter { it.albumId == track.albumId }) }, { vm.addToQueue(track) })
                    }
                }
            }
            "Artists" -> {
                val artists = filtered.distinctBy { it.artist.lowercase() }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp)) {
                    items(artists, key = { "artist-${it.artist}" }) { track ->
                        LibraryTrackRow(track, false, { vm.playTracks(filtered.filter { it.artist == track.artist }) }, { vm.addToQueue(track) })
                    }
                }
            }
            "Playlists" -> {
                Column(Modifier.weight(1f)) {
                    Button(onClick = { playlistName = ""; showCreate = true }) { Text("New playlist") }
                    LazyColumn {
                        items(state.playlists, key = { it.name }) { playlist ->
                            Row(Modifier.fillMaxWidth().clickable {
                                vm.playTracks(vm.tracksForPlaylist(playlist))
                                onOpenPlayer()
                            }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(playlist.name, color = Crate.Text, fontWeight = FontWeight.SemiBold)
                                    Text("${playlist.trackIds.size} tracks", color = Crate.Muted, fontSize = 12.sp)
                                }
                                TextButton(onClick = { vm.deletePlaylist(playlist.name) }) { Text("Delete") }
                            }
                        }
                    }
                }
            }
            else -> {
                val list = if (section == "Favourites") filtered.filter { it.id in state.favourites } else filtered
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${list.size} TRACKS", color = Crate.Muted, fontSize = 11.sp, letterSpacing = 1.5.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.playTracks(list) }, enabled = list.isNotEmpty()) { Text("Play all") }
                    TextButton(onClick = { showCreate = true; playlistName = "" }, enabled = list.isNotEmpty()) { Text("Save list") }
                }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 12.dp)) {
                    items(list, key = { it.id }) { track ->
                        LibraryTrackRow(
                            track = track,
                            favourite = track.id in state.favourites,
                            onPlay = { vm.playTrack(track); onOpenPlayer() },
                            onQueue = { vm.addToQueue(track) },
                            onFavourite = { vm.toggleFavourite(track) }
                        )
                    }
                }
            }
        }
        state.error?.let { Text(it, color = Crate.Danger, fontSize = 12.sp) }
        if (state.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Crate.Amber)
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Create playlist") },
            text = {
                OutlinedTextField(
                    value = playlistName,
                    onValueChange = { playlistName = it },
                    label = { Text("Playlist name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val selected = if (section == "Favourites") filtered.filter { it.id in state.favourites } else filtered
                    vm.createPlaylist(playlistName, selected)
                    showCreate = false
                }, enabled = playlistName.isNotBlank()) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun LibraryTrackRow(
    track: Track,
    favourite: Boolean,
    onPlay: () -> Unit,
    onQueue: () -> Unit,
    onFavourite: (() -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(Crate.Surface).clickable(onClick = onPlay).padding(9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CrateArtwork(track, Modifier.size(48.dp), 8.dp)
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(track.title, color = Crate.Text, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${track.artist} · ${track.album}", color = Crate.Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onFavourite != null) {
            IconButton(onClick = onFavourite) {
                Icon(if (favourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, tint = if (favourite) Crate.Coral else Crate.Muted)
            }
        }
        TextButton(onClick = onQueue) { Text("+", color = Crate.Amber, fontSize = 19.sp) }
    }
}

@Composable
fun CrateNowPlayingScreen(vm: CratePlayerViewModel, onOpenQueue: () -> Unit, onOpenEqualizer: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val track = state.currentTrack
    var slider by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(state.positionMs) { slider = state.positionMs.toFloat() }

    Column(
        Modifier.fillMaxSize().background(Crate.Ink).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("CRATE", color = Crate.Amber, fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
                Text("Now playing", color = Crate.Text, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onOpenQueue) { Icon(Icons.Default.MusicNote, "Queue", tint = Crate.Text) }
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            CrateArtwork(track, Modifier.fillMaxWidth().aspectRatio(1f), 26.dp)
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(track?.title ?: "Nothing playing", color = Crate.Text, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track?.artist ?: "Choose a track from your library", color = Crate.Muted, fontSize = 14.sp, maxLines = 1)
            }
            if (track != null) {
                IconButton(onClick = { vm.toggleFavourite(track) }) {
                    Icon(if (track.id in state.favourites) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Favourite", tint = if (track.id in state.favourites) Crate.Coral else Crate.Muted)
                }
            }
        }
        Slider(
            value = slider.coerceIn(0f, state.durationMs.coerceAtLeast(1L).toFloat()),
            onValueChange = { slider = it },
            onValueChangeFinished = { vm.seekTo(slider.toLong()) },
            valueRange = 0f..state.durationMs.coerceAtLeast(1L).toFloat(),
            enabled = track != null,
            colors = SliderDefaults.colors(thumbColor = Crate.Amber, activeTrackColor = Crate.Amber, inactiveTrackColor = Crate.Line)
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatCrateTime(state.positionMs), color = Crate.Muted, fontSize = 11.sp)
            Text(formatCrateTime(state.durationMs), color = Crate.Muted, fontSize = 11.sp)
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = vm::toggleShuffle) { Icon(Icons.Default.Shuffle, "Shuffle", tint = if (state.shuffleEnabled) Crate.Amber else Crate.Muted) }
            IconButton(onClick = vm::previous) { Icon(Icons.Default.SkipPrevious, "Previous", tint = Crate.Text, modifier = Modifier.size(42.dp)) }
            IconButton(onClick = vm::togglePlayPause, modifier = Modifier.size(68.dp).background(Crate.Amber, CircleShape)) {
                Icon(if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Play or pause", tint = Crate.Ink, modifier = Modifier.size(40.dp))
            }
            IconButton(onClick = vm::next) { Icon(Icons.Default.SkipNext, "Next", tint = Crate.Text, modifier = Modifier.size(42.dp)) }
            IconButton(onClick = vm::cycleRepeat) {
                Icon(Icons.Default.Repeat, "Repeat", tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) Crate.Amber else Crate.Muted)
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.Center) {
            TextButton(onClick = onOpenEqualizer) { Text("EQUALIZER", color = Crate.Amber, letterSpacing = 1.5.sp) }
        }
    }
}

@Composable
fun CrateQueueScreen(vm: CratePlayerViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(Crate.Ink).padding(18.dp)) {
        Text("PLAY QUEUE", color = Crate.Amber, fontSize = 12.sp, letterSpacing = 2.sp)
        Text("${state.queue.size} tracks", color = Crate.Text, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        LazyColumn {
            items(state.queue, key = { it.id }) { track ->
                Row(Modifier.fillMaxWidth().clickable { vm.playTrack(track) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    CrateArtwork(track, Modifier.size(42.dp), 8.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(track.title, color = Crate.Text, maxLines = 1)
                        Text(track.artist, color = Crate.Muted, fontSize = 12.sp)
                    }
                    TextButton(onClick = {
                        val index = state.queue.indexOfFirst { it.id == track.id }
                        if (index >= 0) vm.removeQueueItem(index)
                    }) { Text("Remove") }
                }
            }
        }
    }
}

@Composable
fun CrateEqualizerScreen() {
    val context = LocalContext.current
    var sessionId by remember { mutableIntStateOf(0) }
    var equalizer by remember { mutableStateOf<Equalizer?>(null) }
    var bandCount by remember { mutableIntStateOf(0) }
    var minLevel by remember { mutableIntStateOf(-1500) }
    var maxLevel by remember { mutableIntStateOf(1500) }
    var values by remember { mutableStateOf(listOf<Float>()) }

    LaunchedEffect(Unit) {
        while (true) {
            sessionId = context.getSharedPreferences("crate_player", 0).getInt("audio_session_id", 0)
            if (sessionId > 0) break
            kotlinx.coroutines.delay(500)
        }
    }

    DisposableEffect(sessionId) {
        if (sessionId > 0) {
            runCatching {
                equalizer = Equalizer(0, sessionId).also { eq ->
                    val range = eq.bandLevelRange
                    minLevel = range[0].toInt()
                    maxLevel = range[1].toInt()
                    bandCount = eq.numberOfBands.toInt()
                    values = (0 until bandCount).map { eq.getBandLevel(it.toShort()).toFloat() }
                    eq.enabled = true
                }
            }
        }
        onDispose {
            runCatching { equalizer?.release() }
            equalizer = null
        }
    }

    Column(Modifier.fillMaxSize().background(Crate.Ink).padding(22.dp)) {
        Text("CRATE", color = Crate.Amber, fontSize = 12.sp, letterSpacing = 3.sp)
        Text("Equalizer", color = Crate.Text, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        if (sessionId == 0) {
            Text("Start playing a track to activate the equalizer.", color = Crate.Muted)
        } else if (equalizer == null) {
            Text("The device audio effect is unavailable.", color = Crate.Muted)
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("−15 dB", color = Crate.Muted, fontSize = 11.sp)
                Text("+15 dB", color = Crate.Muted, fontSize = 11.sp)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                values.forEachIndexed { index, value ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${index + 1}", color = Crate.Muted, modifier = Modifier.width(24.dp))
                        Slider(
                            value = value,
                            onValueChange = { next ->
                                val copy = values.toMutableList()
                                copy[index] = next
                                values = copy
                                runCatching { equalizer?.setBandLevel(index.toShort(), next.toInt().toShort()) }
                            },
                            valueRange = minLevel.toFloat()..maxLevel.toFloat(),
                            modifier = Modifier.weight(1f)
                        )
                        Text("${(value / 100f).toInt()} dB", color = Crate.Muted, fontSize = 10.sp, modifier = Modifier.width(44.dp))
                    }
                }
            }
            Text("Band controls are provided by Android's device audio-effect implementation.", color = Crate.Muted, fontSize = 11.sp)
        }
    }
}

private fun formatCrateTime(ms: Long): String {
    val seconds = ms.coerceAtLeast(0L) / 1000L
    return "%d:%02d".format(seconds / 60L, seconds % 60L)
}
