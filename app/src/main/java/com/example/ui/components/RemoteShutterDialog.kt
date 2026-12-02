package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.engine.QrCodeGenerator
import com.example.engine.RemoteShutterState
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.EditorialGoldDeep
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StudioTeal

@Composable
fun RemoteShutterDialog(
    remoteShutterEnabled: Boolean,
    bluetoothShutterEnabled: Boolean,
    remoteState: RemoteShutterState,
    onToggleRemoteShutter: (Boolean) -> Unit,
    onToggleBluetoothShutter: (Boolean) -> Unit,
    onRegenerateToken: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val qrBitmap = remember(remoteState.connectUrl) {
        if (remoteState.connectUrl.isNotBlank()) {
            QrCodeGenerator.generateQrBitmap(remoteState.connectUrl, sizePx = 520)
        } else {
            null
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SettingsRemote,
                        contentDescription = null,
                        tint = EditorialGold,
                        modifier = Modifier.size(26.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Rana Jarak Jauh",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Picu foto lewat HP lain (Wi-Fi) atau tombol Bluetooth",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Toggle 1: Wi-Fi Remote Shutter
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Wifi,
                            contentDescription = null,
                            tint = if (remoteState.isRunning) StatusEmerald else StudioTeal
                        )
                        Column {
                            Text("Remote Wi-Fi (HP Kedua)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Buka lewat browser HP lain di Wi-Fi / hotspot yang sama",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = remoteShutterEnabled,
                        onCheckedChange = onToggleRemoteShutter,
                        modifier = Modifier.testTag("remote_dialog_wifi_switch")
                    )
                }

                if (remoteShutterEnabled) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (qrBitmap != null) {
                                Box(
                                    modifier = Modifier
                                        .size(200.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White)
                                        .padding(10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        bitmap = qrBitmap.asImageBitmap(),
                                        contentDescription = "QR Code Remote Shutter Wi-Fi",
                                        modifier = Modifier.size(180.dp)
                                    )
                                }
                                Text(
                                    text = "Scan QR ini dari kamera HP lain untuk membuka tombol POTRET",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "http://${remoteState.hostIp}:${remoteState.port}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EditorialGold,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Kode Akses: ${remoteState.accessToken}  •  Dipicu: ${remoteState.triggerCount}x",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StudioTeal
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(
                                                ClipData.newPlainText("Remote Shutter URL", remoteState.connectUrl)
                                            )
                                            Toast.makeText(context, "Link remote disalin", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("remote_copy_url_button")
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Salin Link")
                                    }
                                    OutlinedButton(
                                        onClick = onRegenerateToken,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("remote_regen_token_button")
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Kode Baru")
                                    }
                                }
                            } else {
                                Text(
                                    text = remoteState.statusMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EditorialGold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Pastikan perangkat terhubung ke Wi-Fi atau mengaktifkan Hotspot agar IP lokal tersedia.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Toggle 2: Bluetooth / Volume Key Shutter
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bluetooth,
                            contentDescription = null,
                            tint = if (bluetoothShutterEnabled) EditorialGold else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column {
                            Text("Remote Bluetooth / Tombol Volume", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Tekan remote shutter Bluetooth AB Shutter 3 / tombol Volume saat di layar Booth",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = bluetoothShutterEnabled,
                        onCheckedChange = onToggleBluetoothShutter,
                        modifier = Modifier.testTag("remote_dialog_bt_switch")
                    )
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("remote_dialog_close_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EditorialGold,
                        contentColor = EditorialGoldDeep
                    )
                ) {
                    Text("Tutup")
                }
            }
        }
    }
}
