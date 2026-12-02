package com.example.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.engine.QrCodeGenerator
import com.example.ui.BoothUiState
import com.example.ui.theme.EditorialGold
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun SlideshowScreen(
    uiState: BoothUiState,
    onBack: () -> Unit
) {
    val photos = uiState.sessionPhotos
    var currentIndex by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(true) }

    LaunchedEffect(photos.size, isPlaying, uiState.settings.slideshowIntervalSeconds) {
        if (photos.isEmpty()) return@LaunchedEffect
        if (currentIndex >= photos.size) currentIndex = 0
        while (isPlaying && photos.size > 1) {
            delay(uiState.settings.slideshowIntervalSeconds.coerceAtLeast(2) * 1000L)
            currentIndex = (currentIndex + 1) % photos.size
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF07090D))
    ) {
        if (photos.isEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Slideshow,
                    contentDescription = null,
                    tint = EditorialGold,
                    modifier = Modifier.size(64.dp)
                )
                Text(
                    text = "Layar Tayang Pameran",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    text = "Sambungkan ke TV atau proyektor. Foto berframe terbaru dari booth akan otomatis berganti di layar ini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            val activePhoto = photos[currentIndex.coerceIn(0, photos.lastIndex)]
            Crossfade(
                targetState = activePhoto,
                animationSpec = tween(durationMillis = 700),
                label = "slideshow_crossfade",
                modifier = Modifier.fillMaxSize()
            ) { photo ->
                AsyncImage(
                    model = File(photo.processedPath),
                    contentDescription = "Tayangan foto pameran #${photo.sequenceNumber}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 16.dp, horizontal = 24.dp)
                )
            }

            // Bottom exhibition title & live QR overlay for TV/Projector viewers
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                        )
                    )
                    .padding(horizontal = 24.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "LIVE GALLERY • ${currentIndex + 1} / ${photos.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = EditorialGold
                        )
                        Text(
                            text = uiState.activeSession?.eventName ?: "Pameran Fotografi Sekolah",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                    }

                    val shareUrl = activePhoto.driveShareUrl
                    if (uiState.settings.slideshowShowQr && !shareUrl.isNullOrBlank()) {
                        val qrBmp = remember(shareUrl) { QrCodeGenerator.generateQrBitmap(shareUrl, 220) }
                        if (qrBmp != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                border = BorderStroke(2.dp, EditorialGold)
                            ) {
                                Column(
                                    modifier = Modifier.padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Image(
                                        bitmap = qrBmp.asImageBitmap(),
                                        contentDescription = "QR Foto Tayang",
                                        modifier = Modifier.size(86.dp)
                                    )
                                    Text(
                                        text = "SCAN UNDUH",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.Black
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Subtle Top Controls
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.55f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("slideshow_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Keluar Layar Tayang",
                            tint = Color.White
                        )
                    }
                    if (photos.size > 1) {
                        IconButton(
                            onClick = { isPlaying = !isPlaying },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("slideshow_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Jeda Slideshow" else "Lanjutkan Slideshow",
                                tint = EditorialGold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }
            }
        }
    }
}
