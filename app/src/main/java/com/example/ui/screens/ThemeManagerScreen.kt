package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AspectRatioPreset
import com.example.data.model.LogoPosition
import com.example.data.model.PhotoFilter
import com.example.ui.BoothUiState
import com.example.ui.components.ThemePreviewMiniCard
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.EditorialGoldDeep
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StudioTeal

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
        logoUri: Uri?
    ) -> Unit,
    onDeleteCustomTheme: (String) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    val schoolLogoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onImportSchoolLogo(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pengelola Tema & Bingkai",
                    style = MaterialTheme.typography.headlineLarge
                )
                Text(
                    text = "${uiState.themes.size} tema siap pakai • Impor frame PNG transparan & logo sekolah",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        schoolLogoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("themes_import_school_logo_button")
                ) {
                    Icon(Icons.Default.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (uiState.settings.schoolLogoPath.isNotBlank()) "Ganti Logo" else "Logo Sekolah")
                }
                Button(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("themes_add_custom_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EditorialGold,
                        contentColor = EditorialGoldDeep
                    )
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Impor Frame PNG")
                }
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

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 175.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(uiState.themes, key = { it.id }) { theme ->
                Column(horizontalAlignment = Alignment.End) {
                    ThemePreviewMiniCard(
                        theme = theme,
                        isSelected = theme.id == uiState.activeTheme?.id,
                        onClick = { onSelectTheme(theme.id) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (theme.isCustom) {
                        IconButton(
                            onClick = { onDeleteCustomTheme(theme.id) },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Hapus tema kustom",
                                tint = StatusCrimson,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateCustomThemeDialog(
            defaultTitle = uiState.activeSession?.eventName ?: "Pameran Fotografi Sekolah 2026",
            onDismiss = { showCreateDialog = false },
            onSave = { name, title, sub, wm, ratio, logoPos, filter, frameUri, logoUri ->
                showCreateDialog = false
                onCreateCustomTheme(name, title, sub, wm, ratio, logoPos, filter, frameUri, logoUri)
            }
        )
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
        logoUri: Uri?
    ) -> Unit
) {
    var name by remember { mutableStateOf("Frame Pameran Kustom") }
    var titleText by remember { mutableStateOf(defaultTitle) }
    var subtitleText by remember { mutableStateOf("Ekstrakurikuler Fotografi • 2026") }
    var watermarkText by remember { mutableStateOf("") }
    var aspectRatio by remember { mutableStateOf(AspectRatioPreset.RATIO_3_2) }
    var logoPosition by remember { mutableStateOf(LogoPosition.TOP_LEFT) }
    var filter by remember { mutableStateOf(PhotoFilter.NONE) }
    var frameUri by remember { mutableStateOf<Uri?>(null) }
    var logoUri by remember { mutableStateOf<Uri?>(null) }

    val framePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) frameUri = uri }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) logoUri = uri }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat / Impor Tema Frame PNG") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                    label = { Text("Judul Acara pada Foto") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subtitleText,
                    onValueChange = { subtitleText = it },
                    label = { Text("Subjudul / Tanggal") },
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

                Text("Rasio Output Foto", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AspectRatioPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = aspectRatio == preset,
                            onClick = { aspectRatio = preset },
                            label = { Text(preset.label.substringBefore(" ")) }
                        )
                    }
                }

                Text("Posisi Logo Sekolah", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LogoPosition.entries.take(2).forEach { pos ->
                        FilterChip(
                            selected = logoPosition == pos,
                            onClick = { logoPosition = pos },
                            label = { Text(pos.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LogoPosition.entries.drop(2).forEach { pos ->
                        FilterChip(
                            selected = logoPosition == pos,
                            onClick = { logoPosition = pos },
                            label = { Text(pos.label) }
                        )
                    }
                }

                Text("Filter Default", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        framePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (frameUri != null) "Frame PNG Terpilih ✓" else "Pilih File Overlay Frame PNG")
                }

                OutlinedButton(
                    onClick = {
                        logoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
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
                    onSave(name, titleText, subtitleText, watermarkText, aspectRatio, logoPosition, filter, frameUri, logoUri)
                },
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
