

# --- LocalDrop R8 Hardening ---
-repackageclasses 'o'
-allowaccessmodification
-renamesourcefileattribute SourceFile

# Remove logs de depuração no release
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Mantém classes necessárias do leitor de QR Code (ZXing / JourneyApps)
-keep class com.journeyapps.barcodescanner.** { *; }
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**
