package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

data class DriveAccountInfo(
    val displayName: String,
    val emailAddress: String,
    val usageBytes: Long,
    val limitBytes: Long
) {
    val isQuotaNearlyFull: Boolean
        get() = limitBytes > 0L && usageBytes.toDouble() / limitBytes.toDouble() >= 0.92
}

data class DriveUploadResult(
    val fileId: String,
    val shareUrl: String
)

sealed class DriveApiException(message: String) : Exception(message) {
    class TokenExpired : DriveApiException("Token Google Drive kedaluwarsa. Silakan login ulang di Pengaturan.")
    class QuotaExceeded : DriveApiException("Kuota penyimpanan Google Drive penuh. Foto tetap aman tersimpan lokal.")
    class HttpError(code: Int, detail: String) : DriveApiException("Gagal Drive API ($code): $detail")
}

class GoogleDriveApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun fetchAccountInfo(accessToken: String): DriveAccountInfo = withContext(Dispatchers.IO) {
        val url = "$DRIVE_API_BASE/about?fields=user(displayName,emailAddress),storageQuota(limit,usage)"
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        client.newCall(req).execute().use { resp ->
            val bodyStr = resp.body?.string().orEmpty()
            checkResponseOrThrow(resp.code, bodyStr)
            val json = JSONObject(bodyStr)
            val user = json.optJSONObject("user")
            val quota = json.optJSONObject("storageQuota")
            DriveAccountInfo(
                displayName = user?.optString("displayName").orEmpty(),
                emailAddress = user?.optString("emailAddress").orEmpty(),
                usageBytes = quota?.optString("usage")?.toLongOrNull() ?: 0L,
                limitBytes = quota?.optString("limit")?.toLongOrNull() ?: 0L
            )
        }
    }

    suspend fun ensureSessionFolderHierarchy(
        accessToken: String,
        rootFolderName: String,
        eventName: String,
        dateLabel: String
    ): String {
        val rootId = findOrCreateFolder(accessToken, rootFolderName.ifBlank { "LensaBooth" }, null)
        val eventId = findOrCreateFolder(accessToken, eventName.ifBlank { "Pameran Fotografi" }, rootId)
        return findOrCreateFolder(accessToken, dateLabel.ifBlank { "Sesi" }, eventId)
    }

    suspend fun findOrCreateFolder(
        accessToken: String,
        folderName: String,
        parentId: String?
    ): String = withContext(Dispatchers.IO) {
        val sanitizedName = folderName.replace(CONTROL_CHARS_REGEX, " ").trim().ifBlank { "LensaBooth" }
        val escapedName = escapeDriveQueryLiteral(sanitizedName)
        val validParentId = parentId?.takeIf { it.isNotBlank() }?.also { validateDriveId(it) }
        val parentClause = if (validParentId != null) " and '$validParentId' in parents" else ""
        val q = "mimeType='application/vnd.google-apps.folder' and name='$escapedName' and trashed=false$parentClause"
        val encodedQ = URLEncoder.encode(q, "UTF-8")
        val searchUrl = "$DRIVE_API_BASE/files?q=$encodedQ&fields=files(id,name)&pageSize=1"

        val searchReq = Request.Builder()
            .url(searchUrl)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        client.newCall(searchReq).execute().use { resp ->
            val bodyStr = resp.body?.string().orEmpty()
            checkResponseOrThrow(resp.code, bodyStr)
            val files = JSONObject(bodyStr).optJSONArray("files")
            if (files != null && files.length() > 0) {
                return@withContext files.getJSONObject(0).getString("id")
            }
        }

        // Not found -> create folder
        val metadata = JSONObject().apply {
            put("name", sanitizedName)
            put("mimeType", "application/vnd.google-apps.folder")
            if (validParentId != null) {
                put("parents", JSONArray().put(validParentId))
            }
        }
        val createReq = Request.Builder()
            .url("$DRIVE_API_BASE/files?fields=id")
            .header("Authorization", "Bearer $accessToken")
            .post(metadata.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(createReq).execute().use { resp ->
            val bodyStr = resp.body?.string().orEmpty()
            checkResponseOrThrow(resp.code, bodyStr)
            JSONObject(bodyStr).getString("id")
        }
    }

    suspend fun uploadJpegPhoto(
        accessToken: String,
        file: File,
        remoteFileName: String,
        parentFolderId: String,
        makeSingleFilePublicReadable: Boolean
    ): DriveUploadResult = withContext(Dispatchers.IO) {
        val boundary = "lensabooth_${UUID.randomUUID().toString().replace("-", "")}"
        val metadataJson = JSONObject().apply {
            put("name", remoteFileName)
            put("parents", JSONArray().put(parentFolderId))
        }.toString()

        val imageBytes = file.readBytes()
        val payload = ByteArrayOutputStream().apply {
            write("--$boundary\r\n".toByteArray())
            write("Content-Type: application/json; charset=UTF-8\r\n\r\n".toByteArray())
            write(metadataJson.toByteArray(Charsets.UTF_8))
            write("\r\n--$boundary\r\n".toByteArray())
            write("Content-Type: image/jpeg\r\n\r\n".toByteArray())
            write(imageBytes)
            write("\r\n--$boundary--\r\n".toByteArray())
        }.toByteArray()

        val uploadReq = Request.Builder()
            .url("$DRIVE_UPLOAD_BASE/files?uploadType=multipart&fields=id,webViewLink")
            .header("Authorization", "Bearer $accessToken")
            .post(payload.toRequestBody("multipart/related; boundary=$boundary".toMediaType()))
            .build()

        var fileId = ""
        var webViewLink = ""
        client.newCall(uploadReq).execute().use { resp ->
            val bodyStr = resp.body?.string().orEmpty()
            checkResponseOrThrow(resp.code, bodyStr)
            val json = JSONObject(bodyStr)
            fileId = json.getString("id")
            webViewLink = json.optString("webViewLink")
                .ifBlank { "https://drive.google.com/file/d/$fileId/view" }
        }

        if (makeSingleFilePublicReadable && fileId.isNotBlank()) {
            grantSingleFileAnyoneReader(accessToken, fileId)
        }

        DriveUploadResult(
            fileId = fileId,
            shareUrl = webViewLink
        )
    }

    private fun grantSingleFileAnyoneReader(accessToken: String, fileId: String) {
        val safeFileId = validateDriveId(fileId)
        val permJson = JSONObject().apply {
            put("role", "reader")
            put("type", "anyone")
        }
        val req = Request.Builder()
            .url("$DRIVE_API_BASE/files/$safeFileId/permissions")
            .header("Authorization", "Bearer $accessToken")
            .post(permJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        client.newCall(req).execute().use { resp ->
            val bodyStr = resp.body?.string().orEmpty()
            checkResponseOrThrow(resp.code, bodyStr)
        }
    }

    suspend fun deleteFile(accessToken: String, fileId: String) = withContext(Dispatchers.IO) {
        val safeFileId = validateDriveId(fileId)
        val req = Request.Builder()
            .url("$DRIVE_API_BASE/files/$safeFileId")
            .header("Authorization", "Bearer $accessToken")
            .delete()
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.code == 404) return@withContext // Already removed
            val bodyStr = resp.body?.string().orEmpty()
            checkResponseOrThrow(resp.code, bodyStr)
        }
    }

    private fun escapeDriveQueryLiteral(value: String): String =
        value.replace("\\", "\\\\").replace("'", "\\'")

    private fun validateDriveId(id: String): String {
        require(DRIVE_ID_REGEX.matches(id)) { "ID berkas Google Drive tidak valid." }
        return id
    }

    private fun checkResponseOrThrow(code: Int, bodyStr: String) {
        if (code in 200..299) return
        when (code) {
            401 -> throw DriveApiException.TokenExpired()
            403 -> {
                if (bodyStr.contains("storageQuotaExceeded", ignoreCase = true) ||
                    bodyStr.contains("quota", ignoreCase = true)
                ) {
                    throw DriveApiException.QuotaExceeded()
                }
                throw DriveApiException.HttpError(code, bodyStr.take(180))
            }
            else -> throw DriveApiException.HttpError(code, bodyStr.take(180))
        }
    }

    companion object {
        private const val DRIVE_API_BASE = "https://www.googleapis.com/drive/v3"
        private const val DRIVE_UPLOAD_BASE = "https://www.googleapis.com/upload/drive/v3"
        private val DRIVE_ID_REGEX = Regex("^[A-Za-z0-9_-]{4,128}$")
        private val CONTROL_CHARS_REGEX = Regex("[\\p{Cntrl}]")
    }
}
