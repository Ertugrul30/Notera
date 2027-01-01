package com.inknote.app.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import com.inknote.app.data.preferences.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

@Immutable
data class UpdateReleaseInfo(
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val apkSha256: String? = null
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(val currentVersion: String) : AppUpdateState
    data class Available(val release: UpdateReleaseInfo) : AppUpdateState
    data class Downloading(val release: UpdateReleaseInfo, val progress: Float) : AppUpdateState
    data class ReadyToInstall(val release: UpdateReleaseInfo, val apkFile: File) : AppUpdateState
    data class Error(val message: String) : AppUpdateState
}

/**
 * GitHub Releases üzerinden yeni Notera sürümünü yalnızca HTTPS ile denetleyen yönetici.
 * R8/ProGuard karartmasından etkilenmemesi için doğrudan org.json.JSONObject kullanır;
 * Google Play Protect uyumluluğu için de kullanıcıyı doğrulanmış resmi GitHub indirme
 * bağlantısına yönlendirir.
 */
object AppUpdateManager {

    private val REPO_SLUG_REGEX = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun getInstalledVersionName(context: Context): String {
        return runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.versionName ?: "1.0.0"
        }.getOrDefault("1.0.0")
    }

    /**
     * `owner/repo` formatındaki GitHub deposunun en son sürümünü (`releases/latest`) kontrol eder.
     */
    suspend fun checkForUpdate(
        context: Context,
        repoSlug: String
    ): AppUpdateState = withContext(Dispatchers.IO) {
        val rawSlug = repoSlug.trim().ifBlank { AppSettings.DEFAULT_UPDATE_REPO_SLUG }
        val cleanSlug = rawSlug
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .trim('/')
        if (!REPO_SLUG_REGEX.matches(cleanSlug)) {
            return@withContext AppUpdateState.Error(
                "Geçerli bir GitHub depo adresi girin (ör. Ertugrul30/Notera)."
            )
        }

        val currentVersion = getInstalledVersionName(context)
        val url = "https://api.github.com/repos/$cleanSlug/releases/latest"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Notera-Android/$currentVersion")
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    return@withContext AppUpdateState.Error("Depoda henüz yayınlanmış bir sürüm (Release) bulunamadı.")
                }
                if (!response.isSuccessful) {
                    return@withContext AppUpdateState.Error("Güncelleme kontrolü başarısız (HTTP ${response.code}).")
                }
                val rawBody = response.body?.string().orEmpty()
                val root = JSONObject(rawBody)

                // "v1.0.2", "V.1.0.2", "V 1.0.2" gibi tüm etiketleri güvenle "1.0.2" yap
                val rawTag = root.optString("tag_name", "").trim()
                val remoteVersion = rawTag.dropWhile { !it.isDigit() }
                if (remoteVersion.isBlank()) {
                    return@withContext AppUpdateState.Error("Sürüm etiketi okunamadı ($rawTag).")
                }

                if (compareSemanticVersions(remoteVersion, currentVersion) <= 0) {
                    return@withContext AppUpdateState.UpToDate(currentVersion)
                }

                val releaseName = root.optString("name", "").trim().ifBlank { "Notera v$remoteVersion" }
                val releaseBody = root.optString("body", "").trim()
                    .ifBlank { "Yeni özellikler ve hata düzeltmeleri." }
                val htmlUrl = root.optString("html_url", "").trim()

                var directApkUrl: String? = null
                var apkSizeBytes = 0L
                var apkSha256: String? = null
                val assets = root.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            val dl = asset.optString("browser_download_url", "").trim()
                            if (dl.startsWith("https://github.com/")) {
                                directApkUrl = dl
                                apkSizeBytes = asset.optLong("size", 0L)
                                apkSha256 = normalizeSha256Digest(asset.optString("digest", ""))
                                break
                            }
                        }
                    }
                }

                val safeTargetUrl = directApkUrl
                    ?: htmlUrl.takeIf { it.startsWith("https://github.com/") }
                    ?: "https://github.com/$cleanSlug/releases/latest"

                AppUpdateState.Available(
                    UpdateReleaseInfo(
                        versionName = remoteVersion,
                        title = releaseName,
                        releaseNotes = releaseBody,
                        apkDownloadUrl = safeTargetUrl,
                        apkSizeBytes = apkSizeBytes,
                        apkSha256 = apkSha256
                    )
                )
            }
        }.getOrElse { err ->
            AppUpdateState.Error("Bağlantı hatası: ${err.localizedMessage ?: "İnternet bağlantınızı kontrol edin."}")
        }
    }

    /**
     * GitHub Releases üzerindeki APK dosyasını tarayıcı açmadan doğrudan uygulamanın kendi
     * önbelleğine indirir ve canlı ilerleme (`0f..1f`) bildirir.
     */
    suspend fun downloadUpdateApk(
        context: Context,
        release: UpdateReleaseInfo,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val url = release.apkDownloadUrl
            require(url.startsWith("https://")) { "Geçersiz indirme adresi." }
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Notera-Android/${getInstalledVersionName(context)}")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("İndirme başarısız (HTTP ${response.code}).")
                }
                val body = response.body ?: error("Boş yanıt alındı.")
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes
                val dir = File(context.cacheDir, "updates").apply { mkdirs() }
                // Eski güncelleme dosyalarını temizle
                dir.listFiles()?.forEach { runCatching { it.delete() } }
                val outFile = File(dir, "Notera_${release.versionName}.apk")
                val digest = MessageDigest.getInstance("SHA-256")
                body.byteStream().use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buf = ByteArray(16 * 1024)
                        var copied = 0L
                        var lastEmit = 0L
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            digest.update(buf, 0, read)
                            copied += read
                            val now = System.currentTimeMillis()
                            if (totalBytes > 0L && (now - lastEmit >= 120L || copied >= totalBytes)) {
                                lastEmit = now
                                onProgress((copied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                        output.flush()
                    }
                }
                val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                val expectedSha256 = release.apkSha256?.lowercase()
                if (expectedSha256 != null && !actualSha256.equals(expectedSha256, ignoreCase = true)) {
                    outFile.delete()
                    error("İndirilen APK'nın SHA-256 doğrulaması başarısız.")
                }
                if (!verifyApkPackage(context, outFile)) {
                    outFile.delete()
                    error("İndirilen APK mevcut uygulamanın paket adı veya imzasıyla eşleşmiyor.")
                }
                onProgress(1f)
                outFile
            }
        }
    }

    /**
     * Normalizes the GitHub Release asset `digest` field (`sha256:<hex>`) to lowercase hex.
     * Returns null when the value is missing or malformed.
     */
    internal fun normalizeSha256Digest(rawDigest: String?): String? {
        val trimmed = rawDigest?.trim().orEmpty()
        if (!trimmed.startsWith("sha256:", ignoreCase = true)) return null
        val hex = trimmed.substringAfter(':').trim().lowercase()
        return hex.takeIf { value ->
            value.length == 64 && value.all { it in '0'..'9' || it in 'a'..'f' }
        }
    }

    @Suppress("DEPRECATION")
    private fun verifyApkPackage(context: Context, apkFile: File): Boolean {
        val pm = context.packageManager
        val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNATURES)
        } ?: return false
        if (archiveInfo.packageName != context.packageName) return false

        val installedInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
        }
        val archiveSigners = archiveInfo.signerDigests()
        val installedSigners = installedInfo.signerDigests()
        return archiveSigners.isNotEmpty() && archiveSigners.any { it in installedSigners }
    }

    @Suppress("DEPRECATION")
    private fun PackageInfo.signerDigests(): Set<String> {
        val rawSignatures: List<Signature> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = signingInfo ?: return emptySet()
            if (info.hasMultipleSigners()) {
                info.apkContentsSigners.toList()
            } else {
                info.signingCertificateHistory?.toList().orEmpty()
            }
        } else {
            signatures?.toList().orEmpty()
        }
        return rawSignatures.map { signature ->
            MessageDigest.getInstance("SHA-256")
                .digest(signature.toByteArray())
                .joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    /**
     * İndirilen APK için Android'in yerleşik "Güncelle" sistem penceresini doğrudan açar.
     * Kullanıcı ilk kez uygulama içi yükleme yapıyorsa Android izin ayarını açar.
     */
    fun installDownloadedApk(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(permIntent) }
            return false
        }
        return runCatching {
            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            true
        }.getOrDefault(false)
    }

    /**
     * Doğrulanmış HTTPS GitHub APK / sürüm bağlantısını cihazın güvenli tarayıcısında açar.
     */
    fun openReleaseInBrowser(context: Context, releaseUrl: String): Boolean {
        if (!releaseUrl.startsWith("https://github.com/")) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(releaseUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    internal fun compareSemanticVersions(remote: String, local: String): Int {
        val rParts = remote.trim().dropWhile { !it.isDigit() }
            .split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val lParts = local.trim().dropWhile { !it.isDigit() }
            .split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r != l) return r.compareTo(l)
        }
        return 0
    }
}
