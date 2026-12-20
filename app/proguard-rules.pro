# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Preserve source file and line numbers for readable crash stack traces.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep BuildConfig fields referenced dynamically.
-keepclassmembers class com.example.BuildConfig { *; }

# Keep domain models & Compose immutable state classes cleanly.
-keep class com.example.domain.model.** { *; }

# Room database entities, DAOs, and generated *_Impl classes.
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class **_Impl { *; }
-dontwarn androidx.room.paging.**

# Coil & VideoFrameDecoder reflection safety.
-keep class coil.** { *; }
-keep interface coil.** { *; }
-keep class coil.decode.VideoFrameDecoder** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**

# Haze backdrop blur library (safe reflection/API checks).
-keep class dev.chrisbanes.haze.** { *; }
-dontwarn dev.chrisbanes.haze.**

# AndroidX DataStore Preferences & Protobuf lite.
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
-dontwarn androidx.datastore.**

# Kotlin Coroutines internal service loaders & volatile fields.
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# AndroidX Navigation & Palette.
-keep class androidx.navigation.** { *; }
-keep class androidx.palette.** { *; }

# Coil GIF & ImageDecoder reflection safety.
-keep class coil.decode.GifDecoder** { *; }
-keep class coil.decode.ImageDecoderDecoder** { *; }

# AndroidX ExifInterface & BiometricPrompt reflection safety.
-keep class androidx.exifinterface.** { *; }
-keep class androidx.biometric.** { *; }
-dontwarn androidx.biometric.**

# Keep custom View/Compose helper enums.
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
