package com.example.data.remote

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.local.SecureTokenStorage
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

sealed class DriveAuthOutcome {
    data class Authorized(val accessToken: String) : DriveAuthOutcome()
    data class ResolutionRequired(val pendingIntent: PendingIntent) : DriveAuthOutcome()
    data class Error(val message: String) : DriveAuthOutcome()
}

class GoogleDriveAuthManager(
    private val context: Context,
    private val tokenStorage: SecureTokenStorage
) {
    private val authClient = Identity.getAuthorizationClient(context.applicationContext)

    fun hasValidStoredToken(): Boolean {
        val token = tokenStorage.getAccessToken()
        return !token.isNullOrBlank() && !tokenStorage.isTokenExpired()
    }

    fun getStoredTokenOrNull(): String? {
        val token = tokenStorage.getAccessToken()
        return if (!token.isNullOrBlank() && !tokenStorage.isTokenExpired()) token else null
    }

    fun clearAuthorization() {
        tokenStorage.clearToken()
    }

    suspend fun getOrRefreshAccessToken(): String? {
        getStoredTokenOrNull()?.let { return it }
        return when (val outcome = requestDriveAuthorization()) {
            is DriveAuthOutcome.Authorized -> outcome.accessToken
            else -> null
        }
    }

    suspend fun refreshTokenSilently(): String? {
        tokenStorage.clearToken()
        return when (val outcome = requestDriveAuthorization()) {
            is DriveAuthOutcome.Authorized -> outcome.accessToken
            else -> null
        }
    }

    suspend fun requestDriveAuthorization(): DriveAuthOutcome =
        suspendCancellableCoroutine { cont ->
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
                .build()

            authClient.authorize(request)
                .addOnSuccessListener { result ->
                    if (!cont.isActive) return@addOnSuccessListener
                    if (result.hasResolution()) {
                        val pi = result.pendingIntent
                        if (pi != null) {
                            cont.resume(DriveAuthOutcome.ResolutionRequired(pi))
                        } else {
                            cont.resume(DriveAuthOutcome.Error("Gagal membuka layar izin Google Drive."))
                        }
                    } else {
                        val token = result.accessToken
                        if (!token.isNullOrBlank()) {
                            tokenStorage.saveAccessToken(token, System.currentTimeMillis() + TOKEN_TTL_MS)
                            cont.resume(DriveAuthOutcome.Authorized(token))
                        } else {
                            cont.resume(DriveAuthOutcome.Error("Token akses Google Drive kosong."))
                        }
                    }
                }
                .addOnFailureListener { exc ->
                    if (!cont.isActive) return@addOnFailureListener
                    cont.resume(
                        DriveAuthOutcome.Error(
                            exc.localizedMessage ?: "Gagal memulai login Google Drive. Pastikan Google Play Services aktif."
                        )
                    )
                }
                .addOnCanceledListener {
                    if (!cont.isActive) return@addOnCanceledListener
                    cont.resume(DriveAuthOutcome.Error("Permintaan izin Google Drive dibatalkan."))
                }
        }

    fun handleAuthorizationResultIntent(data: Intent?): DriveAuthOutcome {
        return runCatching {
            val result = authClient.getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                tokenStorage.saveAccessToken(token, System.currentTimeMillis() + TOKEN_TTL_MS)
                DriveAuthOutcome.Authorized(token)
            } else {
                DriveAuthOutcome.Error("Login Google dibatalkan atau token tidak diterima.")
            }
        }.getOrElse { exc ->
            DriveAuthOutcome.Error(exc.localizedMessage ?: "Gagal memproses hasil login Google.")
        }
    }

    companion object {
        const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        private const val TOKEN_TTL_MS = 55L * 60L * 1000L
    }
}
