package com.inknote.app.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import java.util.UUID

/**
 * Çıkartma (Sticker) kategorileri — Son Kullanılanlar, Yapışkan Not, Eğitim, Planlama,
 * Hava Durumu, Sevimli, Doğa, Duygu & Enerji, Yaşam ve Özel Çıkartmalarım.
 */
enum class StickerCategory(val label: String) {
    RECENT("Son Kullanılanlar"),
    STICKY_NOTES("Yapışkan Not"),
    STUDY("Eğitim"),
    PLANNING("Planlama"),
    WEATHER("Hava Durumu"),
    CUTE("Sevimli"),
    NATURE("Doğa"),
    MOOD("Duygu & Enerji"),
    LIFESTYLE("Yaşam"),
    CUSTOM("Özel")
}

/**
 * 50 adet yüksek çözünürlüklü 3D Fluent illüstrasyon çıkartma (MIT lisanslı, çevrimdışı gömülü)
 * + 20 adet programatik vektörel çıkartma (Yapışkan Not, Eğitim rozetleri ve Hava Durumu).
 */
enum class StickerType(
    val label: String,
    val category: StickerCategory,
    val assetFile: String,
    val defaultColor: Color = Color(0xFF0B57D0),
    val isVector: Boolean = false
) {
    // 0. Yapışkan Notlar (10 vektörel post-it)
    STICKY_YELLOW_FOLD("Sarı Not", StickerCategory.STICKY_NOTES, "vector:sticky_yellow_fold", Color(0xFFFFF176), isVector = true),
    STICKY_PINK_TAPE("Pembe Bantlı", StickerCategory.STICKY_NOTES, "vector:sticky_pink_tape", Color(0xFFF8BBD0), isVector = true),
    STICKY_MINT_PIN("Mint Raptiye", StickerCategory.STICKY_NOTES, "vector:sticky_mint_pin", Color(0xFFB2DFDB), isVector = true),
    STICKY_BLUE_LINED("Mavi Çizgili", StickerCategory.STICKY_NOTES, "vector:sticky_blue_lined", Color(0xFFBBDEFB), isVector = true),
    STICKY_LAVENDER_CHECK("Lila Liste", StickerCategory.STICKY_NOTES, "vector:sticky_lavender_check", Color(0xFFE1BEE7), isVector = true),
    STICKY_PEACH_TAPE("Şeftali Not", StickerCategory.STICKY_NOTES, "vector:sticky_peach_tape", Color(0xFFFFCCBC), isVector = true),
    STICKY_CREAM_GRID("Kareli Not", StickerCategory.STICKY_NOTES, "vector:sticky_cream_grid", Color(0xFFFFF8E1), isVector = true),
    STICKY_CORAL_FLAG("Mercan Şerit", StickerCategory.STICKY_NOTES, "vector:sticky_coral_flag", Color(0xFFFF8A80), isVector = true),
    STICKY_TEAL_STRIP("Turkuaz Bant", StickerCategory.STICKY_NOTES, "vector:sticky_teal_strip", Color(0xFF80CBC4), isVector = true),
    STICKY_LEMON_STAR("Yıldızlı Not", StickerCategory.STICKY_NOTES, "vector:sticky_lemon_star", Color(0xFFFFF59D), isVector = true),

    // 1. Eğitim (10 3D Fluent + 6 vektörel eğitim rozeti)
    BOOKS("Kitaplar", StickerCategory.STUDY, "books.png"),
    BOOK_OPEN("Açık Kitap", StickerCategory.STUDY, "open_book.png"),
    IDEA_BULB("Parlak Fikir", StickerCategory.STUDY, "light_bulb.png"),
    GRAD_CAP("Mezuniyet", StickerCategory.STUDY, "grad_cap.png"),
    PENCIL("Kalem", StickerCategory.STUDY, "pencil.png"),
    NOTEPAD("Not Defteri", StickerCategory.STUDY, "notepad.png"),
    MICROSCOPE("Mikroskop", StickerCategory.STUDY, "microscope.png"),
    BRAIN("Beyin", StickerCategory.STUDY, "brain.png"),
    RULER("Gönye Cetvel", StickerCategory.STUDY, "ruler.png"),
    TROPHY("Başarı Kupası", StickerCategory.STUDY, "trophy.png"),
    EDU_FORMULA("Formül f(x)", StickerCategory.STUDY, "vector:edu_formula", Color(0xFF3949AB), isVector = true),
    EDU_CHECKLIST("Görev Listesi", StickerCategory.STUDY, "vector:edu_checklist", Color(0xFF00897B), isVector = true),
    EDU_FLAG("Önemli Bayrak", StickerCategory.STUDY, "vector:edu_flag", Color(0xFFE53935), isVector = true),
    EDU_IMPORTANT_BADGE("Önemli Rozet", StickerCategory.STUDY, "vector:edu_important_badge", Color(0xFFD81B60), isVector = true),
    EDU_EXAM_BADGE("Sınav!", StickerCategory.STUDY, "vector:edu_exam_badge", Color(0xFFC62828), isVector = true),
    EDU_TIP_BADGE("İpucu", StickerCategory.STUDY, "vector:edu_tip_badge", Color(0xFFFB8C00), isVector = true),

    // 2. Planlama & Ofis (10)
    CALENDAR("Takvim", StickerCategory.PLANNING, "calendar.png"),
    CLOCK("Çalar Saat", StickerCategory.PLANNING, "alarm_clock.png"),
    HOURGLASS("Kum Saati", StickerCategory.PLANNING, "hourglass.png"),
    PIN("Raptiye", StickerCategory.PLANNING, "pushpin.png"),
    PAPERCLIP("Ataç", StickerCategory.PLANNING, "paperclip.png"),
    CHECK_TICK("Tamamlandı", StickerCategory.PLANNING, "check_mark.png"),
    WARNING("Dikkat", StickerCategory.PLANNING, "warning.png"),
    IMPORTANT("Önemli!", StickerCategory.PLANNING, "exclamation.png"),
    QUESTION("Soru", StickerCategory.PLANNING, "question.png"),
    BELL("Hatırlatıcı", StickerCategory.PLANNING, "bell.png"),

    // 3. Hava Durumu (4 3D Fluent + 4 vektörel hava durumu)
    SUN("Güneş", StickerCategory.WEATHER, "sun.png"),
    MOON("Hilal Ay", StickerCategory.WEATHER, "moon.png"),
    RAINBOW("Gökkuşağı", StickerCategory.WEATHER, "rainbow.png"),
    LIGHTNING("Şimşek", StickerCategory.WEATHER, "lightning.png"),
    WEATHER_CLOUDY("Bulutlu", StickerCategory.WEATHER, "vector:weather_cloudy", Color(0xFF90CAF9), isVector = true),
    WEATHER_PARTLY_SUNNY("Parçalı Bulutlu", StickerCategory.WEATHER, "vector:weather_partly_sunny", Color(0xFFFFB74D), isVector = true),
    WEATHER_RAINY("Yağmurlu", StickerCategory.WEATHER, "vector:weather_rainy", Color(0xFF42A5F5), isVector = true),
    WEATHER_SNOWY("Karlı", StickerCategory.WEATHER, "vector:weather_snowy", Color(0xFF81D4FA), isVector = true),

    // 4. Sevimli (10)
    CAT("Kedi", StickerCategory.CUTE, "cat.png"),
    DOG("Köpek", StickerCategory.CUTE, "dog.png"),
    BUTTERFLY("Kelebek", StickerCategory.CUTE, "butterfly.png"),
    CHERRY_BLOSSOM("Kiraz Çiçeği", StickerCategory.CUTE, "cherry_blossom.png"),
    HEART("Kalp", StickerCategory.CUTE, "heart.png"),
    SPARKLES("Parıltılar", StickerCategory.CUTE, "sparkles.png"),
    STAR("Yıldız", StickerCategory.CUTE, "star.png"),
    CAKE("Pasta", StickerCategory.CUTE, "cake.png"),
    GIFT("Hediye", StickerCategory.CUTE, "gift.png"),
    PARTY("Kutlama", StickerCategory.CUTE, "party.png"),

    // 5. Doğa (5)
    SUNFLOWER("Ayçiçeği", StickerCategory.NATURE, "sunflower.png"),
    CLOVER("Şans Yoncası", StickerCategory.NATURE, "clover.png"),
    CACTUS("Kaktüs", StickerCategory.NATURE, "cactus.png"),
    COFFEE("Kahve Molası", StickerCategory.NATURE, "coffee.png"),
    MOUNTAIN("Zirve", StickerCategory.NATURE, "mountain.png"),

    // 6. Duygu & Enerji (5)
    FIRE("Alev", StickerCategory.MOOD, "fire.png"),
    ROCKET("Roket", StickerCategory.MOOD, "rocket.png"),
    CROWN("Taç", StickerCategory.MOOD, "crown.png"),
    HUNDRED("100 Puan", StickerCategory.MOOD, "hundred.png"),
    TARGET("Hedef", StickerCategory.MOOD, "target.png"),

    // 7. Yaşam (6)
    HEADPHONE("Kulaklık", StickerCategory.LIFESTYLE, "headphone.png"),
    MUSIC("Müzik", StickerCategory.LIFESTYLE, "music.png"),
    CAMERA("Kamera", StickerCategory.LIFESTYLE, "camera.png"),
    PALETTE("Boya Paleti", StickerCategory.LIFESTYLE, "palette.png"),
    GAMEPAD("Oyun Kolu", StickerCategory.LIFESTYLE, "gamepad.png"),
    PIZZA("Pizza", StickerCategory.LIFESTYLE, "pizza.png")
}

/**
 * Tuvale eklenen, merkez tabanlı, 8 tutamaçlı + 360° döndürülebilir çıkartma öğesi.
 */
@Immutable
data class NoteSticker(
    val id: String = UUID.randomUUID().toString(),
    val type: StickerType,
    val centerX: Float,
    val centerY: Float,
    val width: Float = 156f,
    val height: Float = 156f,
    val rotationDegrees: Float = 0f,
    val color: Color = type.defaultColor,
    val customImagePath: String? = null,
    val layerId: String = CanvasLayer.DEFAULT_LAYER_ID
) {
    val left: Float get() = centerX - width * 0.5f
    val top: Float get() = centerY - height * 0.5f
    val right: Float get() = centerX + width * 0.5f
    val bottom: Float get() = centerY + height * 0.5f
    val bounds: Rect get() = Rect(left, top, right, bottom)
}
