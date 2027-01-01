package com.inknote.app.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.inknote.app.data.InkNoteDatabase
import com.inknote.app.util.runCatchingLogged
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Room veritabanını, içe aktarılmış PDF/Office belgelerini, ses kayıtlarını,
 * görselleri, küçük önizlemeleri ve özel `.ttf` fontları tek bir `.zip` arşivinde
 * dışa aktaran ve geri yükleyen tam yedekleme yöneticisi.
 */
object BackupManager {

    private const val TAG = "BackupManager"

    private val BACKUP_SUBDIRS = listOf(
        "imported_docs",
        "page_backgrounds",
        "audio",
        "images",
        "note_images",
        "custom_stickers",
        "custom_fonts",
        "thumbnails"
    )

    /**
     * Tüm uygulama verilerini tek bir `.zip` arşivine paketler ve dosya yolunu döndürür.
     */
    suspend fun exportFullBackupZip(context: Context): Result<File> = withContext(Dispatchers.IO) {
        runCatchingLogged(TAG, "Tam yedek dışa aktarma") {
            val appContext = context.applicationContext
            // Veritabanı WAL değişikliklerini ana .db dosyasına boşaltmak için kapat
            InkNoteDatabase.closeInstance()

            val backupDir = File(appContext.cacheDir, "backups").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val zipFile = File(backupDir, "Kalemti_Yedek_$stamp.zip")

            ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
                // 1. Room veritabanı dosyaları
                val dbFile = appContext.getDatabasePath(InkNoteDatabase.DATABASE_NAME)
                val dbDir = dbFile.parentFile
                if (dbDir != null && dbDir.exists()) {
                    dbDir.listFiles()
                        ?.filter { it.isFile && it.name.startsWith(InkNoteDatabase.DATABASE_NAME) }
                        ?.forEach { file ->
                            addFileToZip(zos, file, "databases/${file.name}")
                        }
                }

                // 2. Medya, belge, ses, görsel ve özel font klasörleri
                for (dirName in BACKUP_SUBDIRS) {
                    val dir = File(appContext.filesDir, dirName)
                    if (dir.exists() && dir.isDirectory) {
                        dir.walkTopDown()
                            .filter { it.isFile }
                            .forEach { file ->
                                val relPath = file.relativeTo(appContext.filesDir).path
                                addFileToZip(zos, file, "files/$relPath")
                            }
                    }
                }
            }

            zipFile
        }
    }

    /**
     * Oluşturulan `.zip` yedek dosyasını Android sistem paylaşım menüsüyle dışa aktarır.
     */
    fun shareBackupZip(context: Context, zipFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            zipFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, zipFile.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Yedeği Kaydet / Paylaş").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    /**
     * Seçilen `.zip` yedek arşivinden Room veritabanını ve tüm medya dosyalarını geri yükler.
     */
    suspend fun restoreFromBackupZip(context: Context, zipUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatchingLogged(TAG, "URI üzerinden yedek geri yükleme") {
                val appContext = context.applicationContext
                InkNoteDatabase.closeInstance()

                val dbDir = appContext.getDatabasePath(InkNoteDatabase.DATABASE_NAME).parentFile
                    ?.apply { mkdirs() }
                    ?: error("Veritabanı dizinine erişilemedi.")

                // Eski WAL/SHM artıklarını temizle
                dbDir.listFiles()
                    ?.filter { it.name.startsWith(InkNoteDatabase.DATABASE_NAME) }
                    ?.forEach { it.delete() }

                val filesRootCanonical = appContext.filesDir.canonicalPath
                val dbRootCanonical = dbDir.canonicalPath

                appContext.contentResolver.openInputStream(zipUri)?.use { rawInput ->
                    ZipInputStream(BufferedInputStream(rawInput)).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            if (!entry.isDirectory) {
                                val targetFile = when {
                                    entry.name.startsWith("databases/") -> {
                                        val name = entry.name.removePrefix("databases/")
                                        File(dbDir, name).also { f ->
                                            require(f.canonicalPath.startsWith(dbRootCanonical)) {
                                                "Geçersiz yedek yolu."
                                            }
                                        }
                                    }
                                    entry.name.startsWith("files/") -> {
                                        val rel = entry.name.removePrefix("files/")
                                        File(appContext.filesDir, rel).also { f ->
                                            require(f.canonicalPath.startsWith(filesRootCanonical)) {
                                                "Geçersiz yedek yolu."
                                            }
                                        }
                                    }
                                    else -> null
                                }

                                if (targetFile != null) {
                                    targetFile.parentFile?.mkdirs()
                                    FileOutputStream(targetFile).use { out ->
                                        zis.copyTo(out)
                                    }
                                }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                } ?: error("Yedek dosyası okunamadı.")
            }
        }

    /**
     * Yerel bir `.zip` dosyasından (ör. Google Drive'dan indirilen yedekten) tüm verileri geri yükler.
     */
    suspend fun restoreFromBackupFile(context: Context, zipFile: File): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatchingLogged(TAG, "Yerel dosyadan yedek geri yükleme (${zipFile.name})") {
                val appContext = context.applicationContext
                InkNoteDatabase.closeInstance()

                val dbDir = appContext.getDatabasePath(InkNoteDatabase.DATABASE_NAME).parentFile
                    ?.apply { mkdirs() }
                    ?: error("Veritabanı dizinine erişilemedi.")

                dbDir.listFiles()
                    ?.filter { it.name.startsWith(InkNoteDatabase.DATABASE_NAME) }
                    ?.forEach { it.delete() }

                val filesRootCanonical = appContext.filesDir.canonicalPath
                val dbRootCanonical = dbDir.canonicalPath

                FileInputStream(zipFile).use { rawInput ->
                    ZipInputStream(BufferedInputStream(rawInput)).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            if (!entry.isDirectory) {
                                val targetFile = when {
                                    entry.name.startsWith("databases/") -> {
                                        val name = entry.name.removePrefix("databases/")
                                        File(dbDir, name).also { f ->
                                            require(f.canonicalPath.startsWith(dbRootCanonical)) {
                                                "Geçersiz yedek yolu."
                                            }
                                        }
                                    }
                                    entry.name.startsWith("files/") -> {
                                        val rel = entry.name.removePrefix("files/")
                                        File(appContext.filesDir, rel).also { f ->
                                            require(f.canonicalPath.startsWith(filesRootCanonical)) {
                                                "Geçersiz yedek yolu."
                                            }
                                        }
                                    }
                                    else -> null
                                }

                                if (targetFile != null) {
                                    targetFile.parentFile?.mkdirs()
                                    FileOutputStream(targetFile).use { out ->
                                        zis.copyTo(out)
                                    }
                                }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                }
            }
        }

    private fun addFileToZip(zos: ZipOutputStream, file: File, entryName: String) {
        FileInputStream(file).buffered().use { input ->
            zos.putNextEntry(ZipEntry(entryName))
            input.copyTo(zos)
            zos.closeEntry()
        }
    }
}
