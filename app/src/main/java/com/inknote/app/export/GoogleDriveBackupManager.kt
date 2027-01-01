package com.inknote.app.export

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

sealed interface DriveBackupStatus {
    data object Idle : DriveBackupStatus
    data class Loading(val message: String) : DriveBackupStatus
    data class Success(val message: String) : DriveBackupStatus
    data class Error(val message: String) : DriveBackupStatus
}

data class GoogleDriveProfile(
    val displayName: String,
    val email: String
)

sealed interface DriveAuthOutcome {
    data class Authorized(val accessToken: String) : DriveAuthOutcome
    data class NeedsConsent(val pendingIntent: PendingIntent) : DriveAuthOutcome
    data class Failed(val message: String) : DriveAuthOutcome
}

/**
 * Sıfırdan yenilenen, modern Google Identity AuthorizationClient + Drive v3 REST API
 * tabanlı bulut yedekleme yöneticisi.
 *
 * - Eski/kullanımdan kaldırılan `GoogleSignIn` yerine güncel `Identity.getAuthorizationClient` kullanır.
 * - Yalnızca `drive.file` kapsamıyla kullanıcının Drive hesabındaki `Notera_Backups/notera_backup_latest.zip`
 *   dosyasını yönetir; diğer Drive dosyalarına asla erişmez.
 * - Arka plan `WorkManager` günlük otomatik yedeklemesi için sessiz token yenilemesini destekler.
 */
object GoogleDriveBackupManager {

    const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
    private const val EMAIL_SCOPE = "https://www.googleapis.com/auth/userinfo.email"
    private const val PROFILE_SCOPE = "https://www.googleapis.com/auth/userinfo.profile"

    private const val BACKUP_FOLDER_NAME = "Notera_Backups"
    private const val BACKUP_FILE_NAME = "notera_backup_latest.zip"
    private const val FOLDER_MIME = "application/vnd.google-apps.folder"
    private const val ZIP_MIME = "application/zip"
    private const val JSON_MIME = "application/json; charset=UTF-8"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .build()
    }

    private fun buildAuthRequest(): AuthorizationRequest =
        AuthorizationRequest.builder()
            .setRequestedScopes(
                listOf(
                    Scope(DRIVE_FILE_SCOPE),
                    Scope(EMAIL_SCOPE),
                    Scope(PROFILE_SCOPE)
                )
            )
            .build()

    /**
     * Google Drive OAuth2 yetkilendirmesini başlatır.
     * Kullanıcı daha önce onay verdiyse sessizce erişim belirteci (`accessToken`) döner;
     * ilk kez bağlıyorsa Google onay ekranı için `PendingIntent` döner.
     */
    suspend fun requestAuthorization(context: Context): DriveAuthOutcome = withContext(Dispatchers.IO) {
        runCatching {
            val result = Identity.getAuthorizationClient(context.applicationContext)
                .authorize(buildAuthRequest())
                .await()
            when {
                result.hasResolution() && result.pendingIntent != null -> {
                    DriveAuthOutcome.NeedsConsent(result.pendingIntent!!)
                }
                !result.accessToken.isNullOrBlank() -> {
                    DriveAuthOutcome.Authorized(result.accessToken!!)
                }
                else -> DriveAuthOutcome.Failed("Google erişim belirteci alınamadı.")
            }
        }.getOrElse { err ->
            val msg = err.localizedMessage.orEmpty()
            val friendly = when {
                msg.contains("UNREGISTERED_ON_API_CONSOLE", ignoreCase = true) ||
                    msg.contains("10:") || msg.contains("DEVELOPER_ERROR") || msg.contains("28444") ->
                    "Otomatik Google hesap bağlantısı için geliştiricinin Cloud Console kaydı gerekir. Yukarıdaki 'Drive'a Kaydet' ve 'Drive'dan Yükle' butonları şu an doğrudan çalışmaktadır."
                msg.contains("12501") || msg.contains("CANCELED") ->
                    "Google hesap bağlantısı iptal edildi."
                else -> "Google Drive bağlantısı başlatılamadı: ${msg.ifBlank { "İnternet bağlantınızı kontrol edin." }}"
            }
            DriveAuthOutcome.Failed(friendly)
        }
    }

    /**
     * Google onay ekranından dönen `Intent` içinden `accessToken` çıkarır.
     */
    fun extractAccessTokenFromIntent(context: Context, data: Intent?): Result<String> = runCatching {
        if (data == null) error("Google hesap seçimi iptal edildi.")
        val result = Identity.getAuthorizationClient(context.applicationContext)
            .getAuthorizationResultFromIntent(data)
        result.accessToken?.takeIf { it.isNotBlank() }
            ?: error("Google Drive erişim izni alınamadı.")
    }

    /**
     * Bağlanan kullanıcının ad ve e-posta bilgisini Google UserInfo uç noktasından okur.
     */
    suspend fun fetchUserProfile(accessToken: String): GoogleDriveProfile = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://www.googleapis.com/oauth2/v3/userinfo")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val obj = JSONObject(resp.body?.string().orEmpty())
                val email = obj.optString("email", "").ifBlank { "Google Hesabı" }
                val name = obj.optString("name", "").ifBlank { email.substringBefore('@') }
                GoogleDriveProfile(displayName = name, email = email)
            }
        }.getOrDefault(GoogleDriveProfile(displayName = "Google Hesabı", email = "Bağlı Hesap"))
    }

    /**
     * Arka plan `WorkManager` veya manuel yedekleme için sessizce güncel `accessToken` alır.
     */
    private suspend fun getSilentAccessToken(context: Context): String {
        val result = Identity.getAuthorizationClient(context.applicationContext)
            .authorize(buildAuthRequest())
            .await()
        if (result.hasResolution()) {
            error("Google Drive oturumunun yeniden onaylanması gerekiyor. Lütfen Ayarlar'dan tekrar bağlanın.")
        }
        return result.accessToken?.takeIf { it.isNotBlank() }
            ?: error("Google Drive erişim belirteci alınamadı.")
    }

    /**
     * Tam `.zip` yedeğini (Room DB + görseller + ses kayıtları + özel fontlar)
     * Google Drive'daki `Notera_Backups/notera_backup_latest.zip` konumuna yükler.
     */
    suspend fun uploadBackupToDrive(
        context: Context,
        knownAccessToken: String? = null
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val appContext = context.applicationContext
            val token = knownAccessToken?.takeIf { it.isNotBlank() } ?: getSilentAccessToken(appContext)
            val zipFile = BackupManager.exportFullBackupZip(appContext).getOrThrow()

            val folderId = findOrCreateBackupFolder(token)
            val existingFileId = findBackupFileId(token, folderId)

            if (existingFileId != null) {
                updateExistingZip(token, existingFileId, zipFile)
            } else {
                createNewZipInFolder(token, folderId, zipFile)
            }
            System.currentTimeMillis()
        }
    }

    /**
     * Google Drive'daki `Notera_Backups/notera_backup_latest.zip` dosyasını indirip geri yükler.
     */
    suspend fun restoreBackupFromDrive(
        context: Context,
        knownAccessToken: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val appContext = context.applicationContext
            val token = knownAccessToken?.takeIf { it.isNotBlank() } ?: getSilentAccessToken(appContext)

            val folderId = findBackupFolderId(token)
                ?: error("Google Drive hesabınızda '$BACKUP_FOLDER_NAME' klasörü bulunamadı.")
            val fileId = findBackupFileId(token, folderId)
                ?: error("Google Drive'da geri yüklenecek yedek dosyası bulunamadı.")

            val tempZip = File(appContext.cacheDir, "drive_restore_${System.currentTimeMillis()}.zip")
            try {
                downloadFile(token, fileId, tempZip)
                BackupManager.restoreFromBackupFile(appContext, tempZip).getOrThrow()
            } finally {
                tempZip.delete()
            }
        }
    }

    private fun findBackupFolderId(token: String): String? {
        val query = "name='$BACKUP_FOLDER_NAME' and mimeType='$FOLDER_MIME' and trashed=false"
        val url = "https://www.googleapis.com/drive/v3/files?q=${URLEncoder.encode(query, "UTF-8")}&fields=files(id,name)&spaces=drive"
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Drive klasörü sorgulanamadı (HTTP ${resp.code}).")
            val files = JSONObject(resp.body?.string().orEmpty()).optJSONArray("files")
            return if (files != null && files.length() > 0) files.getJSONObject(0).getString("id") else null
        }
    }

    private fun findOrCreateBackupFolder(token: String): String {
        findBackupFolderId(token)?.let { return it }
        val meta = JSONObject().apply {
            put("name", BACKUP_FOLDER_NAME)
            put("mimeType", FOLDER_MIME)
        }
        val req = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files?fields=id")
            .header("Authorization", "Bearer $token")
            .post(meta.toString().toRequestBody(JSON_MIME.toMediaType()))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Drive yedek klasörü oluşturulamadı (HTTP ${resp.code}).")
            return JSONObject(resp.body?.string().orEmpty()).getString("id")
        }
    }

    private fun findBackupFileId(token: String, folderId: String): String? {
        val query = "name='$BACKUP_FILE_NAME' and '$folderId' in parents and trashed=false"
        val url = "https://www.googleapis.com/drive/v3/files?q=${URLEncoder.encode(query, "UTF-8")}&fields=files(id,name)&spaces=drive"
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Drive yedek dosyası aranamadı (HTTP ${resp.code}).")
            val files = JSONObject(resp.body?.string().orEmpty()).optJSONArray("files")
            return if (files != null && files.length() > 0) files.getJSONObject(0).getString("id") else null
        }
    }

    private fun createNewZipInFolder(token: String, folderId: String, zipFile: File) {
        val meta = JSONObject().apply {
            put("name", BACKUP_FILE_NAME)
            put("parents", org.json.JSONArray().put(folderId))
        }
        val multipart = MultipartBody.Builder()
            .setType("multipart/related".toMediaType())
            .addPart(meta.toString().toRequestBody(JSON_MIME.toMediaType()))
            .addPart(zipFile.asRequestBody(ZIP_MIME.toMediaType()))
            .build()

        val req = Request.Builder()
            .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart")
            .header("Authorization", "Bearer $token")
            .post(multipart)
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Drive'a yedek yüklenemedi (HTTP ${resp.code}).")
        }
    }

    private fun updateExistingZip(token: String, fileId: String, zipFile: File) {
        val req = Request.Builder()
            .url("https://www.googleapis.com/upload/drive/v3/files/$fileId?uploadType=media")
            .header("Authorization", "Bearer $token")
            .patch(zipFile.asRequestBody(ZIP_MIME.toMediaType()))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Drive yedeği güncellenemedi (HTTP ${resp.code}).")
        }
    }

    private fun downloadFile(token: String, fileId: String, targetFile: File) {
        val req = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Drive yedeği indirilemedi (HTTP ${resp.code}).")
            val body = resp.body ?: error("Boş Drive yanıtı.")
            body.byteStream().use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                    output.flush()
                }
            }
        }
    }
}
