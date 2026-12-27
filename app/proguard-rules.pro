# R8 / ProGuard rules for QSTile (ColorOS)
# Keep minimal surface — R8 automatically preserves manifest-declared components
# (Activities, Services, TileServices).

# Strip Android verbose/debug log calls in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Remove Kotlin metadata assertions / intrinsics overhead in release APK
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    public static void checkNotNull(java.lang.Object);
    public static void checkNotNull(java.lang.Object, java.lang.String);
    public static void checkExpressionValueIsNotNull(java.lang.Object, java.lang.String);
    public static void checkNotNullExpressionValue(java.lang.Object, java.lang.String);
    public static void checkParameterIsNotNull(java.lang.Object, java.lang.String);
    public static void checkNotNullParameter(java.lang.Object, java.lang.String);
}

# Keep TileService subclasses intact for SystemUI binder reflection
-keep public class com.qstile.coloros.tiles.** extends android.service.quicksettings.TileService {
    public <init>();
}
