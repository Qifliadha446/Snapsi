# Snapsi release (R8). Libraries in use (kotlinx.serialization, Room, CameraX, Compose, ZXing, DataStore) ship
# their own consumer rules; Snapsi uses no reflection of its own in release builds.

# Keep line numbers for readable crash reports in the diagnostics export; hide the source file name.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# No verbose/debug logcat in release (AppLog already skips info lines when BuildConfig.DEBUG is false).
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
