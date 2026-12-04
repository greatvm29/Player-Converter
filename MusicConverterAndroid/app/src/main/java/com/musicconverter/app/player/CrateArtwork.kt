package com.musicconverter.app.player

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musicconverter.app.Crate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun CrateArtwork(track: Track?, modifier: Modifier = Modifier, corner: Dp = 14.dp) {
    val context = LocalContext.current
    val bitmap = produceState<android.graphics.Bitmap?>(null, track?.albumId) {
        value = if (track == null) null else withContext(Dispatchers.IO) {
            runCatching {
                val uri = android.content.ContentUris.withAppendedId(
                    Uri.parse("content://media/external/audio/albumart"),
                    track.albumId
                )
                context.contentResolver.openInputStream(uri)?.use { stream -> BitmapFactory.decodeStream(stream) }
            }.getOrNull()
        }
    }
    Box(
        modifier = modifier.clip(RoundedCornerShape(corner)).background(Crate.SurfaceHigh),
        contentAlignment = Alignment.Center
    ) {
        val image = bitmap.value
        if (image != null) {
            Image(image.asImageBitmap(), "Album artwork", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Text("♫", color = Crate.Amber, fontSize = 42.sp)
        }
    }
}
