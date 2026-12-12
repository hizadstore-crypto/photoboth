package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.BoothThemeEntity
import com.example.data.local.TemplateSlot
import com.example.data.model.AspectRatioPreset
import com.example.data.model.LogoPosition
import com.example.data.model.PhotoFilter
import com.example.data.model.ThemeOrientationFilter
import com.example.engine.ManualSlotGridPreset
import com.example.engine.PngSlotDetectionResult
import com.example.engine.PngSlotDetector
import com.example.ui.BoothUiState
import com.example.ui.components.ThemePreviewMiniCard
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.EditorialGoldDeep
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StudioTeal
import kotlin.math.roundToInt

@Composable
fun ThemeManagerScreen(
    uiState: BoothUiState,
    onSelectTheme: (String) -> Unit,
    onImportSchoolLogo: (Uri) -> Unit,
    onCreateCustomTheme: (
        name: String,
        titleText: String,
        subtitleText: String,
        watermarkText: String,
        aspectRatio: AspectRatioPreset,
        logoPosition: LogoPosition,
        defaultFilter: PhotoFilter,
        framePngUri: Uri?,
        logoUri: Uri?,
        slots: List<TemplateSlot>,
        duplicateDualStrip: Boolean
    ) -> Unit,
    onDeleteTheme: (String) -> Unit,
    onRestoreDefaultThemes: () -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var themePendingDelete by remember { mutableStateOf<BoothThemeEntity?>(null) }
    var orientationFilter by remember { mutableStateOf(ThemeOrientationFilter.ALL) }

    val landscapeThemes = remember(uiState.themes) { uiState.themes.filter { it.isLandscapeTheme } }
    val portraitThemes = remember(uiState.themes) { uiState.themes.filter { it.isPortraitTheme } }
    val squareThemes = remember(uiState.themes) { uiState.themes.filter { it.isSquareTheme } }
    val deletedDefaultsCount = uiState.settings.deletedDefaultThemeIds.size

    val schoolLogoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onImportSchoolLogo(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Tema & Bingkai",
                style = MaterialTheme.typography.headlineLarge
            )
            Text(
                text = "${uiState.themes.size} tema siap pakai • Mendukung frame PNG multi-kotak & strip 2×3",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    schoolLogoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("themes_import_school_logo_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (uiState.settings.schoolLogoPath.isNotBlank()) "Ganti Logo" else "Logo Sekolah")
            }
            Button(
                onClick = { showCreateDialog = true },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("themes_add_custom_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EditorialGold,
                    contentColor = EditorialGoldDeep
                )
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Impor PNG")
            }
        }

        if (deletedDefaultsCount > 0) {
            OutlinedButton(
                onClick = onRestoreDefaultThemes,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("themes_restore_defaults_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp), tint = EditorialGold)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Pulihkan Tema Bawaan ($deletedDefaultsCount terhapus)", color = EditorialGold)
            }
        }

        if (uiState.settings.schoolLogoPath.isNotBlank()) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, StudioTeal.copy(alpha = 0.4f))
            ) {
                Text(
                    text = "Logo sekolah aktif & otomatis ditempelkan pada bingkai tema yang dipilih.",
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioTeal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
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
                    ThemeOrientationFilter.LANDSCAPE -> landscapeThemes.size
                    ThemeOrientationFilter.PORTRAIT -> portraitThemes.size
                    ThemeOrientationFilter.SQUARE -> squareThemes.size
                }
                FilterChip(
                    selected = orientationFilter == filterOption,
                    onClick = { orientationFilter = filterOption },
                    label = { Text("${filterOption.label} ($count)") },
                    modifier = Modifier.testTag("themes_filter_${filterOption.name.lowercase()}")
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 175.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            when (orientationFilter) {
                ThemeOrientationFilter.ALL -> {
                    if (landscapeThemes.isNotEmpty()) {
                        item(key = "header_landscape", span = { GridItemSpan(maxLineSpan) }) {
                            ThemeGroupHeader(
                                title = "Tema Landscape",
                                count = landscapeThemes.size
                            )
                        }
                        items(landscapeThemes, key = { it.id }) { theme ->
                            ThemeGridItem(
                                theme = theme,
                                isSelected = theme.id == uiState.activeTheme?.id,
                                canDelete = uiState.themes.size > 1,
                                onSelectTheme = onSelectTheme,
                                onRequestDeleteTheme = { themePendingDelete = theme }
                            )
                        }
                    }
                    if (portraitThemes.isNotEmpty()) {
                        item(key = "header_portrait", span = { GridItemSpan(maxLineSpan) }) {
                            ThemeGroupHeader(
                                title = "Tema Portrait",
                                count = portraitThemes.size
                            )
                        }
                        items(portraitThemes, key = { it.id }) { theme ->
                            ThemeGridItem(
                                theme = theme,
                                isSelected = theme.id == uiState.activeTheme?.id,
                                canDelete = uiState.themes.size > 1,
                                onSelectTheme = onSelectTheme,
                                onRequestDeleteTheme = { themePendingDelete = theme }
                            )
                        }
                    }
                    if (squareThemes.isNotEmpty()) {
                        item(key = "header_square", span = { GridItemSpan(maxLineSpan) }) {
                            ThemeGroupHeader(
                                title = "Tema Persegi 1:1",
                                count = squareThemes.size
                            )
                        }
                        items(squareThemes, key = { it.id }) { theme ->
                            ThemeGridItem(
                                theme = theme,
                                isSelected = theme.id == uiState.activeTheme?.id,
                                canDelete = uiState.themes.size > 1,
                                onSelectTheme = onSelectTheme,
                                onRequestDeleteTheme = { themePendingDelete = theme }
                            )
                        }
                    }
                }
                ThemeOrientationFilter.LANDSCAPE -> {
                    items(landscapeThemes, key = { it.id }) { theme ->
                        ThemeGridItem(
                            theme = theme,
                            isSelected = theme.id == uiState.activeTheme?.id,
                            canDelete = uiState.themes.size > 1,
                            onSelectTheme = onSelectTheme,
                            onRequestDeleteTheme = { themePendingDelete = theme }
                        )
                    }
                }
                ThemeOrientationFilter.PORTRAIT -> {
                    items(portraitThemes, key = { it.id }) { theme ->
                        ThemeGridItem(
                            theme = theme,
                            isSelected = theme.id == uiState.activeTheme?.id,
                            canDelete = uiState.themes.size > 1,
                            onSelectTheme = onSelectTheme,
                            onRequestDeleteTheme = { themePendingDelete = theme }
                        )
                    }
                }
                ThemeOrientationFilter.SQUARE -> {
                    items(squareThemes, key = { it.id }) { theme ->
                        ThemeGridItem(
                            theme = theme,
                            isSelected = theme.id == uiState.activeTheme?.id,
                            canDelete = uiState.themes.size > 1,
                            onSelectTheme = onSelectTheme,
                            onRequestDeleteTheme = { themePendingDelete = theme }
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateCustomThemeDialog(
            defaultTitle = uiState.activeSession?.eventName ?: "Pameran Fotografi Sekolah 2026",
            onDismiss = { showCreateDialog = false },
            onSave = { name, title, sub, wm, ratio, logoPos, filter, frameUri, logoUri, slots, dualMirror ->
                showCreateDialog = false
                onCreateCustomTheme(
                    name,
                    title,
                    sub,
                    wm,
                    ratio,
                    logoPos,
                    filter,
                    frameUri,
                    logoUri,
                    slots,
                    dualMirror
                )
            }
        )
    }

    themePendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { themePendingDelete = null },
            title = { Text("Hapus Tema?") },
            text = {
                Text(
                    if (target.isCustom) {
                        "Tema kustom \"${target.name}\" akan dihapus permanen."
                    } else {
                        "Tema bawaan \"${target.name}\" akan dihapus dari daftar. Anda bisa memulihkannya lagi kapan saja lewat tombol Pulihkan Tema Bawaan."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        themePendingDelete = null
                        onDeleteTheme(target.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusCrimson,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("theme_confirm_delete_button")
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { themePendingDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun ThemeGroupHeader(
    title: String,
    count: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = EditorialGold
        )
        Text(
            text = "$count tema",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ThemeGridItem(
    theme: BoothThemeEntity,
    isSelected: Boolean,
    canDelete: Boolean,
    onSelectTheme: (String) -> Unit,
    onRequestDeleteTheme: () -> Unit
) {
    Column(horizontalAlignment = Alignment.End) {
        ThemePreviewMiniCard(
            theme = theme,
            isSelected = isSelected,
            onClick = { onSelectTheme(theme.id) },
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (theme.isCustom) "Kustom" else "Bawaan",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp)
            )
            IconButton(
                onClick = onRequestDeleteTheme,
                enabled = canDelete,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("theme_delete_button_${theme.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Hapus tema ${theme.name}",
                    tint = if (canDelete) StatusCrimson else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CreateCustomThemeDialog(
    defaultTitle: String,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        titleText: String,
        subtitleText: String,
        watermarkText: String,
        aspectRatio: AspectRatioPreset,
        logoPosition: LogoPosition,
        defaultFilter: PhotoFilter,
        framePngUri: Uri?,
        logoUri: Uri?,
        slots: List<TemplateSlot>,
        duplicateDualStrip: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("Frame Strip Kustom") }
    var titleText by remember { mutableStateOf(defaultTitle) }
    var subtitleText by remember { mutableStateOf("") }
    var watermarkText by remember { mutableStateOf("") }
    var aspectRatio by remember { mutableStateOf(AspectRatioPreset.RATIO_2_3) }
    var logoPosition by remember { mutableStateOf(LogoPosition.TOP_LEFT) }
    var filter by remember { mutableStateOf(PhotoFilter.NONE) }
    var frameUri by remember { mutableStateOf<Uri?>(null) }
    var logoUri by remember { mutableStateOf<Uri?>(null) }

    var isDetectingSlots by remember { mutableStateOf(false) }
    var detectionResult by remember { mutableStateOf<PngSlotDetectionResult?>(null) }
    var dualStripMirror by remember { mutableStateOf(true) }
    var manualPreset by remember { mutableStateOf(ManualSlotGridPreset.AUTO) }

    val framePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            frameUri = uri
            manualPreset = ManualSlotGridPreset.AUTO
        }
    }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) logoUri = uri }

    LaunchedEffect(frameUri, dualStripMirror) {
        val uri = frameUri ?: return@LaunchedEffect
        isDetectingSlots = true
        val res = PngSlotDetector.detectSlotsFromUri(context, uri, dualStripMirror)
        detectionResult = res
        isDetectingSlots = false
        if (res.imageWidth > 0 && res.imageHeight > 0) {
            val ratio = res.imageWidth.toFloat() / res.imageHeight.toFloat()
            aspectRatio = when {
                ratio > 1.05f -> AspectRatioPreset.RATIO_3_2
                ratio >= 0.95f -> AspectRatioPreset.RATIO_1_1
                ratio < 0.78f -> AspectRatioPreset.RATIO_2_3
                else -> AspectRatioPreset.RATIO_4_5
            }
        }
    }

    val effectiveSlots: List<TemplateSlot> = remember(manualPreset, detectionResult) {
        if (manualPreset == ManualSlotGridPreset.AUTO) {
            detectionResult?.slots.orEmpty()
        } else {
            PngSlotDetector.buildPresetSlots(manualPreset)
        }
    }

    val effectiveUniquePoses = remember(effectiveSlots) {
        if (effectiveSlots.isEmpty()) 1 else effectiveSlots.map { it.poseIndex }.distinct().size.coerceAtLeast(1)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Impor Template Frame PNG") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Step 1: Pick PNG first so auto-detection shows up right away
                Button(
                    onClick = {
                        framePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("custom_theme_pick_png_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EditorialGold,
                        contentColor = EditorialGoldDeep
                    )
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (frameUri != null) "Ganti File Frame PNG ✓" else "Pilih File Template PNG Transparan")
                }

                // Live preview of PNG + detected cutout boxes
                if (frameUri != null) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (isDetectingSlots) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = EditorialGold,
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        text = "Mendeteksi kotak foto transparan...",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            } else {
                                val imgW = detectionResult?.imageWidth?.takeIf { it > 0 } ?: 1200
                                val imgH = detectionResult?.imageHeight?.takeIf { it > 0 } ?: 1800
                                val previewAspect = (imgW.toFloat() / imgH.toFloat()).coerceIn(0.45f, 1.8f)

                                BoxWithConstraints(
                                    modifier = Modifier
                                        .fillMaxWidth(0.72f)
                                        .aspectRatio(previewAspect)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF1F2633))
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                                ) {
                                    AsyncImage(
                                        model = frameUri,
                                        contentDescription = "Preview Template PNG",
                                        contentScale = ContentScale.FillBounds,
                                        modifier = Modifier.fillMaxSize()
                                    )

                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        effectiveSlots.forEach { slot ->
                                            val l = slot.left * size.width
                                            val t = slot.top * size.height
                                            val rw = (slot.right - slot.left) * size.width
                                            val rh = (slot.bottom - slot.top) * size.height
                                            drawRect(
                                                color = EditorialGold.copy(alpha = 0.22f),
                                                topLeft = Offset(l, t),
                                                size = Size(rw, rh)
                                            )
                                            drawRect(
                                                color = EditorialGold,
                                                topLeft = Offset(l, t),
                                                size = Size(rw, rh),
                                                style = Stroke(width = 3f)
                                            )
                                        }
                                    }

                                    // Numbered pose badges centered on each detected slot
                                    val boxW = constraints.maxWidth.toFloat()
                                    val boxH = constraints.maxHeight.toFloat()
                                    effectiveSlots.forEach { slot ->
                                        val cx = ((slot.left + slot.right) / 2f * boxW).roundToInt()
                                        val cy = ((slot.top + slot.bottom) / 2f * boxH).roundToInt()
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = EditorialGold,
                                            modifier = Modifier.offset {
                                                IntOffset(
                                                    (cx - 26).coerceAtLeast(0),
                                                    (cy - 18).coerceAtLeast(0)
                                                )
                                            }
                                        ) {
                                            Text(
                                                text = "#${slot.poseIndex + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EditorialGoldDeep,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = StudioTeal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    val summary = if (effectiveSlots.isNotEmpty()) {
                                        "${effectiveSlots.size} kotak foto • $effectiveUniquePoses pose kamera"
                                    } else {
                                        "Area transparan tidak terdeteksi — pilih preset grid di bawah"
                                    }
                                    Text(
                                        text = summary,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = StudioTeal
                                    )
                                }
                            }
                        }
                    }

                    // Dual-strip mirror vs All-Unique toggle (when symmetric dual strip detected in AUTO mode)
                    if (manualPreset == ManualSlotGridPreset.AUTO && detectionResult?.supportsDualStripMirror == true) {
                        Text("Mode Pengisian Kotak Strip", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = dualStripMirror,
                                onClick = { dualStripMirror = true },
                                label = { Text("Strip Kembar (Kiri = Kanan)") },
                                modifier = Modifier.testTag("custom_theme_dual_mirror_chip")
                            )
                            FilterChip(
                                selected = !dualStripMirror,
                                onClick = { dualStripMirror = false },
                                label = { Text("Semua Kotak Beda") },
                                modifier = Modifier.testTag("custom_theme_all_unique_chip")
                            )
                        }
                    }

                    // Manual fallback grid presets
                    Text("Susunan Kotak Foto", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ManualSlotGridPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = manualPreset == preset,
                                onClick = { manualPreset = preset },
                                label = { Text(preset.label) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Tema") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = titleText,
                    onValueChange = { titleText = it },
                    label = { Text("Judul Tambahan (Kosongkan jika sudah ada di PNG)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subtitleText,
                    onValueChange = { subtitleText = it },
                    label = { Text("Subjudul / Tanggal (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = watermarkText,
                    onValueChange = { watermarkText = it },
                    label = { Text("Watermark Opsional (contoh: @fotografisekolah)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Rasio & Orientasi Output Foto", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AspectRatioPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = aspectRatio == preset,
                            onClick = { aspectRatio = preset },
                            label = { Text("${preset.label.substringBefore(" ")} (${preset.orientationLabel})") }
                        )
                    }
                }

                Text("Posisi Logo Sekolah", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LogoPosition.entries.forEach { pos ->
                        FilterChip(
                            selected = logoPosition == pos,
                            onClick = { logoPosition = pos },
                            label = { Text(pos.label) }
                        )
                    }
                }

                Text("Filter Default", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PhotoFilter.entries.forEach { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(f.label) }
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        logoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (logoUri != null) "Logo Khusus Terpilih ✓" else "Pilih Logo Khusus Tema (Opsional)")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val isMirror = when (manualPreset) {
                        ManualSlotGridPreset.AUTO -> dualStripMirror && (detectionResult?.supportsDualStripMirror == true)
                        ManualSlotGridPreset.STRIP_2X3_MIRROR, ManualSlotGridPreset.STRIP_2X4_MIRROR -> true
                        else -> false
                    }
                    onSave(
                        name,
                        titleText,
                        subtitleText,
                        watermarkText,
                        aspectRatio,
                        logoPosition,
                        filter,
                        frameUri,
                        logoUri,
                        effectiveSlots,
                        isMirror
                    )
                },
                modifier = Modifier.testTag("custom_theme_save_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EditorialGold,
                    contentColor = EditorialGoldDeep
                )
            ) {
                Text("Simpan Tema")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
