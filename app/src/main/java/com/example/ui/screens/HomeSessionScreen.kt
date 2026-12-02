package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.OperationMode
import com.example.ui.BoothUiState
import com.example.ui.components.StatusPill
import com.example.ui.components.ThemePreviewMiniCard
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.EditorialGoldDeep
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StudioTeal

@Composable
fun HomeSessionScreen(
    uiState: BoothUiState,
    onStartSession: (eventName: String, themeId: String) -> Unit,
    onContinueBooth: () -> Unit,
    onSelectTheme: (String) -> Unit,
    onSelectMode: (OperationMode) -> Unit,
    onOpenGallery: () -> Unit,
    onOpenSlideshow: () -> Unit,
    onOpenThemes: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestDriveLogin: () -> Unit
) {
    var sessionNameInput by remember {
        mutableStateOf(uiState.activeSession?.eventName ?: "Pameran Fotografi Sekolah 2026 - Hari 1")
    }
    LaunchedEffect(uiState.activeSession?.id) {
        uiState.activeSession?.eventName?.let { sessionNameInput = it }
    }

    val scrollState = rememberScrollState()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        Color(0xFF101520)
                    )
                )
            )
    ) {
        val isWide = maxWidth >= 840.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header & Live Hardware Status Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LENSABOOTH",
                        style = MaterialTheme.typography.labelMedium,
                        color = EditorialGold
                    )
                    Text(
                        text = "Pameran Fotografi Sekolah",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("home_settings_button")
                ) {
                    Icon(
                        imageVector = if (uiState.settings.pinLockEnabled) Icons.Default.Lock else Icons.Default.Settings,
                        contentDescription = "Pengaturan",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pengaturan")
                }
            }

            // Live Connectivity & Hardware Pills
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 8.dp)
            ) {
                item {
                    StatusPill(
                        label = "${uiState.settings.cameraSource.label.substringBefore(" (")}: ${if (uiState.isCameraReady) "Siap" else "Cek"}",
                        icon = Icons.Default.CameraAlt,
                        tint = if (uiState.isCameraReady) StatusEmerald else StatusAmber
                    )
                }
                item {
                    StatusPill(
                        label = if (uiState.networkStatus.isOnline) {
                            if (uiState.networkStatus.isWifi) "Wi-Fi Online" else "Seluler Online"
                        } else {
                            "Offline (Antre Lokal)"
                        },
                        icon = if (uiState.networkStatus.isOnline) Icons.Default.Wifi else Icons.Default.WifiOff,
                        tint = if (uiState.networkStatus.isOnline) StudioTeal else StatusAmber
                    )
                }
                item {
                    StatusPill(
                        label = if (uiState.isDriveTokenValid) {
                            uiState.settings.driveAccountEmail.ifBlank { "Google Drive Aktif" }
                        } else {
                            "Login Google Drive"
                        },
                        icon = if (uiState.isDriveTokenValid) Icons.Default.CloudDone else Icons.Default.CloudOff,
                        tint = if (uiState.isDriveTokenValid) StatusEmerald else StatusCrimson,
                        onClick = if (!uiState.isDriveTokenValid) onRequestDriveLogin else onOpenSettings
                    )
                }
                item {
                    StatusPill(
                        label = if (uiState.settings.autoPrintEnabled) {
                            "Cetak Auto: ${uiState.settings.printLayout.label}"
                        } else {
                            "Cetak Manual (${uiState.settings.printLayout.label})"
                        },
                        icon = Icons.Default.Print,
                        tint = EditorialGold
                    )
                }
            }

            // Low storage or Drive quota warning banners (PRD Section 10)
            if (uiState.availableStorageMb < 250L || uiState.isDriveQuotaWarning) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Peringatan",
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = if (uiState.isDriveQuotaWarning) {
                                "Kuota Google Drive hampir penuh (${uiState.driveQuotaSummary}). Foto tetap tersimpan lokal."
                            } else {
                                "Penyimpanan perangkat tersisa ${uiState.availableStorageMb} MB. Bersihkan foto yang sudah terunggah di Pengaturan."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    SessionConfigPanel(
                        modifier = Modifier.weight(1.25f),
                        uiState = uiState,
                        sessionName = sessionNameInput,
                        onSessionNameChange = { sessionNameInput = it },
                        onSelectMode = onSelectMode,
                        onStartNewSession = {
                            val themeId = uiState.activeTheme?.id ?: "theme_01"
                            onStartSession(sessionNameInput, themeId)
                        },
                        onContinueBooth = onContinueBooth
                    )
                    SessionStatsAndShortcutsPanel(
                        modifier = Modifier.weight(0.95f),
                        uiState = uiState,
                        onOpenGallery = onOpenGallery,
                        onOpenSlideshow = onOpenSlideshow,
                        onOpenThemes = onOpenThemes
                    )
                }
            } else {
                SessionConfigPanel(
                    modifier = Modifier.fillMaxWidth(),
                    uiState = uiState,
                    sessionName = sessionNameInput,
                    onSessionNameChange = { sessionNameInput = it },
                    onSelectMode = onSelectMode,
                    onStartNewSession = {
                        val themeId = uiState.activeTheme?.id ?: "theme_01"
                        onStartSession(sessionNameInput, themeId)
                    },
                    onContinueBooth = onContinueBooth
                )
                SessionStatsAndShortcutsPanel(
                    modifier = Modifier.fillMaxWidth(),
                    uiState = uiState,
                    onOpenGallery = onOpenGallery,
                    onOpenSlideshow = onOpenSlideshow,
                    onOpenThemes = onOpenThemes
                )
            }

            // Active Theme Carousel (20 built-in + custom themes)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Tema & Bingkai Aktif (${uiState.themes.size} Pilihan)",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = uiState.activeTheme?.let {
                                "Terpilih: ${it.name} (${it.aspectRatioEnum.label})"
                            } ?: "Pilih bingkai tema pameran",
                            style = MaterialTheme.typography.bodySmall,
                            color = EditorialGold
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenThemes,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("home_manage_themes_button")
                    ) {
                        Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kelola Tema")
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(uiState.themes, key = { it.id }) { theme ->
                        ThemePreviewMiniCard(
                            theme = theme,
                            isSelected = theme.id == uiState.activeTheme?.id,
                            onClick = { onSelectTheme(theme.id) }
                        )
                    }
                }
            }

            // Privacy Notice Banner (PRD Section 7)
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.PrivacyTip,
                        contentDescription = "Privasi",
                        tint = StudioTeal
                    )
                    Text(
                        text = "Privasi Siswa: Setiap kode QR hanya membuka tautan satu foto tersebut (folder Drive tetap privat milik admin) dan otomatis dihapus sesuai masa simpan (${uiState.settings.photoRetentionDays} hari).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SessionConfigPanel(
    modifier: Modifier,
    uiState: BoothUiState,
    sessionName: String,
    onSessionNameChange: (String) -> Unit,
    onSelectMode: (OperationMode) -> Unit,
    onStartNewSession: () -> Unit,
    onContinueBooth: () -> Unit
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Siapkan Sesi Photobooth",
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = sessionName,
                onValueChange = onSessionNameChange,
                label = { Text("Nama Acara / Sesi") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("session_name_input")
            )

            // Mode Operator vs Mode Mandiri (F-60)
            Text(
                text = "Mode Operasi (F-60)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ModeSelectCard(
                    modifier = Modifier.weight(1f),
                    title = "Mode Operator",
                    subtitle = "Kontrol penuh panitia, filter, cetak & antrean",
                    icon = Icons.Default.Person,
                    selected = uiState.settings.operationMode == OperationMode.OPERATOR,
                    onClick = { onSelectMode(OperationMode.OPERATOR) },
                    testTag = "mode_operator_card"
                )
                ModeSelectCard(
                    modifier = Modifier.weight(1f),
                    title = "Mode Mandiri",
                    subtitle = "Tombol besar, hitung mundur & alur otomatis",
                    icon = Icons.Default.TouchApp,
                    selected = uiState.settings.operationMode == OperationMode.SELF_SERVICE,
                    onClick = { onSelectMode(OperationMode.SELF_SERVICE) },
                    testTag = "mode_self_service_card"
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onContinueBooth,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(58.dp)
                        .testTag("start_booth_button"),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EditorialGold,
                        contentColor = EditorialGoldDeep
                    )
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (uiState.stats.total > 0) "Masuk Layar Booth" else "Mulai Sesi",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onStartNewSession,
                    modifier = Modifier
                        .weight(0.9f)
                        .height(58.dp)
                        .testTag("new_session_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text(
                        text = "Sesi Baru",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeSelectCard(
    modifier: Modifier,
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) {
            EditorialGold.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) EditorialGold else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) EditorialGold else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) EditorialGold else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun SessionStatsAndShortcutsPanel(
    modifier: Modifier,
    uiState: BoothUiState,
    onOpenGallery: () -> Unit,
    onOpenSlideshow: () -> Unit,
    onOpenThemes: () -> Unit
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Statistik Sesi Aktif",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = uiState.activeSession?.dateLabel.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = EditorialGold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile(Modifier.weight(1f), "Total", "${uiState.stats.total}", MaterialTheme.colorScheme.onSurface)
                StatTile(Modifier.weight(1f), "Terunggah", "${uiState.stats.uploaded}", StatusEmerald)
                StatTile(Modifier.weight(1f), "Antrean", "${uiState.stats.pending}", StatusAmber)
                StatTile(Modifier.weight(1f), "Gagal", "${uiState.stats.failed}", StatusCrimson)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickShortcutButton(
                    modifier = Modifier.weight(1f),
                    label = "Galeri Sesi",
                    icon = Icons.Default.PhotoLibrary,
                    onClick = onOpenGallery,
                    testTag = "home_gallery_shortcut"
                )
                QuickShortcutButton(
                    modifier = Modifier.weight(1f),
                    label = "Layar Tayang",
                    icon = Icons.Default.Slideshow,
                    onClick = onOpenSlideshow,
                    testTag = "home_slideshow_shortcut"
                )
                QuickShortcutButton(
                    modifier = Modifier.weight(1f),
                    label = "20+ Tema",
                    icon = Icons.Default.Palette,
                    onClick = onOpenThemes,
                    testTag = "home_themes_shortcut"
                )
            }
        }
    }
}

@Composable
private fun StatTile(
    modifier: Modifier,
    label: String,
    value: String,
    accent: Color
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QuickShortcutButton(
    modifier: Modifier,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        modifier = modifier
            .height(64.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = EditorialGold,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
