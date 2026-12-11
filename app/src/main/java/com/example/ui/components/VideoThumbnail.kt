package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.data.media.ThumbnailCacheManager
import com.example.ui.theme.ClearPlayThemeTokens
import com.example.ui.theme.LocalReduceMotion

@Composable
fun VideoThumbnailImage(
    uriString: String?,
    dateModifiedSec: Long,
    contentDescription: String,
    thumbnailCacheManager: ThumbnailCacheManager,
    modifier: Modifier = Modifier,
) {
    val extended = ClearPlayThemeTokens.extended
    val reduceMotion = LocalReduceMotion.current

    var bitmap by remember(uriString, dateModifiedSec) { mutableStateOf<Bitmap?>(null) }
    var loadFinished by remember(uriString, dateModifiedSec) { mutableStateOf(uriString == null) }

    LaunchedEffect(uriString, dateModifiedSec) {
        if (uriString == null) {
            bitmap = null
            loadFinished = true
            return@LaunchedEffect
        }
        loadFinished = false
        bitmap = thumbnailCacheManager.getVideoThumbnail(
            uriString = uriString,
            dateModifiedSec = dateModifiedSec,
        )
        loadFinished = true
    }

    Box(
        modifier = modifier.background(extended.raisedSurface),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (!loadFinished && !reduceMotion) {
            ShimmerBox(modifier = Modifier.fillMaxSize())
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                extended.raisedSurface,
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = extended.mutedText.copy(alpha = 0.7f),
                    modifier = Modifier.size(30.dp),
                )
            }
        }
    }
}

@Composable
fun ShimmerBox(modifier: Modifier = Modifier) {
    val extended = ClearPlayThemeTokens.extended
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translate by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_x",
    )
    Box(
        modifier = modifier.background(
            brush = Brush.linearGradient(
                colors = listOf(
                    extended.shimmerBase,
                    extended.shimmerHighlight,
                    extended.shimmerBase,
                ),
                start = Offset(translate - 220f, 0f),
                end = Offset(translate, 220f),
            ),
        ),
    )
}
