package com.example.data.remote

import android.accounts.Account
import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.example.R
import com.example.data.local.SecureTokenStorage
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.suspendCancellableCoroutine
import java.security.MessageDigest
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
    private val appAuthClient = Identity.getAuthorizationClient(context.applicationContext)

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

    fun getPackageName(): String = context.applicationContext.packageName

    @Suppress("DEPRECATION")
    fun getAppSigningSha1(): String {
        return runCatching {
            val pm = context.applicationContext.packageManager
            val pkg = context.applicationContext.packageName
            val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo
                val sigs = if (signingInfo?.hasMultipleSigners() == true) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo?.signingCertificateHistory
                }
                sigs?.firstOrNull()?.toByteArray()
            } else {
                val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
                info.signatures?.firstOrNull()?.toByteArray()
            } ?: return "Tidak terbaca"

            val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
            digest.joinToString(":") { b -> "%02X".format(b) }
        }.getOrDefault("Tidak terbaca")
    }

    suspend fun getOrRefreshAccessToken(accountEmail: String? = null): String? {
        getStoredTokenOrNull()?.let { return it }
        return when (val outcome = requestDriveAuthorization(activity = null, accountEmail = accountEmail)) {
            is DriveAuthOutcome.Authorized -> outcome.accessToken
            else -> null
        }
    }

    suspend fun refreshTokenSilently(accountEmail: String? = null): String? {
        tokenStorage.clearToken()
        return when (val outcome = requestDriveAuthorization(activity = null, accountEmail = accountEmail)) {
            is DriveAuthOutcome.Authorized -> outcome.accessToken
            else -> null
        }
    }

    /**
     * Prompts Google account selection via Credential Manager first (recommended by Google Identity),
     * then requests Google Drive scope authorization on the selected account using the Activity context.
     */
    suspend fun requestInteractiveDriveSignIn(
        activity: Activity,
        existingEmail: String? = null
    ): DriveAuthOutcome {
        val selectedEmail = existingEmail?.takeIf { it.isNotBlank() }
            ?: selectGoogleAccountEmail(activity)
        return requestDriveAuthorization(activity = activity, accountEmail = selectedEmail)
    }

    private suspend fun selectGoogleAccountEmail(activity: Activity): String? {
        return runCatching {
            val webClientId = context.getString(R.string.google_oauth_web_client_id).trim()
            if (webClientId.isBlank()) return null
            val option = GetSignInWithGoogleOption.Builder(webClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val credentialManager = CredentialManager.create(activity)
            val result = credentialManager.getCredential(activity, request)
            val googleIdCredential = GoogleIdTokenCredential.createFrom(result.credential.data)
            googleIdCredential.id.takeIf { it.contains("@") }
        }.getOrNull()
    }

    suspend fun requestDriveAuthorization(
        activity: Activity? = null,
        accountEmail: String? = null
    ): DriveAuthOutcome =
        suspendCancellableCoroutine { cont ->
            val builder = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
            if (!accountEmail.isNullOrBlank()) {
                builder.setAccount(Account(accountEmail, "com.google"))
            }
            val request = builder.build()
            val client = if (activity != null) {
                Identity.getAuthorizationClient(activity)
            } else {
                appAuthClient
            }

            client.authorize(request)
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
                    cont.resume(DriveAuthOutcome.Error(formatAuthError(exc)))
                }
                .addOnCanceledListener {
                    if (!cont.isActive) return@addOnCanceledListener
                    cont.resume(DriveAuthOutcome.Error("Permintaan izin Google Drive dibatalkan."))
                }
        }

    fun handleAuthorizationResultIntent(activity: Activity?, data: Intent?): DriveAuthOutcome {
        return runCatching {
            val client = if (activity != null) {
                Identity.getAuthorizationClient(activity)
            } else {
                appAuthClient
            }
            val result = client.getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                tokenStorage.saveAccessToken(token, System.currentTimeMillis() + TOKEN_TTL_MS)
                DriveAuthOutcome.Authorized(token)
            } else {
                DriveAuthOutcome.Error("Login Google dibatalkan atau token tidak diterima.")
            }
        }.getOrElse { exc ->
            DriveAuthOutcome.Error(formatAuthError(exc))
        }
    }

    private fun formatAuthError(exc: Throwable): String {
        val apiExc = exc as? ApiException
        return when (apiExc?.statusCode) {
            CommonStatusCodes.INTERNAL_ERROR,
            CommonStatusCodes.DEVELOPER_ERROR -> {
                "Gagal OAuth Google Drive (Kode ${apiExc.statusCode}). Pastikan Android OAuth Client ID di Google Cloud Console sudah memakai Package Name & SHA-1 yang tampil di Pengaturan Admin, Google Drive API aktif, dan akun Google Anda terdaftar sebagai Test User."
            }
            CommonStatusCodes.NETWORK_ERROR -> {
                "Koneksi internet bermasalah saat menghubungi Google Drive. Coba lagi saat online."
            }
            CommonStatusCodes.CANCELED -> {
                "Login Google Drive dibatalkan."
            }
            CommonStatusCodes.SIGN_IN_REQUIRED -> {
                "Belum ada akun Google aktif di perangkat ini. Masuk ke akun Google di Pengaturan Android terlebih dahulu."
            }
            else -> exc.localizedMessage ?: "Gagal memulai login Google Drive. Pastikan Google Play Services aktif."
        }
    }

    companion object {
        const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        private const val TOKEN_TTL_MS = 55L * 60L * 1000L
    }
}
