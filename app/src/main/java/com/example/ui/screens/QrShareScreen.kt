package com.example.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.local.BoothPhotoEntity
import com.example.data.model.PhotoStatus
import com.example.engine.QrCodeGenerator
import com.example.ui.BoothUiState
import com.example.ui.components.UploadStatusBadge
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.EditorialGoldDeep
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StudioTeal
import kotlinx.coroutines.delay
import java.io.File
import java.util.concurrent.TimeUnit

import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.mutableStateOf
import com.example.data.model.PrintLayout
import com.example.data.model.PrintOrientation
import com.example.data.model.PrintPaperSize
import com.example.ui.components.PrintOptionsDialog

@Composable
fun QrShareScreen(
    photo: BoothPhotoEntity?,
    uiState: BoothUiState,
    onPrint: (BoothPhotoEntity) -> Unit,
    onUpdatePrintConfig: (PrintPaperSize, PrintOrientation, PrintLayout) -> Unit,
    onRetryUpload: (Long) -> Unit,
    onRequestDriveLogin: () -> Unit,
    onDoneNextPhoto: () -> Unit
) {
    val context = LocalContext.current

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

    val autoReturnSec = uiState.settings.qrAutoReturnSeconds
    var remainingSec by remember(photo.id, photo.status, autoReturnSec) {
        mutableIntStateOf(autoReturnSec)
    }

    // Only run auto-return countdown once QR is displayed (uploaded) so visitors have full scan window
    LaunchedEffect(photo.id, photo.status, autoReturnSec) {
        if (photo.photoStatus == PhotoStatus.UPLOADED && autoReturnSec > 0) {
            var current = autoReturnSec
            while (current > 0) {
                remainingSec = current
                delay(1000L)
                current--
            }
            onDoneNextPhoto()
        }
    }

    val qrBitmap = remember(photo.driveShareUrl) {
        photo.driveShareUrl?.let { QrCodeGenerator.generateQrBitmap(it, sizePx = 680) }
    }

    val daysLeft = remember(photo.expiresAt) {
        photo.expiresAt?.let { exp ->
            val diff = (exp - System.currentTimeMillis()).coerceAtLeast(0L)
            TimeUnit.MILLISECONDS.toDays(diff).coerceAtLeast(1L)
        }
    }

    var showPrintOptions by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(18.dp)
    ) {
        val isWide = maxWidth >= 820.dp

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                FramedPhotoDisplay(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight(),
                    photo = photo
                )
                QrAndActionsPanel(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    context = context,
                    photo = photo,
                    uiState = uiState,
                    qrBitmap = qrBitmap,
                    daysLeft = daysLeft,
                    remainingSec = remainingSec,
                    autoReturnSec = autoReturnSec,
                    onPrint = { onPrint(photo) },
                    onOpenPrintOptions = { showPrintOptions = true },
                    onRetryUpload = { onRetryUpload(photo.id) },
                    onRequestDriveLogin = onRequestDriveLogin,
                    onDoneNextPhoto = onDoneNextPhoto
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                QrAndActionsPanel(
                    modifier = Modifier.fillMaxWidth(),
                    context = context,
                    photo = photo,
                    uiState = uiState,
                    qrBitmap = qrBitmap,
                    daysLeft = daysLeft,
                    remainingSec = remainingSec,
                    autoReturnSec = autoReturnSec,
                    onPrint = { onPrint(photo) },
                    onOpenPrintOptions = { showPrintOptions = true },
                    onRetryUpload = { onRetryUpload(photo.id) },
                    onRequestDriveLogin = onRequestDriveLogin,
                    onDoneNextPhoto = onDoneNextPhoto
                )
                FramedPhotoDisplay(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    photo = photo
                )
            }
        }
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
                onPrint(photo)
            }
        )
    }
}

@Composable
private fun FramedPhotoDisplay(
    modifier: Modifier,
    photo: BoothPhotoEntity
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = Color(0xFF0A0C10),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AsyncImage(
                model = File(photo.processedPath),
                contentDescription = "Hasil foto pameran #${photo.sequenceNumber}",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
            UploadStatusBadge(
                status = photo.photoStatus,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
            )
        }
    }
}

@Composable
private fun QrAndActionsPanel(
    modifier: Modifier,
    context: Context,
    photo: BoothPhotoEntity,
    uiState: BoothUiState,
    qrBitmap: android.graphics.Bitmap?,
    daysLeft: Long?,
    remainingSec: Int,
    autoReturnSec: Int,
    onPrint: () -> Unit,
    onOpenPrintOptions: () -> Unit,
    onRetryUpload: () -> Unit,
    onRequestDriveLogin: () -> Unit,
    onDoneNextPhoto: () -> Unit
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Pindai QR untuk Unduh Foto",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )

            when {
                photo.photoStatus == PhotoStatus.UPLOADED && qrBitmap != null -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(3.dp, EditorialGold)
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "QR Code tautan Google Drive foto #${photo.sequenceNumber}",
                            modifier = Modifier
                                .padding(14.dp)
                                .size(230.dp)
                                .testTag("qr_code_image")
                        )
                    }

                    Text(
                        text = "Tautan ini hanya membuka foto ini saja (bukan folder pameran).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    if (daysLeft != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = StudioTeal,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Masa simpan Drive: tersisa $daysLeft hari sebelum dihapus otomatis",
                                style = MaterialTheme.typography.labelMedium,
                                color = StudioTeal
                            )
                        }
                    }

                    if (autoReturnSec > 0) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Kembali ke layar potret dalam $remainingSec detik",
                                style = MaterialTheme.typography.labelSmall,
                                color = EditorialGold
                            )
                            LinearProgressIndicator(
                                progress = { remainingSec.toFloat() / autoReturnSec.toFloat() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = EditorialGold
                            )
                        }
                    }
                }

                photo.photoStatus == PhotoStatus.WAITING_UPLOAD || photo.photoStatus == PhotoStatus.UPLOADING -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (!uiState.isDriveTokenValid) {
                                Icon(
                                    imageVector = Icons.Default.CloudOff,
                                    contentDescription = null,
                                    tint = StatusAmber,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = "Google Drive Belum Terhubung",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = StatusAmber
                                )
                                Text(
                                    text = "Foto sudah aman tersimpan lokal. Login Google Drive untuk mengunggah otomatis dan menampilkan QR code.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = onRequestDriveLogin,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("qr_login_drive_button")
                                ) {
                                    Text("Login Google Drive Sekarang")
                                }
                            } else if (!uiState.networkStatus.isOnline) {
                                Icon(
                                    imageVector = Icons.Default.CloudOff,
                                    contentDescription = null,
                                    tint = StatusAmber,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = "Mode Offline — Foto Dalam Antrean",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = StatusAmber
                                )
                                Text(
                                    text = "Internet sedang terputus. Foto aman tersimpan lokal dan akan otomatis terunggah ke Google Drive begitu koneksi pulih.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            } else {
                                CircularProgressIndicator(color = StudioTeal)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null, tint = StudioTeal)
                                    Text(
                                        text = "Mengunggah ke Google Drive...",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = StudioTeal
                                    )
                                }
                                Text(
                                    text = "QR code akan muncul otomatis begitu unggahan selesai.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                else -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = StatusCrimson,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "Upload Belum Berhasil",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = photo.errorMessage ?: "Periksa koneksi internet atau login Google Drive.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                textAlign = TextAlign.Center
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onRetryUpload,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("qr_retry_upload_button")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Coba Unggah Lagi")
                                }
                                if (!uiState.isDriveTokenValid) {
                                    OutlinedButton(
                                        onClick = onRequestDriveLogin,
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Login Drive")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Secondary Share & Print Buttons (F-42, F-43)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onPrint,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("qr_print_button")
                ) {
                    Icon(Icons.Default.Print, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cetak ${uiState.settings.printPaperSize.shortLabel}")
                }

                OutlinedButton(
                    onClick = { sharePhotoOrLink(context, photo) },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("qr_share_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (photo.driveShareUrl != null) "Bagikan Tautan" else "Bagikan Foto")
                }
            }

            OutlinedButton(
                onClick = onOpenPrintOptions,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("qr_print_options_button")
            ) {
                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Kertas: ${uiState.settings.printPaperSize.shortLabel} • ${uiState.settings.printOrientation.label} • ${uiState.settings.printLayout.photosPerSheet} Foto",
                    maxLines = 1
                )
            }

            // Primary Next Photo / Send Later Button
            Button(
                onClick = onDoneNextPhoto,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("qr_next_photo_button"),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = EditorialGold,
                    contentColor = EditorialGoldDeep
                )
            ) {
                Text(
                    text = if (photo.photoStatus == PhotoStatus.UPLOADED) {
                        "Selesai • Foto Berikutnya"
                    } else {
                        "Kirim Nanti & Foto Berikutnya"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
            }
        }
    }
}

private fun sharePhotoOrLink(context: Context, photo: BoothPhotoEntity) {
    val shareUrl = photo.driveShareUrl
    if (!shareUrl.isNullOrBlank()) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Foto Pameran Fotografi Sekolah")
            putExtra(
                Intent.EXTRA_TEXT,
                "Halo! Unduh foto kenangan pameran fotografi sekolah kamu di tautan berikut:\n$shareUrl"
            )
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan Tautan Foto"))
    } else {
        val file = File(photo.processedPath)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan Foto Lokal"))
    }
}
