package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.OperationMode
import com.example.data.model.ThemeOrientationFilter
import com.example.ui.BoothUiState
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
        mutableStateOf(uiState.activeSession?.eventName ?: "Pameran Fotografi Sekolah 2026")
    }
    LaunchedEffect(uiState.activeSession?.id) {
        uiState.activeSession?.eventName?.let { sessionNameInput = it }
    }

    var themeOrientationFilter by remember { mutableStateOf(ThemeOrientationFilter.ALL) }
    val filteredHomeThemes = remember(uiState.themes, themeOrientationFilter) {
        when (themeOrientationFilter) {
            ThemeOrientationFilter.ALL -> uiState.themes
            ThemeOrientationFilter.LANDSCAPE -> uiState.themes.filter { it.isLandscapeTheme }
            ThemeOrientationFilter.PORTRAIT -> uiState.themes.filter { it.isPortraitTheme }
            ThemeOrientationFilter.SQUARE -> uiState.themes.filter { it.isSquareTheme }
        }
    }

    val scrollState = rememberScrollState()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        Color(0xFF0E1016)
                    )
                )
            )
    ) {
        val isWide = maxWidth >= 820.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 980.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // 1. Minimal Studio Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "LENSABOOTH STUDIO",
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = 2.sp,
                            color = EditorialGold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Siap Memotret",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("home_settings_button")
                        ) {
                            Icon(
                                imageVector = if (uiState.settings.pinLockEnabled) Icons.Default.Lock else Icons.Default.Settings,
                                contentDescription = "Pengaturan",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // 2. Whisper-Quiet Hardware Status Strip
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MinimalStatusDot(
                            label = if (uiState.isCameraReady) "Kamera Siap" else "Cek Kamera",
                            dotColor = if (uiState.isCameraReady) StatusEmerald else StatusAmber,
                            onClick = onOpenSettings
                        )
                        MinimalStatusDot(
                            label = if (uiState.networkStatus.isOnline) "Online" else "Offline",
                            dotColor = if (uiState.networkStatus.isOnline) StudioTeal else StatusAmber
                        )
                        MinimalStatusDot(
                            label = if (uiState.isDriveTokenValid) "Drive Aktif" else "Hubungkan Drive",
                            dotColor = if (uiState.isDriveTokenValid) StatusEmerald else StatusCrimson,
                            highlight = !uiState.isDriveTokenValid,
                            onClick = if (!uiState.isDriveTokenValid) onRequestDriveLogin else onOpenSettings
                        )
                    }
                }

                // Low storage or Drive quota warning (only shown when actually needed)
                if (uiState.availableStorageMb < 250L || uiState.isDriveQuotaWarning) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Peringatan",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (uiState.isDriveQuotaWarning) {
                                    "Kuota Drive hampir penuh (${uiState.driveQuotaSummary})."
                                } else {
                                    "Penyimpanan tersisa ${uiState.availableStorageMb} MB."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                // 3. Cohesive Hero Session Card
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        HeroSessionCard(
                            modifier = Modifier.weight(1.35f),
                            uiState = uiState,
                            sessionName = sessionNameInput,
                            onSessionNameChange = { sessionNameInput = it },
                            onSelectMode = onSelectMode,
                            onContinueBooth = onContinueBooth,
                            onStartNewSession = {
                                val themeId = uiState.activeTheme?.id ?: "theme_01"
                                onStartSession(sessionNameInput, themeId)
                            }
                        )
                        CompactSessionMetricsCard(
                            modifier = Modifier.weight(0.85f),
                            uiState = uiState,
                            onOpenGallery = onOpenGallery
                        )
                    }
                } else {
                    HeroSessionCard(
                        modifier = Modifier.fillMaxWidth(),
                        uiState = uiState,
                        sessionName = sessionNameInput,
                        onSessionNameChange = { sessionNameInput = it },
                        onSelectMode = onSelectMode,
                        onContinueBooth = onContinueBooth,
                        onStartNewSession = {
                            val themeId = uiState.activeTheme?.id ?: "theme_01"
                            onStartSession(sessionNameInput, themeId)
                        }
                    )
                }

                // 4. Active Theme Carousel
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Bingkai Aktif",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = uiState.activeTheme?.let {
                                    val poseInfo = if (it.requiredPoseCount > 1) " • ${it.requiredPoseCount} Pose" else ""
                                    "${it.name} • ${it.orientationLabel}$poseInfo"
                                } ?: "Pilih bingkai tema",
                                style = MaterialTheme.typography.bodySmall,
                                color = EditorialGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = onOpenThemes,
                            modifier = Modifier.testTag("home_manage_themes_button")
                        ) {
                            Text("Semua (${uiState.themes.size})", color = EditorialGold)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = EditorialGold,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeOrientationFilter.entries.forEach { filterOption ->
                            val count = when (filterOption) {
                                ThemeOrientationFilter.ALL -> uiState.themes.size
                                ThemeOrientationFilter.LANDSCAPE -> uiState.themes.count { it.isLandscapeTheme }
                                ThemeOrientationFilter.PORTRAIT -> uiState.themes.count { it.isPortraitTheme }
                                ThemeOrientationFilter.SQUARE -> uiState.themes.count { it.isSquareTheme }
                            }
                            FilterChip(
                                selected = themeOrientationFilter == filterOption,
                                onClick = { themeOrientationFilter = filterOption },
                                label = { Text("${filterOption.label} ($count)") },
                                modifier = Modifier.testTag("home_theme_filter_${filterOption.name.lowercase()}")
                            )
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(filteredHomeThemes, key = { it.id }) { theme ->
                            ThemePreviewMiniCard(
                                theme = theme,
                                isSelected = theme.id == uiState.activeTheme?.id,
                                onClick = { onSelectTheme(theme.id) }
                            )
                        }
                    }
                }

                // 5. Whisper-Quiet Footer
                Text(
                    text = "QR privat per foto • Auto-hapus Drive ${uiState.settings.photoRetentionDays} hari",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun MinimalStatusDot(
    label: String,
    dotColor: Color,
    highlight: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlight) dotColor else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HeroSessionCard(
    modifier: Modifier,
    uiState: BoothUiState,
    sessionName: String,
    onSessionNameChange: (String) -> Unit,
    onSelectMode: (OperationMode) -> Unit,
    onContinueBooth: () -> Unit,
    onStartNewSession: () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f))
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = sessionName,
                onValueChange = onSessionNameChange,
                label = { Text("Nama Acara") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = EditorialGold,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedLabelColor = EditorialGold
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("session_name_input")
            )

            // Clean 2-tab Segmented Mode Switcher
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ModeSegmentItem(
                        modifier = Modifier.weight(1f),
                        label = "Mode Operator",
                        selected = uiState.settings.operationMode == OperationMode.OPERATOR,
                        onClick = { onSelectMode(OperationMode.OPERATOR) },
                        testTag = "mode_operator_card"
                    )
                    ModeSegmentItem(
                        modifier = Modifier.weight(1f),
                        label = "Mode Mandiri",
                        selected = uiState.settings.operationMode == OperationMode.SELF_SERVICE,
                        onClick = { onSelectMode(OperationMode.SELF_SERVICE) },
                        testTag = "mode_self_service_card"
                    )
                }
            }

            // Primary Commanding CTA
            Button(
                onClick = onContinueBooth,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("start_booth_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EditorialGold,
                    contentColor = EditorialGoldDeep
                )
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (uiState.stats.total > 0) "Masuk Layar Booth" else "Mulai Photobooth",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            // Subtle compact stats + Sesi Baru text button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InlineMetric(value = "${uiState.stats.total}", label = "Foto", tint = MaterialTheme.colorScheme.onSurface)
                    InlineMetric(value = "${uiState.stats.uploaded}", label = "Drive", tint = StatusEmerald)
                    if (uiState.stats.pending + uiState.stats.failed > 0) {
                        InlineMetric(
                            value = "${uiState.stats.pending + uiState.stats.failed}",
                            label = "Antre",
                            tint = StatusAmber
                        )
                    }
                }

                TextButton(
                    onClick = onStartNewSession,
                    modifier = Modifier.testTag("new_session_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Sesi Baru",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeSegmentItem(
    modifier: Modifier,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(11.dp),
        color = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, EditorialGold.copy(alpha = 0.55f)) else null
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) EditorialGold else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun InlineMetric(
    value: String,
    label: String,
    tint: Color
) {
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = tint
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 2.dp)
        )
    }
}

@Composable
private fun CompactSessionMetricsCard(
    modifier: Modifier,
    uiState: BoothUiState,
    onOpenGallery: () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f))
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
                    text = "Ringkasan Sesi",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = uiState.activeSession?.dateLabel.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = EditorialGold
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile(Modifier.weight(1f), "Total", "${uiState.stats.total}", MaterialTheme.colorScheme.onSurface)
                StatTile(Modifier.weight(1f), "Drive", "${uiState.stats.uploaded}", StatusEmerald)
                StatTile(Modifier.weight(1f), "Antre", "${uiState.stats.pending + uiState.stats.failed}", StatusAmber)
            }
            TextButton(
                onClick = onOpenGallery,
                modifier = Modifier
                    .align(Alignment.End)
                    .testTag("home_gallery_shortcut")
            ) {
                Text("Buka Galeri", color = EditorialGold)
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = EditorialGold,
                    modifier = Modifier.size(16.dp)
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
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
