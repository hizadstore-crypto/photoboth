package com.example.engine

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket

data class FtpServerState(
    val isRunning: Boolean = false,
    val hostIp: String = "0.0.0.0",
    val port: Int = 2121,
    val activeConnections: Int = 0,
    val receivedFilesCount: Int = 0,
    val lastFileName: String? = null,
    val statusMessage: String = "Server FTP belum aktif"
)

/**
 * Lightweight embedded RFC 959 FTP server designed for Sony A6400 / mirrorless
 * Wi-Fi FTP push directly to the Android booth device without external servers.
 */
class EmbeddedFtpServer(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(FtpServerState())
    val state: StateFlow<FtpServerState> = _state.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    private val incomingDir: File
        get() = File(context.filesDir, "incoming").apply { mkdirs() }

    fun start(
        port: Int,
        username: String,
        password: String,
        onPhotoReceived: suspend (File) -> Unit
    ) {
        stop()
        acceptJob = scope.launch(Dispatchers.IO) {
            try {
                val ip = resolveLocalIpv4Address()
                val socket = ServerSocket(port)
                serverSocket = socket
                _state.value = FtpServerState(
                    isRunning = true,
                    hostIp = ip,
                    port = port,
                    activeConnections = 0,
                    receivedFilesCount = 0,
                    statusMessage = "Siap menerima foto dari Sony A6400 di ftp://$ip:$port"
                )

                while (isActive && !socket.isClosed) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    launch(Dispatchers.IO) {
                        handleClient(client, ip, username, password, onPhotoReceived)
                    }
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isRunning = false,
                    statusMessage = "Gagal membuka server FTP: ${e.message}"
                )
            }
        }
    }

    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptJob?.cancel()
        acceptJob = null
        _state.value = _state.value.copy(
            isRunning = false,
            activeConnections = 0,
            statusMessage = "Server FTP dihentikan"
        )
    }

    private suspend fun handleClient(
        client: Socket,
        serverIp: String,
        expectedUser: String,
        expectedPass: String,
        onPhotoReceived: suspend (File) -> Unit
    ) {
        _state.value = _state.value.copy(activeConnections = _state.value.activeConnections + 1)
        var passiveServer: ServerSocket? = null
        var activePortHost: String? = null
        var activePortNum: Int = -1
        var providedUser: String? = null
        var authenticated = expectedUser.isBlank()

        try {
            client.soTimeout = 120_000
            val reader = BufferedReader(InputStreamReader(client.getInputStream()))
            val writer = BufferedWriter(OutputStreamWriter(client.getOutputStream()))

            fun send(line: String) {
                writer.write("$line\r\n")
                writer.flush()
            }

            send("220 LensaBooth FTP Server Ready")

            while (!client.isClosed) {
                val line = reader.readLine() ?: break
                val parts = line.trim().split(" ", limit = 2)
                val cmd = parts[0].uppercase()
                val arg = parts.getOrNull(1)?.trim().orEmpty()

                when (cmd) {
                    "USER" -> {
                        providedUser = arg
                        send("331 User name okay, need password")
                    }
                    "PASS" -> {
                        if (expectedUser.isBlank() || (providedUser == expectedUser && arg == expectedPass)) {
                            authenticated = true
                            send("230 User logged in")
                        } else {
                            send("530 Login incorrect")
                        }
                    }
                    "SYST" -> send("215 UNIX Type: L8")
                    "FEAT" -> {
                        send("211-Features:")
                        send(" PASV")
                        send(" EPSV")
                        send(" UTF8")
                        send("211 End")
                    }
                    "OPTS" -> send("200 OK")
                    "TYPE" -> send("200 Type set to $arg")
                    "PWD", "XPWD" -> send("257 \"/\" is current directory")
                    "CWD", "XCWD" -> send("250 Directory changed")
                    "MKD", "XMKD" -> send("257 Directory created")
                    "NOOP" -> send("200 NOOP ok")
                    "PASV" -> {
                        runCatching { passiveServer?.close() }
                        val dataSrv = ServerSocket(0)
                        passiveServer = dataSrv
                        val p = dataSrv.localPort
                        val p1 = p / 256
                        val p2 = p % 256
                        val ipParts = serverIp.split(".")
                        if (ipParts.size == 4) {
                            send("227 Entering Passive Mode (${ipParts[0]},${ipParts[1]},${ipParts[2]},${ipParts[3]},$p1,$p2)")
                        } else {
                            send("227 Entering Passive Mode (127,0,0,1,$p1,$p2)")
                        }
                    }
                    "EPSV" -> {
                        runCatching { passiveServer?.close() }
                        val dataSrv = ServerSocket(0)
                        passiveServer = dataSrv
                        send("229 Entering Extended Passive Mode (|||${dataSrv.localPort}|)")
                    }
                    "PORT" -> {
                        val nums = arg.split(",").mapNotNull { it.toIntOrNull() }
                        if (nums.size == 6) {
                            activePortHost = "${nums[0]}.${nums[1]}.${nums[2]}.${nums[3]}"
                            activePortNum = nums[4] * 256 + nums[5]
                            send("200 PORT command successful")
                        } else {
                            send("501 Syntax error in PORT")
                        }
                    }
                    "STOR" -> {
                        if (!authenticated) {
                            send("530 Please login first")
                            continue
                        }
                        val safeName = File(arg).name.ifBlank { "FTP_${System.currentTimeMillis()}.jpg" }
                        val tempFile = File(incomingDir, "tmp_${System.currentTimeMillis()}_$safeName")
                        val finalFile = File(incomingDir, "FTP_${System.currentTimeMillis()}_$safeName")

                        send("150 Opening binary mode data connection for $safeName")
                        val dataSocket: Socket? = when {
                            passiveServer != null -> runCatching {
                                passiveServer.soTimeout = 30_000
                                passiveServer.accept()
                            }.getOrNull()
                            activePortHost != null && activePortNum > 0 -> runCatching {
                                Socket(InetAddress.getByName(activePortHost), activePortNum)
                            }.getOrNull()
                            else -> null
                        }

                        if (dataSocket == null) {
                            send("425 Can't open data connection")
                        } else {
                            dataSocket.use { ds ->
                                ds.getInputStream().use { input ->
                                    FileOutputStream(tempFile).use { output ->
                                        input.copyTo(output)
                                    }
                                }
                            }
                            runCatching { passiveServer?.close() }
                            passiveServer = null

                            if (tempFile.exists() && tempFile.length() > 512L) {
                                tempFile.renameTo(finalFile)
                                send("226 Transfer complete")
                                _state.value = _state.value.copy(
                                    receivedFilesCount = _state.value.receivedFilesCount + 1,
                                    lastFileName = safeName,
                                    statusMessage = "Foto diterima via FTP: $safeName"
                                )
                                val lower = safeName.lowercase()
                                if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png")) {
                                    onPhotoReceived(finalFile)
                                }
                            } else {
                                tempFile.delete()
                                send("451 Local error in processing")
                            }
                        }
                    }
                    "QUIT" -> {
                        send("221 Goodbye")
                        break
                    }
                    else -> send("502 Command not implemented")
                }
            }
        } catch (_: Exception) {
            // Client disconnected
        } finally {
            runCatching { passiveServer?.close() }
            runCatching { client.close() }
            _state.value = _state.value.copy(
                activeConnections = (_state.value.activeConnections - 1).coerceAtLeast(0)
            )
        }
    }

    companion object {
        fun resolveLocalIpv4Address(): String {
            return runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces()
                while (interfaces != null && interfaces.hasMoreElements()) {
                    val nif = interfaces.nextElement()
                    if (!nif.isUp || nif.isLoopback) continue
                    val addrs = nif.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            val host = addr.hostAddress
                            if (!host.isNullOrBlank()) return@runCatching host
                        }
                    }
                }
                "127.0.0.1"
            }.getOrDefault("127.0.0.1")
        }
    }
}
