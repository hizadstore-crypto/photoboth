package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.BoothPhotoEntity
import com.example.data.model.PhotoStatus
import com.example.ui.BoothUiState
import com.example.ui.components.UploadStatusBadge
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.EditorialGoldDeep
import com.example.ui.theme.StatusCrimson
import java.io.File

import androidx.compose.material.icons.filled.Tune
import com.example.data.model.PrintLayout
import com.example.data.model.PrintOrientation
import com.example.data.model.PrintPaperSize
import com.example.ui.components.PrintOptionsDialog

private enum class GalleryFilter(val label: String) {
    ALL("Semua"),
    UPLOADED("Selesai"),
    PENDING("Antrean"),
    FAILED("Gagal")
}

@Composable
fun SessionGalleryScreen(
    uiState: BoothUiState,
    onOpenPhotoQr: (Long) -> Unit,
    onOpenSlideshow: () -> Unit,
    onPrintPhoto: (BoothPhotoEntity) -> Unit,
    onPrintLatestBatch: (List<BoothPhotoEntity>) -> Unit,
    onUpdatePrintConfig: (PrintPaperSize, PrintOrientation, PrintLayout) -> Unit,
    onRetrySingle: (Long) -> Unit,
    onRetryAllFailed: () -> Unit,
    onDeletePhoto: (Long) -> Unit
) {
    var selectedFilter by remember { mutableStateOf(GalleryFilter.ALL) }
    var inspectingPhoto by remember { mutableStateOf<BoothPhotoEntity?>(null) }
    var showPrintOptions by remember { mutableStateOf(false) }

    val filteredPhotos = remember(uiState.sessionPhotos, selectedFilter) {
        when (selectedFilter) {
            GalleryFilter.ALL -> uiState.sessionPhotos
            GalleryFilter.UPLOADED -> uiState.sessionPhotos.filter { it.photoStatus == PhotoStatus.UPLOADED }
            GalleryFilter.PENDING -> uiState.sessionPhotos.filter {
                it.photoStatus == PhotoStatus.WAITING_UPLOAD || it.photoStatus == PhotoStatus.UPLOADING
            }
            GalleryFilter.FAILED -> uiState.sessionPhotos.filter { it.photoStatus == PhotoStatus.FAILED }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Clean Studio Header + Slideshow icon button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Galeri Sesi",
                    style = MaterialTheme.typography.headlineLarge
                )
                Text(
                    text = "${uiState.stats.total} foto • ${uiState.stats.uploaded} terunggah ke Drive",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                IconButton(
                    onClick = onOpenSlideshow,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("gallery_slideshow_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Slideshow,
                        contentDescription = "Buka Layar Tayang",
                        tint = EditorialGold
                    )
                }
            }
        }

        // Dedicated proportional action bar (only shown when photos or pending items exist)
        val hasRetry = uiState.stats.failed > 0 || uiState.stats.pending > 0
        if (hasRetry || uiState.sessionPhotos.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hasRetry) {
                    Button(
                        onClick = onRetryAllFailed,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("gallery_retry_all_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EditorialGold,
                            contentColor = EditorialGoldDeep
                        )
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Unggah Ulang")
                    }
                }
                if (uiState.sessionPhotos.isNotEmpty()) {
                    OutlinedButton(
                        onClick = {
                            val count = uiState.settings.printLayout.photosPerSheet
                            onPrintLatestBatch(uiState.sessionPhotos.take(count))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("gallery_batch_print_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cetak ${uiState.settings.printPaperSize.shortLabel} (${uiState.settings.printLayout.photosPerSheet})")
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        IconButton(
                            onClick = { showPrintOptions = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("gallery_print_options_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Format Cetak",
                                tint = EditorialGold
                            )
                        }
                    }
                }
            }
        }

        // Horizontally scrollable Filter Chips (never cramped on phones)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(GalleryFilter.entries) { filter ->
                val badgeCount = when (filter) {
                    GalleryFilter.ALL -> uiState.stats.total
                    GalleryFilter.UPLOADED -> uiState.stats.uploaded
                    GalleryFilter.PENDING -> uiState.stats.pending
                    GalleryFilter.FAILED -> uiState.stats.failed
                }
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text("${filter.label} ($badgeCount)", maxLines = 1) }
                )
            }
        }

        if (filteredPhotos.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(56.dp)
                    )
                    Text(
                        text = "Belum ada foto pada kategori ini",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Foto yang diambil di layar Booth akan langsung muncul di sini lengkap dengan status unggah Google Drive.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 190.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredPhotos, key = { it.id }) { photo ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { inspectingPhoto = photo }
                            .testTag("gallery_photo_${photo.id}"),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(4f / 3f)
                                    .background(Color.Black)
                            ) {
                                AsyncImage(
                                    model = File(photo.processedPath),
                                    contentDescription = "Foto #${photo.sequenceNumber}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                UploadStatusBadge(
                                    status = photo.photoStatus,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Foto #${String.format("%03d", photo.sequenceNumber)}",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = if (photo.isPrinted) "Sudah dicetak" else "Ketuk untuk QR / Cetak",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.QrCode2,
                                    contentDescription = "Buka QR",
                                    tint = EditorialGold,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    inspectingPhoto?.let { photo ->
        AlertDialog(
            onDismissRequest = { inspectingPhoto = null },
            title = { Text("Foto #${String.format("%03d", photo.sequenceNumber)}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AsyncImage(
                        model = File(photo.processedPath),
                        contentDescription = "Preview galeri",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black)
                    )
                    UploadStatusBadge(status = photo.photoStatus)
                    if (!photo.errorMessage.isNullOrBlank()) {
                        Text(
                            text = photo.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusCrimson
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                inspectingPhoto = null
                                onOpenPhotoQr(photo.id)
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EditorialGold,
                                contentColor = EditorialGoldDeep
                            )
                        ) {
                            Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("QR Code")
                        }
                        OutlinedButton(
                            onClick = {
                                inspectingPhoto = null
                                onPrintPhoto(photo)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Cetak ${uiState.settings.printPaperSize.shortLabel}")
                        }
                    }
                    if (photo.photoStatus == PhotoStatus.FAILED || photo.photoStatus == PhotoStatus.PROCESSED) {
                        OutlinedButton(
                            onClick = {
                                inspectingPhoto = null
                                onRetrySingle(photo.id)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Unggah ke Google Drive")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectingPhoto = null }) {
                    Text("Tutup")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        inspectingPhoto = null
                        onDeletePhoto(photo.id)
                    }
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = StatusCrimson, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Hapus", color = StatusCrimson)
                }
            }
        )
    }

    if (showPrintOptions) {
        PrintOptionsDialog(
            initialPaperSize = uiState.settings.printPaperSize,
            initialOrientation = uiState.settings.printOrientation,
            initialLayout = uiState.settings.printLayout,
            onDismiss = { showPrintOptions = false },
            onSave = { size, orient, layout ->
                onUpdatePrintConfig(size, orient, layout)
                showPrintOptions = false
            },
            onSaveAndPrint = { size, orient, layout ->
                onUpdatePrintConfig(size, orient, layout)
                showPrintOptions = false
                if (uiState.sessionPhotos.isNotEmpty()) {
                    onPrintLatestBatch(uiState.sessionPhotos.take(layout.photosPerSheet))
                }
            }
        )
    }
}
