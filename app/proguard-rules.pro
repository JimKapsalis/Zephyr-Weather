# Keep Retrofit service interfaces, Moshi generated adapters, Room entities/DAOs, and Android manifest components intact under R8
-keep class com.example.ZephyrApplication { *; }
-keep class com.example.MainActivity { *; }
-keep class com.example.network.** { *; }
-keep class com.example.data.** { *; }
-keep class com.example.model.** { *; }
-keep class com.example.widget.** { *; }
-keep class androidx.activity.OnBackPressedCallback { *; }
-keep class com.example.util.WeatherBackgroundJobService { *; }
-keep class com.example.util.AppUpdateBackgroundJobService { *; }
-keep class com.example.util.WeatherAlarmReceiver { *; }
-keep class * extends com.squareup.moshi.JsonAdapter {
    public <init>(com.squareup.moshi.Moshi);
    public <init>(com.squareup.moshi.Moshi, java.lang.reflect.Type[]);
}
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# Strip debug Log.v/d/i calls in minified release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Compact DEX package tables and enable aggressive method inlining for minimal APK size
-allowaccessmodification
-repackageclasses ''

