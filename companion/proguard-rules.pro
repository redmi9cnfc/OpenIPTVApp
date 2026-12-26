# Keep all Companion classes and public constructors for Android Auto Reflection instantiation
-keep class com.kraftplay.openiptv.companion.** { *; }
-keepclassmembers class com.kraftplay.openiptv.companion.** {
    public <init>();
    public <init>(...);
    *;
}

# Keep AIDL interfaces and DTOs
-keep class com.kraftplay.openiptv.auto.** { *; }
-keep interface com.kraftplay.openiptv.auto.** { *; }
-keepclassmembers class com.kraftplay.openiptv.auto.** { *; }

# Keep Google Android Auto SDK classes
-keep class com.google.android.apps.auto.sdk.** { *; }
-keep interface com.google.android.apps.auto.sdk.** { *; }
-keepclassmembers class com.google.android.apps.auto.sdk.** { *; }

-keep class com.google.android.gms.car.** { *; }
-keep interface com.google.android.gms.car.** { *; }
-keepclassmembers class com.google.android.gms.car.** { *; }

# Keep androidx.car.app classes
-keep class androidx.car.app.** { *; }
-keep interface androidx.car.app.** { *; }
-keepclassmembers class androidx.car.app.** { *; }
