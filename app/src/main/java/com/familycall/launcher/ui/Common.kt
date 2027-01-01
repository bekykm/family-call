package com.familycall.launcher.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.familycall.launcher.R

val CallGreen = Color(0xFF0B8F3C)
val SosRed = Color(0xFFD50000)
val TileGrey = Color(0xFF2B2B2B)

/** Always dark, whatever the phone's own theme is. */
@Composable
fun FamilyTheme(content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = Color(0xFF7FE3A1),
        onPrimary = Color.Black,
        background = Color.Black,
        onBackground = Color.White,
        surface = Color.Black,
        onSurface = Color.White,
        error = Color(0xFFFF8A80),
    )
    MaterialTheme(colorScheme = colors) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White, content = content)
    }
}

/** The child's photo, cropped to fill the space, or a person symbol when there is none. */
@Composable
fun ChildPhoto(photoFile: String?, loadPhoto: suspend (String) -> Bitmap?, modifier: Modifier = Modifier) {
    val photo by produceState<ImageBitmap?>(initialValue = null, photoFile) {
        value = photoFile?.let { loadPhoto(it) }?.asImageBitmap()
    }
    Box(modifier.background(TileGrey), contentAlignment = Alignment.Center) {
        val ready = photo
        if (ready != null) {
            Image(ready, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(
                painterResource(R.drawable.ic_person),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(0.7f),
                tint = Color.LightGray,
            )
        }
    }
}
