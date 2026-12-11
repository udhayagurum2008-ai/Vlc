# ClearPlay Release R8 / ProGuard Rules

# Preserve line numbers for clean crash diagnostics
-keepattributes SourceFile,LineNumberTable

# Media3 ExoPlayer, Transformer, Effects, and MediaSession
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Custom ClearPlay OpenGL ES Shaders & Audio Processor
-keep class com.example.player.enhance.** { *; }
-keep class com.example.player.audio.** { *; }
-keep class com.example.player.export.** { *; }

# Room entities, DAOs, and generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Kotlin Coroutines & Flow
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# DataStore Preferences
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
