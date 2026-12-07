# Keep Retrofit, Moshi generated adapters, Room entities, and AppWidget providers intact when shrinking
-keep class com.example.network.** { *; }
-keep class com.example.data.** { *; }
-keep class com.example.widget.** { *; }
-keep class com.example.util.WeatherBackgroundJobService { *; }
-keep class com.example.util.WeatherAlarmReceiver { *; }
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
