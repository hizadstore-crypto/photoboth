package com.example.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom

data class RemoteShutterState(
    val isRunning: Boolean = false,
    val hostIp: String = "0.0.0.0",
    val port: Int = 8088,
    val accessToken: String = "",
    val triggerCount: Int = 0,
    val statusMessage: String = "Remote Shutter nonaktif"
) {
    val connectUrl: String
        get() = if (isRunning && hostIp != "0.0.0.0") {
            "http://$hostIp:$port/?token=$accessToken"
        } else {
            ""
        }
}

data class RemoteStatusSnapshot(
    val ready: Boolean = true,
    val eventName: String = "LensaBooth",
    val themeName: String = "",
    val poseCount: Int = 1,
    val totalPhotos: Int = 0,
    val isProcessing: Boolean = false
)

/**
 * Lightweight local Wi-Fi HTTP Remote Shutter server.
 * Allows committee members or guests on the same Wi-Fi/hotspot to scan a QR code
 * and trigger the booth shutter from any smartphone browser with no extra app required.
 *
 * Security: Protected by a per-session random access token verified in constant time,
 * strict request size/header caps, socket timeouts, trigger rate limiting, and no wildcard CORS.
 */
class RemoteShutterServer(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(RemoteShutterState())
    val state: StateFlow<RemoteShutterState> = _state.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var currentToken: String = generateToken()
    @Volatile
    private var lastTriggerMillis: Long = 0L

    fun regenerateToken() {
        currentToken = generateToken()
        val prev = _state.value
        if (prev.isRunning) {
            _state.value = prev.copy(
                accessToken = currentToken,
                statusMessage = "Kode akses diperbarui. Pindai ulang QR dari HP remote."
            )
        }
    }

    fun start(
        port: Int,
        statusProvider: () -> RemoteStatusSnapshot,
        onRemoteTrigger: suspend () -> Unit
    ) {
        stop()
        val safePort = port.coerceIn(1024, 65535)
        if (currentToken.isBlank()) currentToken = generateToken()
        val ip = resolveLocalIpv4Address()

        acceptJob = scope.launch(Dispatchers.IO) {
            try {
                val ss = ServerSocket()
                ss.reuseAddress = true
                ss.bind(InetSocketAddress(safePort))
                serverSocket = ss
                _state.value = RemoteShutterState(
                    isRunning = true,
                    hostIp = ip,
                    port = safePort,
                    accessToken = currentToken,
                    triggerCount = 0,
                    statusMessage = "Aktif di http://$ip:$safePort"
                )

                while (isActive && !ss.isClosed) {
                    val client = runCatching { ss.accept() }.getOrNull() ?: break
                    launch(Dispatchers.IO) {
                        handleClient(client, statusProvider, onRemoteTrigger)
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    _state.value = RemoteShutterState(
                        isRunning = false,
                        hostIp = ip,
                        port = safePort,
                        accessToken = currentToken,
                        statusMessage = "Gagal membuka server remote: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        _state.value = RemoteShutterState(
            isRunning = false,
            hostIp = resolveLocalIpv4Address(),
            port = _state.value.port,
            accessToken = currentToken,
            triggerCount = _state.value.triggerCount,
            statusMessage = "Remote Shutter nonaktif"
        )
    }

    private suspend fun handleClient(
        socket: Socket,
        statusProvider: () -> RemoteStatusSnapshot,
        onRemoteTrigger: suspend () -> Unit
    ) {
        socket.use { s ->
            s.soTimeout = 5000
            val reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8))
            val requestLine = reader.readLine()?.take(1024) ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val rawTarget = parts[1]
            val path = rawTarget.substringBefore("?")

            val headers = mutableMapOf<String, String>()
            var headerCount = 0
            while (headerCount < 32) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0) {
                    val key = line.substring(0, colon).trim().lowercase()
                    val value = line.substring(colon + 1).trim().take(512)
                    headers[key] = value
                }
                headerCount++
            }

            when {
                method == "GET" && path == "/" -> {
                    val snap = statusProvider()
                    val html = buildRemoteHtmlPage(snap.eventName)
                    writeHttpResponse(s, 200, "OK", "text/html; charset=utf-8", html)
                }

                method == "GET" && path == "/api/status" -> {
                    val providedToken = headers["x-booth-token"].orEmpty()
                    if (!isTokenValid(providedToken)) {
                        writeHttpResponse(
                            s,
                            401,
                            "Unauthorized",
                            "application/json; charset=utf-8",
                            """{"ok":false,"error":"Token remote tidak valid"}"""
                        )
                        return
                    }
                    val snap = statusProvider()
                    val body = JSONObject().apply {
                        put("ok", true)
                        put("ready", snap.ready)
                        put("eventName", snap.eventName)
                        put("themeName", snap.themeName)
                        put("poseCount", snap.poseCount)
                        put("totalPhotos", snap.totalPhotos)
                        put("isProcessing", snap.isProcessing)
                    }.toString()
                    writeHttpResponse(s, 200, "OK", "application/json; charset=utf-8", body)
                }

                method == "POST" && path == "/api/trigger" -> {
                    val providedToken = headers["x-booth-token"].orEmpty()
                    if (!isTokenValid(providedToken)) {
                        writeHttpResponse(
                            s,
                            401,
                            "Unauthorized",
                            "application/json; charset=utf-8",
                            """{"ok":false,"error":"Token remote salah"}"""
                        )
                        return
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastTriggerMillis < TRIGGER_COOLDOWN_MS) {
                        writeHttpResponse(
                            s,
                            429,
                            "Too Many Requests",
                            "application/json; charset=utf-8",
                            """{"ok":false,"error":"Tunggu sebentar sebelum memotret lagi"}"""
                        )
                        return
                    }
                    lastTriggerMillis = now
                    _state.value = _state.value.copy(
                        triggerCount = _state.value.triggerCount + 1,
                        statusMessage = "Rana dipicu dari remote (#${_state.value.triggerCount + 1})"
                    )
                    onRemoteTrigger()
                    writeHttpResponse(
                        s,
                        200,
                        "OK",
                        "application/json; charset=utf-8",
                        """{"ok":true,"message":"Rana dipicu!"}"""
                    )
                }

                else -> {
                    writeHttpResponse(
                        s,
                        404,
                        "Not Found",
                        "text/plain; charset=utf-8",
                        "Not Found"
                    )
                }
            }
        }
    }

    private fun isTokenValid(provided: String): Boolean {
        if (provided.isBlank() || currentToken.isBlank()) return false
        return MessageDigest.isEqual(
            provided.trim().toByteArray(Charsets.UTF_8),
            currentToken.toByteArray(Charsets.UTF_8)
        )
    }

    private fun writeHttpResponse(
        socket: Socket,
        statusCode: Int,
        statusText: String,
        contentType: String,
        body: String
    ) {
        val bodyBytes = body.toByteArray(Charsets.UTF_8)
        val headers = buildString {
            append("HTTP/1.1 $statusCode $statusText\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${bodyBytes.size}\r\n")
            append("Cache-Control: no-store\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("Connection: close\r\n\r\n")
        }
        val out = socket.getOutputStream()
        out.write(headers.toByteArray(Charsets.US_ASCII))
        out.write(bodyBytes)
        out.flush()
    }

    private fun buildRemoteHtmlPage(eventName: String): String {
        val safeTitle = escapeHtml(eventName.ifBlank { "LensaBooth" })
        return """
<!DOCTYPE html>
<html lang="id">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no" />
  <title>Remote Shutter - $safeTitle</title>
  <style>
    * { box-sizing: border-box; }
    body {
      margin: 0;
      min-height: 100vh;
      background: linear-gradient(180deg, #0D1017 0%, #161C29 100%);
      color: #F7F5F0;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 20px;
    }
    .card {
      width: 100%;
      max-width: 420px;
      background: #171C26;
      border: 1px solid #2A3346;
      border-radius: 24px;
      padding: 24px;
      text-align: center;
      box-shadow: 0 20px 50px rgba(0,0,0,0.45);
    }
    .tag {
      color: #F2B84B;
      font-size: 12px;
      font-weight: 700;
      letter-spacing: 0.14em;
      text-transform: uppercase;
    }
    h1 {
      margin: 8px 0 4px;
      font-size: 22px;
    }
    .meta {
      color: #9CA8BC;
      font-size: 14px;
      margin-bottom: 18px;
    }
    .pill {
      display: inline-block;
      padding: 6px 14px;
      border-radius: 999px;
      font-size: 13px;
      font-weight: 600;
      background: rgba(45, 212, 191, 0.14);
      color: #2DD4BF;
      margin-bottom: 20px;
    }
    .pill.busy {
      background: rgba(245, 158, 11, 0.18);
      color: #FBBF24;
    }
    .pill.err {
      background: rgba(244, 63, 94, 0.18);
      color: #FB7185;
    }
    #shutterBtn {
      width: 180px;
      height: 180px;
      border-radius: 999px;
      border: 6px solid #FFFFFF;
      background: #F2B84B;
      color: #1F1406;
      font-size: 20px;
      font-weight: 800;
      letter-spacing: 0.04em;
      cursor: pointer;
      box-shadow: 0 12px 30px rgba(242, 184, 75, 0.35);
      transition: transform 0.1s ease, opacity 0.2s ease;
    }
    #shutterBtn:active { transform: scale(0.94); }
    #shutterBtn:disabled { opacity: 0.45; cursor: not-allowed; }
    .tokenBox {
      margin-top: 20px;
      display: flex;
      gap: 8px;
    }
    input {
      flex: 1;
      padding: 12px 14px;
      border-radius: 12px;
      border: 1px solid #323D52;
      background: #0E121A;
      color: #F7F5F0;
      font-size: 14px;
    }
    .smallBtn {
      padding: 12px 14px;
      border-radius: 12px;
      border: 1px solid #F2B84B;
      background: transparent;
      color: #F2B84B;
      font-weight: 700;
      cursor: pointer;
    }
    #msg {
      margin-top: 14px;
      min-height: 20px;
      font-size: 14px;
      color: #F2B84B;
    }
  </style>
</head>
<body>
  <div class="card">
    <div class="tag">LENSABOOTH • REMOTE SHUTTER</div>
    <h1 id="eventName">$safeTitle</h1>
    <div class="meta" id="themeInfo">Menghubungkan ke booth...</div>
    <div class="pill" id="statusPill">Memeriksa status...</div>
    <div>
      <button id="shutterBtn" type="button">POTRET</button>
    </div>
    <div id="msg"></div>
    <div class="tokenBox">
      <input id="tokenInput" type="text" placeholder="Kode Akses Remote" autocomplete="off" />
      <button id="syncBtn" class="smallBtn" type="button">Hubungkan</button>
    </div>
  </div>
  <script>
    const params = new URLSearchParams(window.location.search);
    const tokenInput = document.getElementById('tokenInput');
    const statusPill = document.getElementById('statusPill');
    const themeInfo = document.getElementById('themeInfo');
    const eventNameEl = document.getElementById('eventName');
    const shutterBtn = document.getElementById('shutterBtn');
    const msgEl = document.getElementById('msg');
    let accessToken = params.get('token') || '';
    tokenInput.value = accessToken;

    async function refreshStatus() {
      if (!accessToken) {
        statusPill.textContent = 'Masukkan Kode Akses';
        statusPill.className = 'pill err';
        shutterBtn.disabled = true;
        return;
      }
      try {
        const res = await fetch('/api/status', {
          headers: { 'X-Booth-Token': accessToken }
        });
        const data = await res.json();
        if (!res.ok || !data.ok) {
          statusPill.textContent = data.error || 'Token tidak valid';
          statusPill.className = 'pill err';
          shutterBtn.disabled = true;
          return;
        }
        eventNameEl.textContent = data.eventName || 'LensaBooth';
        const poseLabel = data.poseCount > 1 ? (data.poseCount + ' Pose') : '1 Pose';
        themeInfo.textContent = (data.themeName || 'Tema Aktif') + ' • ' + poseLabel + ' • Total: ' + data.totalPhotos;
        if (data.isProcessing) {
          statusPill.textContent = 'Sedang Memproses Foto...';
          statusPill.className = 'pill busy';
          shutterBtn.disabled = true;
        } else if (!data.ready) {
          statusPill.textContent = 'Buka Layar Booth di HP Utama';
          statusPill.className = 'pill busy';
          shutterBtn.disabled = false;
        } else {
          statusPill.textContent = 'Booth Siap Memotret';
          statusPill.className = 'pill';
          shutterBtn.disabled = false;
        }
      } catch (e) {
        statusPill.textContent = 'Koneksi ke Booth Terputus';
        statusPill.className = 'pill err';
        shutterBtn.disabled = true;
      }
    }

    async function triggerShutter() {
      shutterBtn.disabled = true;
      msgEl.textContent = 'Mengirim perintah rana...';
      try {
        const res = await fetch('/api/trigger', {
          method: 'POST',
          headers: { 'X-Booth-Token': accessToken }
        });
        const data = await res.json();
        msgEl.textContent = data.ok ? 'Rana dipicu! Lihat kamera booth.' : (data.error || 'Gagal memicu rana');
      } catch (e) {
        msgEl.textContent = 'Gagal terhubung ke booth.';
      } finally {
        setTimeout(() => {
          refreshStatus();
        }, 1200);
      }
    }

    shutterBtn.addEventListener('click', triggerShutter);
    document.getElementById('syncBtn').addEventListener('click', () => {
      accessToken = tokenInput.value.trim();
      msgEl.textContent = '';
      refreshStatus();
    });

    refreshStatus();
    setInterval(refreshStatus, 2500);
  </script>
</body>
</html>
        """.trimIndent()
    }

    private fun escapeHtml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

    private fun generateToken(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rnd = SecureRandom()
        return buildString(8) {
            repeat(8) { append(chars[rnd.nextInt(chars.length)]) }
        }
    }

    private fun resolveLocalIpv4Address(): String {
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val props: LinkProperties? = cm?.getLinkProperties(cm.activeNetwork)
            props?.linkAddresses?.forEach { linkAddr ->
                val addr = linkAddr.address
                if (addr is Inet4Address && !addr.isLoopbackAddress) {
                    return addr.hostAddress ?: "0.0.0.0"
                }
            }
        }
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return addr.hostAddress ?: "0.0.0.0"
                    }
                }
            }
            "0.0.0.0"
        }.getOrDefault("0.0.0.0")
    }

    companion object {
        private const val TRIGGER_COOLDOWN_MS = 1500L
    }
}
