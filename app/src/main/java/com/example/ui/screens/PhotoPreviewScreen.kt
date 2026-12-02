package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.local.BoothPhotoEntity
import com.example.data.local.BoothThemeEntity
import com.example.data.model.OperationMode
import com.example.data.model.PhotoFilter
import com.example.ui.BoothUiState
import com.example.ui.components.StatusPill
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.EditorialGoldDeep
import com.example.ui.theme.StudioTeal
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun PhotoPreviewScreen(
    photo: BoothPhotoEntity?,
    uiState: BoothUiState,
    onApplyFilter: (BoothPhotoEntity, PhotoFilter) -> Unit,
    onApplyTheme: (BoothPhotoEntity, BoothThemeEntity) -> Unit,
    onRetake: (Long) -> Unit,
    onContinue: (BoothPhotoEntity) -> Unit,
    onPrint: (BoothPhotoEntity) -> Unit
) {
    if (photo == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = EditorialGold)
        }
        return
    }

    val isSelfService = uiState.settings.operationMode == OperationMode.SELF_SERVICE
    val autoAdvanceTotal = if (isSelfService) uiState.settings.previewAutoAdvanceSeconds else 0
    var remainingSec by remember(photo.id, autoAdvanceTotal) { mutableIntStateOf(autoAdvanceTotal) }

    LaunchedEffect(photo.id, autoAdvanceTotal, uiState.isProcessingPhoto) {
        if (autoAdvanceTotal > 0 && !uiState.isProcessingPhoto) {
            var current = autoAdvanceTotal
            while (current > 0) {
                remainingSec = current
                delay(1000L)
                current--
            }
            remainingSec = 0
            onContinue(photo)
        }
    }

    val currentFilter = runCatching { PhotoFilter.valueOf(photo.filterName) }.getOrDefault(PhotoFilter.NONE)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(18.dp)
    ) {
        val isWide = maxWidth >= 780.dp

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                PreviewPhotoStage(
                    modifier = Modifier
                        .weight(1.45f)
                        .fillMaxHeight(),
                    photo = photo,
                    isProcessing = uiState.isProcessingPhoto,
                    lastProcessingMs = uiState.lastProcessingMs
                )
                PreviewActionsSidebar(
                    modifier = Modifier
                        .weight(0.9f)
                        .fillMaxHeight(),
                    photo = photo,
                    uiState = uiState,
                    currentFilter = currentFilter,
                    remainingSec = remainingSec,
                    autoAdvanceTotal = autoAdvanceTotal,
                    onApplyFilter = { onApplyFilter(photo, it) },
                    onApplyTheme = { onApplyTheme(photo, it) },
                    onRetake = { onRetake(photo.id) },
                    onPrint = { onPrint(photo) },
                    onContinue = { onContinue(photo) }
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                PreviewPhotoStage(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    photo = photo,
                    isProcessing = uiState.isProcessingPhoto,
                    lastProcessingMs = uiState.lastProcessingMs
                )
                PreviewActionsSidebar(
                    modifier = Modifier.fillMaxWidth(),
                    photo = photo,
                    uiState = uiState,
                    currentFilter = currentFilter,
                    remainingSec = remainingSec,
                    autoAdvanceTotal = autoAdvanceTotal,
                    onApplyFilter = { onApplyFilter(photo, it) },
                    onApplyTheme = { onApplyTheme(photo, it) },
                    onRetake = { onRetake(photo.id) },
                    onPrint = { onPrint(photo) },
                    onContinue = { onContinue(photo) }
                )
            }
        }
    }
}

@Composable
private fun PreviewPhotoStage(
    modifier: Modifier,
    photo: BoothPhotoEntity,
    isProcessing: Boolean,
    lastProcessingMs: Long
) {
    val context = LocalContext.current
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = Color(0xFF0A0C10),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val file = File(photo.processedPath)
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(file)
                    .memoryCacheKey("${photo.processedPath}_${file.lastModified()}")
                    .diskCacheKey("${photo.processedPath}_${file.lastModified()}")
                    .crossfade(true)
                    .build(),
                contentDescription = "Preview foto berframe #${photo.sequenceNumber}",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
                    .clip(RoundedCornerShape(10.dp))
            )

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusPill(
                    label = "FOTO #${String.format("%03d", photo.sequenceNumber)}",
                    icon = Icons.Default.CheckCircle,
                    tint = EditorialGold
                )
                if (lastProcessingMs > 0L) {
                    StatusPill(
                        label = "${lastProcessingMs} ms",
                        icon = Icons.Default.Timer,
                        tint = StudioTeal
                    )
                }
            }

            if (isProcessing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = EditorialGold)
                }
            }
        }
    }
}

@Composable
private fun PreviewActionsSidebar(
    modifier: Modifier,
    photo: BoothPhotoEntity,
    uiState: BoothUiState,
    currentFilter: PhotoFilter,
    remainingSec: Int,
    autoAdvanceTotal: Int,
    onApplyFilter: (PhotoFilter) -> Unit,
    onApplyTheme: (BoothThemeEntity) -> Unit,
    onRetake: () -> Unit,
    onPrint: () -> Unit,
    onContinue: () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Preview Hasil Berframe",
                style = MaterialTheme.typography.headlineSmall
            )

            if (autoAdvanceTotal > 0 && remainingSec > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Otomatis lanjut ke QR dalam $remainingSec detik...",
                        style = MaterialTheme.typography.labelMedium,
                        color = EditorialGold
                    )
                    LinearProgressIndicator(
                        progress = { remainingSec.toFloat() / autoAdvanceTotal.toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = EditorialGold
                    )
                }
            }

            // Quick Filter Selector (F-24)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Filter Warna Cepat",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PhotoFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = currentFilter == filter,
                            onClick = { onApplyFilter(filter) },
                            label = { Text(filter.label, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Quick Theme Switcher (Operator Mode)
            if (uiState.settings.operationMode == OperationMode.OPERATOR) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Ganti Bingkai Cepat",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(uiState.themes.take(12), key = { it.id }) { theme ->
                            FilterChip(
                                selected = photo.themeId == theme.id,
                                onClick = { onApplyTheme(theme) },
                                label = { Text(theme.name, maxLines = 1) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Primary Action: Lanjut & Unggah ke Drive -> QR
            Button(
                onClick = onContinue,
                enabled = !uiState.isProcessingPhoto,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .testTag("preview_continue_button"),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = EditorialGold,
                    contentColor = EditorialGoldDeep
                )
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (uiState.settings.autoPrintEnabled) "Lanjut, Cetak & QR" else "Lanjut & Tampilkan QR",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRetake,
                    enabled = !uiState.isProcessingPhoto,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("preview_retake_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(Icons.Default.Replay, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ulangi")
                }

                OutlinedButton(
                    onClick = onPrint,
                    enabled = !uiState.isProcessingPhoto,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("preview_print_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(Icons.Default.Print, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cetak A4")
                }
            }
        }
    }
}
