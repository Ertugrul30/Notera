package com.inknote.app.model

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.FontRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.inknote.app.R
import java.io.File

/**
 * Uygulamada kullanılabilen yerleşik (`res/font`) veya kullanıcının cihazdan
 * yüklediği özel (`.ttf` / `.otf`) font seçeneği.
 *
 * @property name Benzersiz font adı ([ConvertedTextBlock.fontFamilyName] içinde saklanır).
 * @property displayName Arayüzde gösterilen okunaklı ad.
 * @property subtitle Kısa stil açıklaması (örn. "El Yazısı", "Defter", "Modern", "Özel").
 * @property fontResId Yerleşik `res/font` kaynak kimliği (özel fontlarda null).
 * @property customFilePath Kullanıcının içe aktardığı `.ttf` dosyasının yerel yolu.
 */
@Immutable
data class AppFontOption(
    val name: String,
    val displayName: String,
    val subtitle: String,
    @FontRes val fontResId: Int? = null,
    val customFilePath: String? = null
) {
    /** Compose [FontFamily] örneğini üretir. */
    fun toFontFamily(): FontFamily {
        if (fontResId != null) {
            return FontFamily(Font(fontResId))
        }
        if (customFilePath != null) {
            val file = File(customFilePath)
            if (file.exists()) {
                return runCatching {
                    FontFamily(Typeface.createFromFile(file))
                }.getOrDefault(FontFamily.Default)
            }
        }
        return FontFamily.Default
    }

    companion object {
        /** Uygulamayla birlikte gelen 4 farklı karakterde açık kaynak Türkçe destekli font. */
        val BuiltInFonts: List<AppFontOption> = listOf(
            AppFontOption(
                name = "Caveat",
                displayName = "Caveat",
                subtitle = "El Yazısı",
                fontResId = R.font.caveat_regular
            ),
            AppFontOption(
                name = "Patrick Hand",
                displayName = "Patrick Hand",
                subtitle = "Düzenli Defter",
                fontResId = R.font.patrick_hand_regular
            ),
            AppFontOption(
                name = "Lora",
                displayName = "Lora",
                subtitle = "Klasik Serif",
                fontResId = R.font.lora_regular
            ),
            AppFontOption(
                name = "Inter",
                displayName = "Inter",
                subtitle = "Modern Sans",
                fontResId = R.font.inter_regular
            )
        )
    }
}

/**
 * Kullanıcının cihazından seçtiği özel `.ttf`/`.otf` font dosyalarını uygulamanın
 * dahili depolamasına kopyalayan ve listeleyen yardımcı sınıf.
 */
object CustomFontStorage {

    private const val CUSTOM_FONTS_DIR = "custom_fonts"

    /** Daha önce içe aktarılmış özel fontları yükler. */
    fun loadSavedCustomFonts(context: Context): List<AppFontOption> {
        val dir = File(context.filesDir, CUSTOM_FONTS_DIR)
        if (!dir.exists()) return emptyList()

        return dir.listFiles()
            ?.filter { it.isFile && (it.extension.equals("ttf", true) || it.extension.equals("otf", true)) }
            ?.sortedBy { it.name.lowercase() }
            ?.map { file ->
                val cleanName = file.nameWithoutExtension.replace('_', ' ').trim()
                AppFontOption(
                    name = "custom_${file.nameWithoutExtension}",
                    displayName = cleanName.ifBlank { "Özel Font" },
                    subtitle = "Özel Font",
                    customFilePath = file.absolutePath
                )
            }
            ?: emptyList()
    }

    /**
     * [uri] üzerinden seçilen `.ttf`/`.otf` dosyasını dahili depolamaya kopyalar,
     * geçerli bir font olduğunu doğrular ve [AppFontOption] olarak döndürür.
     */
    fun importFontFromUri(context: Context, uri: Uri): Result<AppFontOption> = runCatching {
        val dir = File(context.filesDir, CUSTOM_FONTS_DIR).apply { mkdirs() }
        val originalName = queryDisplayName(context, uri) ?: "OzelFont_${System.currentTimeMillis()}.ttf"
        val ext = originalName.substringAfterLast('.', "ttf").lowercase()
        val safeBaseName = originalName
            .substringBeforeLast('.')
            .replace(Regex("[^a-zA-Z0-9çğıöşüÇĞİÖŞÜ _-]"), "")
            .trim()
            .ifBlank { "OzelFont_${System.currentTimeMillis()}" }
            .replace(' ', '_')

        val targetFile = File(dir, "$safeBaseName.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            targetFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: error("Font dosyası okunamadı.")

        // Dosyanın gerçekten geçerli bir font olduğunu doğrula
        val typeface = Typeface.createFromFile(targetFile)
        if (typeface == Typeface.DEFAULT) {
            targetFile.delete()
            error("Geçerli bir .ttf veya .otf font dosyası seçin.")
        }

        AppFontOption(
            name = "custom_$safeBaseName",
            displayName = safeBaseName.replace('_', ' '),
            subtitle = "Özel Font",
            customFilePath = targetFile.absolutePath
        )
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
    }
}
