package com.example.engine

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

data class FolderWatcherState(
    val isWatching: Boolean = false,
    val watchedPathLabel: String = "Folder Internal LensaBooth/Incoming",
    val detectedCount: Int = 0,
    val lastError: String? = null
)

/**
 * Monitors either a user-selected Storage Access Framework (SAF) directory
 * or the app's internal incoming folder for newly added JPEG/PNG photos.
 */
class FolderWatcherEngine(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(FolderWatcherState())
    val state: StateFlow<FolderWatcherState> = _state.asStateFlow()

    private var watchJob: Job? = null
    private val seenKeys = LinkedHashSet<String>()

    val internalIncomingDir: File
        get() = File(context.filesDir, "incoming").apply { mkdirs() }

    fun startWatching(
        treeUriString: String,
        label: String,
        onNewPhotoFile: suspend (File) -> Unit
    ) {
        stopWatching()
        seenKeys.clear()
        val treeUri = treeUriString.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }

        watchJob = scope.launch(Dispatchers.IO) {
            _state.value = FolderWatcherState(
                isWatching = true,
                watchedPathLabel = label,
                detectedCount = 0,
                lastError = null
            )

            // Snapshot existing files first so old images aren't reprocessed automatically
            snapshotExisting(treeUri)

            while (isActive) {
                try {
                    if (treeUri != null) {
                        pollSafTree(treeUri, onNewPhotoFile)
                    } else {
                        pollInternalDir(onNewPhotoFile)
                    }
                } catch (e: Exception) {
                    _state.value = _state.value.copy(lastError = e.message)
                }
                delay(1200L)
            }
        }
    }

    fun stopWatching() {
        watchJob?.cancel()
        watchJob = null
        _state.value = _state.value.copy(isWatching = false)
    }

    private fun snapshotExisting(treeUri: Uri?) {
        if (treeUri != null) {
            val docDir = DocumentFile.fromTreeUri(context, treeUri) ?: return
            docDir.listFiles().forEach { doc ->
                if (doc.isFile && isSupportedImage(doc.name)) {
                    seenKeys.add("${doc.uri}_${doc.lastModified()}_${doc.length()}")
                }
            }
        } else {
            internalIncomingDir.listFiles()?.forEach { file ->
                if (file.isFile && isSupportedImage(file.name)) {
                    seenKeys.add("${file.absolutePath}_${file.lastModified()}_${file.length()}")
                }
            }
        }
    }

    private suspend fun pollSafTree(treeUri: Uri, onNewPhotoFile: suspend (File) -> Unit) {
        val docDir = DocumentFile.fromTreeUri(context, treeUri) ?: run {
            _state.value = _state.value.copy(lastError = "Folder SAF tidak dapat diakses. Pilih ulang folder di Pengaturan.")
            return
        }
        val candidates = docDir.listFiles()
            .filter { it.isFile && isSupportedImage(it.name) && it.length() > 1024L }
            .sortedBy { it.lastModified() }

        for (doc in candidates) {
            val key = "${doc.uri}_${doc.lastModified()}_${doc.length()}"
            if (seenKeys.contains(key)) continue

            // Brief stability check to avoid reading half-written camera files
            val firstLen = doc.length()
            delay(350L)
            if (doc.length() != firstLen) continue

            seenKeys.add(key)
            val destFile = File(internalIncomingDir, "SAF_${System.currentTimeMillis()}_${doc.name ?: "photo.jpg"}")
            context.contentResolver.openInputStream(doc.uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }
            if (destFile.exists() && destFile.length() > 1024L) {
                _state.value = _state.value.copy(
                    detectedCount = _state.value.detectedCount + 1,
                    lastError = null
                )
                onNewPhotoFile(destFile)
            }
        }
    }

    private suspend fun pollInternalDir(onNewPhotoFile: suspend (File) -> Unit) {
        val files = internalIncomingDir.listFiles()
            ?.filter { it.isFile && isSupportedImage(it.name) && it.length() > 1024L }
            ?.sortedBy { it.lastModified() }
            ?: return

        for (file in files) {
            val key = "${file.absolutePath}_${file.lastModified()}_${file.length()}"
            if (seenKeys.contains(key)) continue

            val firstLen = file.length()
            delay(300L)
            if (!file.exists() || file.length() != firstLen) continue

            seenKeys.add(key)
            _state.value = _state.value.copy(
                detectedCount = _state.value.detectedCount + 1,
                lastError = null
            )
            onNewPhotoFile(file)
        }
    }

    private fun isSupportedImage(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        val lower = name.lowercase()
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png")
    }
}
