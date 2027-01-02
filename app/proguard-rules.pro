# Room
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>(...);
}
-keep class * extends androidx.room.RoomDatabase
-keep class androidx.room.RoomDatabase

# Kotlin Serialization
-keepattributes *Annotation*, EnclosingMethod, Signature
-keepclassmembers class ** {
    *** Companion;
    *** $serializer;
}

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }

# Coil
-keep class coil.** { *; }

# OkHttp
-keepattributes Signature
-keepattributes *Annotation*
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-dontwarn okhttp3.**

# Compose & App UI
-keep class androidx.compose.animation.** { *; }
-keep class androidx.compose.runtime.** { *; }
-keep class com.kraftplay.openiptv.ui.** { *; }
-keep class com.kraftplay.openiptv.viewmodel.** { *; }

# General
-keep class com.kraftplay.openiptv.model.** { *; }

# LSPosed / Xposed Module
-keep class com.kraftplay.openiptv.lsposed.** { *; }
-keepclassmembers class com.kraftplay.openiptv.lsposed.** { *; }
-keep class de.robv.android.xposed.** { *; }

# Android Auto SDK (aauto.aar & Google Play Services Car)
-keep class com.google.android.apps.auto.sdk.** { *; }
-keep interface com.google.android.apps.auto.sdk.** { *; }
-keepclassmembers class com.google.android.apps.auto.sdk.** { *; }

-keep class com.google.android.gms.car.** { *; }
-keep interface com.google.android.gms.car.** { *; }
-keepclassmembers class com.google.android.gms.car.** { *; }

# Android Auto & Services
-keep class com.kraftplay.openiptv.auto.** { *; }
-keepclassmembers class com.kraftplay.openiptv.auto.** { *; }

-keep class com.kraftplay.openiptv.service.** { *; }
-keepclassmembers class com.kraftplay.openiptv.service.** { *; }

# Shizuku (OpenSmart)
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
