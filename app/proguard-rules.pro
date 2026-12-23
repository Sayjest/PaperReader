# 1. Google AI Edge LiteRT-LM (нативные JNI-вызовы для .litertlm моделей)
-keep class com.google.ai.edge.litertlm.** { *; }
-dontwarn com.google.ai.edge.litertlm.**

# 2. PDFBox-Android (парсинг PDF и шрифты)
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn com.tom_roush.fontbox.**
-dontwarn org.bouncycastle.**

# 3. Google ML Kit Translate
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# 4. Проверка наличия Google Play Services через рефлексию (DictionaryEngine.isGoogleMlKitSupported)
-keep class com.google.android.gms.common.GoogleApiAvailability {
    public static com.google.android.gms.common.GoogleApiAvailability getInstance();
    public int isGooglePlayServicesAvailable(android.content.Context);
}
-dontwarn com.google.android.gms.**

# 5. AndroidX Media3 (фоновый аудиоплеер и MediaSessionService)
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# 6. Сохраняем имена и номера строк для читаемых стектрейсов при отладке релиза
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile