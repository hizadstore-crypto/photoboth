package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.graphics.toColorInt
import com.example.data.local.BoothThemeEntity
import com.example.data.model.FrameStylePreset
import com.example.data.model.PhotoStatus
import com.example.data.model.PrintLayout
import com.example.data.model.PrintOrientation
import com.example.data.model.PrintPaperSize
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.EditorialGoldDeep
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StudioTeal

@Composable
fun StatusPill(
    label: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val baseModifier = modifier
        .clip(RoundedCornerShape(999.dp))
        .background(tint.copy(alpha = 0.14f))
        .border(1.dp, tint.copy(alpha = 0.42f), RoundedCornerShape(999.dp))
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }
        .padding(horizontal = 12.dp, vertical = 7.dp)

    Row(
        modifier = baseModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun UploadStatusBadge(
    status: PhotoStatus,
    modifier: Modifier = Modifier
) {
    val (color, icon) = when (status) {
        PhotoStatus.UPLOADED -> StatusEmerald to Icons.Default.CloudDone
        PhotoStatus.UPLOADING -> StudioTeal to Icons.Default.CloudUpload
        PhotoStatus.WAITING_UPLOAD -> StatusAmber to Icons.Default.CloudQueue
        PhotoStatus.FAILED -> StatusCrimson to Icons.Default.ErrorOutline
        else -> EditorialGold to Icons.Default.CheckCircle
    }
    StatusPill(
        label = status.label,
        icon = icon,
        tint = color,
        modifier = modifier
    )
}

@Composable
fun ThemePreviewMiniCard(
    theme: BoothThemeEntity,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = remember(theme.primaryColorHex) {
        runCatching { Color(theme.primaryColorHex.toColorInt()) }.getOrDefault(Color(0xFF141821))
    }
    val accentColor = remember(theme.accentColorHex) {
        runCatching { Color(theme.accentColorHex.toColorInt()) }.getOrDefault(EditorialGold)
    }
    val textColor = remember(theme.textColorHex) {
        runCatching { Color(theme.textColorHex.toColorInt()) }.getOrDefault(Color.White)
    }
    val parsedSlots = remember(theme.slotsJson) { theme.parsedSlots }
    val poseCount = theme.requiredPoseCount

    Card(
        modifier = modifier
            .width(156.dp)
            .clickable(onClick = onClick)
            .testTag("theme_card_${theme.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            }
        ),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) EditorialGold else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bgColor)
            ) {
                val pngFile = remember(theme.framePngPath) {
                    theme.framePngPath?.takeIf { it.isNotBlank() }?.let { java.io.File(it) }?.takeIf { it.exists() }
                }
                if (pngFile != null) {
                    coil.compose.AsyncImage(
                        model = pngFile,
                        contentDescription = "Preview frame ${theme.name}",
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF1A202C))
                    )
                } else {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        when {
                            parsedSlots.size > 1 -> {
                                parsedSlots.forEach { s ->
                                    val l = s.left * w
                                    val t = s.top * h
                                    val rw = (s.right - s.left) * w
                                    val rh = (s.bottom - s.top) * h
                                    drawRect(
                                        brush = Brush.linearGradient(
                                            colors = listOf(
                                                accentColor.copy(alpha = 0.42f),
                                                Color(0xFF2B3548)
                                            )
                                        ),
                                        topLeft = Offset(l, t),
                                        size = Size(rw, rh)
                                    )
                                    drawRect(
                                        color = accentColor,
                                        topLeft = Offset(l, t),
                                        size = Size(rw, rh),
                                        style = Stroke(width = 1.8f)
                                    )
                                }
                            }
                            theme.presetEnum == FrameStylePreset.STRIP_DUAL_3 -> {
                                val cols = listOf(0.08f to 0.46f, 0.54f to 0.92f)
                                for (r in 0 until 3) {
                                    val top = 0.08f + r * 0.25f
                                    for ((cl, cr) in cols) {
                                        drawRect(
                                            color = accentColor.copy(alpha = 0.35f),
                                            topLeft = Offset(w * cl, h * top),
                                            size = Size(w * (cr - cl), h * 0.21f)
                                        )
                                        drawRect(
                                            color = accentColor,
                                            topLeft = Offset(w * cl, h * top),
                                            size = Size(w * (cr - cl), h * 0.21f),
                                            style = Stroke(width = 1.6f)
                                        )
                                    }
                                }
                            }
                            theme.presetEnum == FrameStylePreset.COLLAGE_2X2 -> {
                                val coords = listOf(
                                    listOf(0.08f, 0.08f, 0.47f, 0.41f),
                                    listOf(0.53f, 0.08f, 0.92f, 0.41f),
                                    listOf(0.08f, 0.46f, 0.47f, 0.79f),
                                    listOf(0.53f, 0.46f, 0.92f, 0.79f)
                                )
                                coords.forEach { (l, t, r, b) ->
                                    drawRect(
                                        color = accentColor.copy(alpha = 0.35f),
                                        topLeft = Offset(w * l, h * t),
                                        size = Size(w * (r - l), h * (b - t))
                                    )
                                    drawRect(
                                        color = accentColor,
                                        topLeft = Offset(w * l, h * t),
                                        size = Size(w * (r - l), h * (b - t)),
                                        style = Stroke(width = 1.8f)
                                    )
                                }
                            }
                            else -> {
                                val padX = w * 0.08f
                                val padTop = h * 0.09f
                                val padBottom = h * 0.22f
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            accentColor.copy(alpha = 0.35f),
                                            Color(0xFF2B3548),
                                            bgColor.copy(alpha = 0.8f)
                                        )
                                    ),
                                    topLeft = Offset(padX, padTop),
                                    size = Size(w - padX * 2f, h - padTop - padBottom)
                                )
                                drawRect(
                                    color = accentColor,
                                    topLeft = Offset(padX, padTop),
                                    size = Size(w - padX * 2f, h - padTop - padBottom),
                                    style = Stroke(width = 2.5f)
                                )
                                if (theme.presetEnum == FrameStylePreset.FILM_35MM) {
                                    for (i in 0 until 7) {
                                        val sx = w * 0.06f + i * (w * 0.13f)
                                        drawRect(Color(0xFF3A3F4B), Offset(sx, 4f), Size(w * 0.07f, 5f))
                                        drawRect(Color(0xFF3A3F4B), Offset(sx, h - 9f), Size(w * 0.07f, 5f))
                                    }
                                }
                                drawLine(
                                    color = textColor.copy(alpha = 0.8f),
                                    start = Offset(padX, h - padBottom * 0.45f),
                                    end = Offset(w * 0.62f, h - padBottom * 0.45f),
                                    strokeWidth = 3f
                                )
                            }
                        }
                    }
                }

                if (poseCount > 1) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp),
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, EditorialGold.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = "$poseCount Pose",
                            style = MaterialTheme.typography.labelSmall,
                            color = EditorialGold,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(EditorialGold),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Tema aktif",
                            tint = Color(0xFF1A1204),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = theme.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subInfo = if (poseCount > 1) {
                "${theme.orientationLabel} • $poseCount Pose"
            } else {
                "${theme.orientationLabel} • ${theme.aspectRatioEnum.label.substringBefore(" ")}"
            }
            Text(
                text = subInfo,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
fun PinPadDialog(
    title: String,
    expectedPin: String,
    hint: String = "PIN standar admin: 1234",
    onDismiss: () -> Unit,
    onUnlocked: () -> Unit
) {
    var entered by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isError) "PIN salah. Coba lagi." else hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isError) StatusCrimson else MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(4) { idx ->
                        val filled = idx < entered.length
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) EditorialGold else MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                                .border(
                                    1.5.dp,
                                    if (isError) StatusCrimson else MaterialTheme.colorScheme.outline,
                                    CircleShape
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("C", "0", "DEL")
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            row.forEach { key ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            isError = false
                                            when (key) {
                                                "C" -> entered = ""
                                                "DEL" -> if (entered.isNotEmpty()) entered = entered.dropLast(1)
                                                else -> if (entered.length < 4) {
                                                    val next = entered + key
                                                    entered = next
                                                    if (next.length == 4) {
                                                        if (next == expectedPin) {
                                                            onUnlocked()
                                                        } else {
                                                            isError = true
                                                            entered = ""
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        .testTag("pin_key_$key"),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (key == "DEL") {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                contentDescription = "Hapus digit",
                                                tint = MaterialTheme.colorScheme.onSurface
                                            )
                                        } else {
                                            Text(
                                                text = key,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pin_cancel_button")
                    ) {
                        Text("Batal")
                    }
                    Button(
                        onClick = {
                            if (entered == expectedPin) {
                                onUnlocked()
                            } else {
                                isError = true
                                entered = ""
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pin_confirm_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EditorialGold,
                            contentColor = Color(0xFF1A1204)
                        )
                    ) {
                        Text("Buka")
                    }
                }
            }
        }
    }
}

@Composable
fun PrintOptionsDialog(
    initialPaperSize: PrintPaperSize,
    initialOrientation: PrintOrientation,
    initialLayout: PrintLayout,
    onDismiss: () -> Unit,
    onSave: (PrintPaperSize, PrintOrientation, PrintLayout) -> Unit,
    onSaveAndPrint: (PrintPaperSize, PrintOrientation, PrintLayout) -> Unit
) {
    var paperSize by remember(initialPaperSize) { mutableStateOf(initialPaperSize) }
    var orientation by remember(initialOrientation) { mutableStateOf(initialOrientation) }
    var layout by remember(initialLayout) { mutableStateOf(initialLayout) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Format Kertas Cetak",
                    style = MaterialTheme.typography.headlineSmall
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Ukuran Kertas",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PrintPaperSize.entries.forEach { size ->
                            val selected = paperSize == size
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { paperSize = size }
                                    .testTag("print_size_${size.name}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) EditorialGold.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) EditorialGold else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = size.shortLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) EditorialGold else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Orientasi Kertas",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PrintOrientation.entries.forEach { dir ->
                            val selected = orientation == dir
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { orientation = dir }
                                    .testTag("print_orient_${dir.name}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) EditorialGold.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) EditorialGold else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = dir.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selected) EditorialGold else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Foto Per Lembar",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PrintLayout.entries.forEach { l ->
                            val selected = layout == l
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { layout = l }
                                    .testTag("print_layout_${l.name}"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) EditorialGold.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) EditorialGold else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${l.photosPerSheet} Foto",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selected) EditorialGold else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onSave(paperSize, orientation, layout) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("print_dialog_save_button")
                    ) {
                        Text("Simpan")
                    }
                    Button(
                        onClick = { onSaveAndPrint(paperSize, orientation, layout) },
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("print_dialog_print_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EditorialGold,
                            contentColor = EditorialGoldDeep
                        )
                    ) {
                        Text("Cetak ${paperSize.shortLabel}")
                    }
                }
            }
        }
    }
}
