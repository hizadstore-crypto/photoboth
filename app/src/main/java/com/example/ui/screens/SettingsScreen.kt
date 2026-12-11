package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.BoothSettings
import com.example.data.model.CameraSource
import com.example.data.model.PrintLayout
import com.example.data.model.PrintOrientation
import com.example.data.model.PrintPaperSize
import com.example.ui.BoothUiState
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.EditorialGoldDeep
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StudioTeal

@Composable
fun SettingsScreen(
    uiState: BoothUiState,
    onBack: () -> Unit,
    onUpdateSettings: ((BoothSettings) -> BoothSettings) -> Unit,
    onSelectWatchFolder: (Uri, String) -> Unit,
    onRequestDriveSignIn: () -> Unit,
    onDisconnectDrive: () -> Unit,
    onReconnectCamera: () -> Unit,
    onRegenerateRemoteToken: () -> Unit,
    onCleanLocalOriginals: () -> Unit,
    onPurgeExpiredDrive: () -> Unit
) {
    val context = LocalContext.current
    val settings = uiState.settings

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val label = DocumentFile.fromTreeUri(context, uri)?.name ?: uri.lastPathSegment ?: "Folder Pilihan"
            onSelectWatchFolder(uri, label)
        }
    }

    var ftpPortText by remember(settings.ftpPort) { mutableStateOf(settings.ftpPort.toString()) }
    var ftpUserText by remember(settings.ftpUsername) { mutableStateOf(settings.ftpUsername) }
    var ftpPassText by remember(settings.ftpPassword) { mutableStateOf(settings.ftpPassword) }
    var remotePortText by remember(settings.remoteShutterPort) { mutableStateOf(settings.remoteShutterPort.toString()) }
    var driveRootText by remember(settings.driveRootFolderName) { mutableStateOf(settings.driveRootFolderName) }
    var pinText by remember(settings.adminPin) { mutableStateOf(settings.adminPin) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Column {
                Text(
                    text = "Pengaturan",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Kamera, Remote Shutter, Drive & Cetak",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 1. Camera Source & Sony A6400 Intake Settings (F-01..F-06, F-50, F-64)
        SettingsSectionCard(
            title = "Sumber Kamera & Koneksi Sony A6400",
            icon = Icons.Default.CameraAlt
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CameraSource.entries.forEach { source ->
                    FilterChip(
                        selected = settings.cameraSource == source,
                        onClick = { onUpdateSettings { it.copy(cameraSource = source) } },
                        label = { Text("${source.label} — ${source.subtitle}") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_camera_${source.name}")
                    )
                }
            }

            if (settings.cameraSource == CameraSource.WATCH_FOLDER) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Folder Aktif: ${settings.watchFolderLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioTeal
                )
                OutlinedButton(
                    onClick = { folderPickerLauncher.launch(null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_pick_folder_button")
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pilih Folder Pantau (Storage Access Framework)")
                }
            }

            if (settings.cameraSource == CameraSource.WIFI_FTP) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "IP Perangkat: ${uiState.networkStatus.localIp}:${settings.ftpPort}",
                    style = MaterialTheme.typography.labelMedium,
                    color = EditorialGold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ftpPortText,
                        onValueChange = {
                            ftpPortText = it.filter(Char::isDigit).take(5)
                            ftpPortText.toIntOrNull()?.takeIf { p -> p in 1024..65535 }?.let { validPort ->
                                onUpdateSettings { s -> s.copy(ftpPort = validPort) }
                            }
                        },
                        label = { Text("Port FTP") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                    OutlinedTextField(
                        value = ftpUserText,
                        onValueChange = {
                            ftpUserText = it
                            onUpdateSettings { s -> s.copy(ftpUsername = it) }
                        },
                        label = { Text("User FTP") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = ftpPassText,
                        onValueChange = {
                            ftpPassText = it
                            onUpdateSettings { s -> s.copy(ftpPassword = it) }
                        },
                        label = { Text("Sandi FTP") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedButton(
                    onClick = onReconnectCamera,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Mulai Ulang Server FTP Lokal")
                }
            }

            if (settings.cameraSource == CameraSource.USB_OTG) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Mode USB: ${uiState.usbState.connectionMode.label}  •  Perangkat USB: ${uiState.usbState.detectedUsbCount}",
                    style = MaterialTheme.typography.labelMedium,
                    color = EditorialGold
                )
                Text(
                    text = uiState.usbState.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioTeal
                )
                Text(
                    text = "Setelan Sony A6400: MENU → Setup → USB Connection → pilih PC Remote (agar kamera tetap bisa memotret saat terpasang).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onReconnectCamera,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Deteksi & Minta Izin Kamera USB OTG")
                }
            }
        }

        // 1B. Remote Shutter (Wi-Fi & Bluetooth)
        SettingsSectionCard(
            title = "Rana Jarak Jauh (Wi-Fi & Bluetooth)",
            icon = Icons.Default.SettingsRemote
        ) {
            SettingsSwitchRow(
                title = "Remote Shutter Wi-Fi (HP Kedua)",
                subtitle = "Aktifkan server tombol POTRET lokal yang bisa dibuka lewat browser HP lain tanpa aplikasi tambahan",
                checked = settings.remoteShutterEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(remoteShutterEnabled = v) } }
            )

            if (settings.remoteShutterEnabled) {
                OutlinedTextField(
                    value = remotePortText,
                    onValueChange = {
                        remotePortText = it.filter(Char::isDigit).take(5)
                        remotePortText.toIntOrNull()?.takeIf { p -> p in 1024..65535 }?.let { validPort ->
                            onUpdateSettings { s -> s.copy(remoteShutterPort = validPort) }
                        }
                    },
                    label = { Text("Port Server Remote (Default 8088)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val rs = uiState.remoteShutterState
                Text(
                    text = if (rs.isRunning) {
                        "Aktif: http://${rs.hostIp}:${rs.port}  •  Kode: ${rs.accessToken}"
                    } else {
                        rs.statusMessage
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (rs.isRunning) StatusEmerald else EditorialGold
                )
                if (rs.isRunning) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Remote Shutter URL", rs.connectUrl))
                                Toast.makeText(context, "Link remote disalin", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_copy_remote_url_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Salin Link")
                        }
                        OutlinedButton(
                            onClick = onRegenerateRemoteToken,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_regen_remote_token_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kode Baru")
                        }
                    }
                }
            }

            SettingsSwitchRow(
                title = "Remote Shutter Bluetooth / Tombol Volume",
                subtitle = "Gunakan tombol shutter Bluetooth (seperti AB Shutter 3) atau tombol Volume untuk memotret di layar Booth",
                checked = settings.bluetoothVolumeShutterEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(bluetoothVolumeShutterEnabled = v) } }
            )
        }

        // 2. Google Drive & Privacy Retention Settings
        SettingsSectionCard(
            title = "Google Drive & Masa Simpan",
            icon = if (uiState.isDriveTokenValid) Icons.Default.CloudDone else Icons.Default.CloudOff
        ) {
            if (uiState.isDriveTokenValid) {
                Text(
                    text = "Terhubung: ${settings.driveAccountEmail.ifBlank { "Akun Google Aktif" }}",
                    style = MaterialTheme.typography.titleSmall,
                    color = StatusEmerald
                )
                if (uiState.driveQuotaSummary.isNotBlank()) {
                    Text(
                        text = uiState.driveQuotaSummary,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onDisconnectDrive,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_disconnect_drive_button")
                ) {
                    Text("Putuskan Akun Google Drive", color = StatusCrimson)
                }
            } else {
                Text(
                    text = "Admin login satu kali (scope drive.file). Token disimpan terenkripsi dengan Android Keystore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onRequestDriveSignIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("settings_login_drive_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EditorialGold,
                        contentColor = EditorialGoldDeep
                    )
                ) {
                    Text("Login Google Drive (OAuth 2.0)")
                }
                if (uiState.appPackageName.isNotBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Info Kredensial OAuth Android (Google Cloud Console)",
                                style = MaterialTheme.typography.labelLarge,
                                color = EditorialGold
                            )
                            Text(
                                text = "Package: ${uiState.appPackageName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "SHA-1: ${uiState.appSigningSha1}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(
                                        ClipData.newPlainText(
                                            "LensaBooth SHA-1",
                                            uiState.appSigningSha1
                                        )
                                    )
                                    Toast.makeText(context, "SHA-1 disalin ke clipboard", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_copy_sha1_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Salin SHA-1 APK")
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = driveRootText,
                onValueChange = {
                    driveRootText = it
                    onUpdateSettings { s -> s.copy(driveRootFolderName = it) }
                },
                label = { Text("Folder Akar Drive (Struktur: Akar/Nama Acara/Tanggal)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            SettingsSwitchRow(
                title = "Upload Foto Asli ke Subfolder Terpisah",
                subtitle = "Simpan foto mentah tanpa frame di folder privat 'Foto Asli'",
                checked = settings.uploadOriginalToDrive,
                onCheckedChange = { v -> onUpdateSettings { it.copy(uploadOriginalToDrive = v) } }
            )

            SettingsSwitchRow(
                title = "Hanya Upload Lewat Wi-Fi",
                subtitle = "Tunda antrean WorkManager bila hanya memakai data seluler",
                checked = settings.wifiOnlyUpload,
                onCheckedChange = { v -> onUpdateSettings { it.copy(wifiOnlyUpload = v) } }
            )

            Text(
                text = "Masa Simpan Otomatis di Google Drive",
                style = MaterialTheme.typography.labelLarge
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(7, 14, 30).forEach { days ->
                    FilterChip(
                        selected = settings.photoRetentionDays == days,
                        onClick = { onUpdateSettings { it.copy(photoRetentionDays = days) } },
                        label = { Text("$days Hari") }
                    )
                }
            }

            OutlinedButton(
                onClick = onPurgeExpiredDrive,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Hapus Foto Kedaluwarsa di Drive Sekarang")
            }
        }

        // 3. Printing Settings for A6 / A5 / A4
        SettingsSectionCard(
            title = "Cetak Printer (A6 / A5 / A4)",
            icon = Icons.Default.Print
        ) {
            SettingsSwitchRow(
                title = "Cetak Otomatis Setiap Foto",
                subtitle = "Aktif: cetak langsung saat Lanjut. Nonaktif: cetak manual lewat tombol Cetak.",
                checked = settings.autoPrintEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(autoPrintEnabled = v) } }
            )

            Text("Ukuran Kertas Cetak (Default A6)", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PrintPaperSize.entries.forEach { size ->
                    FilterChip(
                        selected = settings.printPaperSize == size,
                        onClick = { onUpdateSettings { it.copy(printPaperSize = size) } },
                        label = { Text(size.label) }
                    )
                }
            }

            Text("Orientasi Cetak (Default Portrait)", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PrintOrientation.entries.forEach { orientation ->
                    FilterChip(
                        selected = settings.printOrientation == orientation,
                        onClick = { onUpdateSettings { it.copy(printOrientation = orientation) } },
                        label = { Text(orientation.label) }
                    )
                }
            }

            Text("Layout Foto per Lembar", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PrintLayout.entries.forEach { layout ->
                    FilterChip(
                        selected = settings.printLayout == layout,
                        onClick = { onUpdateSettings { it.copy(printLayout = layout) } },
                        label = { Text(layout.label) }
                    )
                }
            }

            SettingsSwitchRow(
                title = "Tampilkan Garis Potong (Cut Lines)",
                subtitle = "Garis putus-putus pembantu untuk layout 2 atau 4 foto per lembar",
                checked = settings.printCutLines,
                onCheckedChange = { v -> onUpdateSettings { it.copy(printCutLines = v) } }
            )
        }

        // 4. Kiosk Mode, PIN Lock & Timers
        SettingsSectionCard(
            title = "Kiosk, Kunci PIN & Jeda Otomatis",
            icon = Icons.Default.Lock
        ) {
            SettingsSwitchRow(
                title = "Mode Kiosk (Layar Selalu Menyala)",
                subtitle = "Cegah layar tidur dan kunci tombol keluar booth dengan PIN admin",
                checked = settings.kioskModeEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(kioskModeEnabled = v) } }
            )

            SettingsSwitchRow(
                title = "Kunci Pengaturan dengan PIN",
                subtitle = "Mencegah pengunjung mengubah konfigurasi kamera atau Drive",
                checked = settings.pinLockEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(pinLockEnabled = v) } }
            )

            OutlinedTextField(
                value = pinText,
                onValueChange = { raw ->
                    val digits = raw.filter(Char::isDigit).take(4)
                    pinText = digits
                    if (digits.length == 4) {
                        onUpdateSettings { it.copy(adminPin = digits) }
                    }
                },
                label = { Text("PIN Admin (4 Digit)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Hitung Mundur Pose Mode Mandiri", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0, 3, 5).forEach { sec ->
                    FilterChip(
                        selected = settings.countdownSeconds == sec,
                        onClick = { onUpdateSettings { it.copy(countdownSeconds = sec) } },
                        label = { Text(if (sec == 0) "Tanpa Jeda" else "$sec Detik") }
                    )
                }
            }

            Text("Jeda Otomatis Kembali dari Layar QR", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(10, 20, 30, 0).forEach { sec ->
                    FilterChip(
                        selected = settings.qrAutoReturnSeconds == sec,
                        onClick = { onUpdateSettings { it.copy(qrAutoReturnSeconds = sec) } },
                        label = { Text(if (sec == 0) "Manual" else "${sec}d") }
                    )
                }
            }

            SettingsSwitchRow(
                title = "Simpan Arsip Saat Operator Tekan Ulangi",
                subtitle = "Aktif: simpan foto sebagai arsip lokal. Nonaktif: hapus langsung.",
                checked = settings.retakeArchivesOriginal,
                onCheckedChange = { v -> onUpdateSettings { it.copy(retakeArchivesOriginal = v) } }
            )
        }

        // 5. Local Storage Management (PRD Section 6 & 10)
        SettingsSectionCard(
            title = "Penyimpanan Lokal & Pembersihan",
            icon = Icons.Default.Storage
        ) {
            Text(
                text = "Sisa ruang penyimpanan perangkat: ${uiState.availableStorageMb} MB",
                style = MaterialTheme.typography.labelMedium,
                color = StudioTeal
            )
            SettingsSwitchRow(
                title = "Bersihkan Foto Asli Otomatis Setelah Upload Sukses",
                subtitle = "Hemat ruang perangkat selama pemakaian 8 jam tanpa menghapus hasil berframe",
                checked = settings.autoCleanLocalAfterUpload,
                onCheckedChange = { v -> onUpdateSettings { it.copy(autoCleanLocalAfterUpload = v) } }
            )
            OutlinedButton(
                onClick = onCleanLocalOriginals,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_clean_local_button")
            ) {
                Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Bersihkan Foto Asli yang Sudah Terunggah")
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = EditorialGold)
                Text(text = title, style = MaterialTheme.typography.titleLarge)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
