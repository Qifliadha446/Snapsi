# Snapsi release (R8). Libraries in use (kotlinx.serialization, Room, CameraX, Compose, ZXing, DataStore) ship
# their own consumer rules; Snapsi uses no reflection of its own in release builds.

# Keep line numbers for readable crash reports in the diagnostics export; hide the source file name.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# 1.1.0 in-app updater: update.json is parsed into UpdateInfo; printer presets are stored as JSON. Keep the
# classes, their fields and the generated serializers so the JSON names never change in release builds.
-keep class com.snapsi.booth.update.UpdateInfo { *; }
-keep class com.snapsi.booth.update.UpdateInfo$$serializer { *; }
-keep class com.snapsi.booth.core.print.PrinterPreset { *; }
-keep class com.snapsi.booth.core.print.PrinterPreset$$serializer { *; }

# No verbose/debug logcat in release (AppLog already skips info lines when BuildConfig.DEBUG is false).
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
