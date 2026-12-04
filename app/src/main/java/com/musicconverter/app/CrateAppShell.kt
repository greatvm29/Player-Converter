package com.musicconverter.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.musicconverter.app.player.CrateEqualizerScreen
import com.musicconverter.app.player.CrateLibraryScreen
import com.musicconverter.app.player.CrateNowPlayingScreen
import com.musicconverter.app.player.CratePlayerViewModel
import com.musicconverter.app.player.CrateQueueScreen

private enum class CrateDestination { CONVERTER, LIBRARY, PLAYER, QUEUE, EQUALIZER }

@Composable
fun CrateAppShell(sharedUrl: String?, onSharedUrlConsumed: () -> Unit) {
    val context = LocalContext.current
    val vm: CratePlayerViewModel = viewModel()
    var destination by remember { mutableStateOf(CrateDestination.CONVERTER) }
    val state by vm.state.collectAsState()

    val permission = remember {
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        if (granted) vm.refreshLibrary()
    }

    LaunchedEffect(destination) {
        if (destination == CrateDestination.LIBRARY && !hasPermission) {
            permissionLauncher.launch(permission)
        } else if (destination == CrateDestination.LIBRARY && hasPermission) {
            vm.refreshLibrary()
        }
    }

    Column(Modifier.fillMaxSize().background(Crate.Ink)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (destination) {
                CrateDestination.CONVERTER -> MainScreen(sharedUrl, onSharedUrlConsumed)
                CrateDestination.LIBRARY -> {
                    if (hasPermission) CrateLibraryScreen(vm) { destination = CrateDestination.PLAYER }
                    else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text("Music access is needed to scan your library.", color = Crate.Muted)
                        Button(onClick = { permissionLauncher.launch(permission) }) { Text("Grant access") }
                    }
                }
                CrateDestination.PLAYER -> CrateNowPlayingScreen(vm, { destination = CrateDestination.QUEUE }, { destination = CrateDestination.EQUALIZER })
                CrateDestination.QUEUE -> CrateQueueScreen(vm)
                CrateDestination.EQUALIZER -> CrateEqualizerScreen()
            }
        }

        if (state.currentTrack != null && destination != CrateDestination.PLAYER &&
            destination != CrateDestination.QUEUE && destination != CrateDestination.EQUALIZER) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp)
                    .background(Crate.SurfaceHigh, RoundedCornerShape(14.dp))
                    .clickable { destination = CrateDestination.PLAYER }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(state.currentTrack?.title.orEmpty(), color = Crate.Text, maxLines = 1)
                    Text(state.currentTrack?.artist.orEmpty(), color = Crate.Muted, style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = vm::togglePlayPause) {
                    Text(if (state.isPlaying) "PAUSE" else "PLAY", color = Crate.Amber)
                }
                TextButton(onClick = vm::next) { Text("NEXT", color = Crate.Amber) }
            }
        }

        NavigationBar(containerColor = Crate.Surface) {
            NavigationBarItem(
                selected = destination == CrateDestination.CONVERTER,
                onClick = { destination = CrateDestination.CONVERTER },
                icon = { Icon(Icons.Default.Home, null) },
                label = { Text("Converter") }
            )
            NavigationBarItem(
                selected = destination == CrateDestination.LIBRARY,
                onClick = { destination = CrateDestination.LIBRARY },
                icon = { Icon(Icons.Default.MusicNote, null) },
                label = { Text("Library") }
            )
            NavigationBarItem(
                selected = destination == CrateDestination.PLAYER,
                onClick = { destination = CrateDestination.PLAYER },
                icon = { Icon(Icons.Default.MusicNote, null) },
                label = { Text("Player") }
            )
        }
    }
}
