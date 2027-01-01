# Notera Release R8 / ProGuard Güvenlik Kuralları

# Release derlemede debug/verbose log çağrılarını temizle
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Kotlinx Serialization (Not/Sayfa JSON & GitHub Release DTO)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.inknote.app.**$$serializer { *; }
-keep @kotlinx.serialization.Serializable class com.inknote.app.** { *; }
-keep class com.inknote.app.data.preferences.** { *; }
-keepclassmembers class com.inknote.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.inknote.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room Database Entity & DAO + WorkManager Worker
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep class com.inknote.app.data.entity.** { *; }
-keep class com.inknote.app.data.dao.** { *; }
-keep class com.inknote.app.model.** { *; }
-keep class * extends androidx.work.CoroutineWorker { *; }
-keep class com.inknote.app.export.DriveAutoBackupWorker { *; }

# ML Kit Digital Ink Recognition & Play Services
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
