# MusicDAW ProGuard Rules

# Keep Hilt generated classes
-keep class dagger.hilt.** { *; }
-keep class com.musicdaw.**_HiltComponents.* { *; }

# Keep Room entities and DAOs
-keep class com.musicdaw.data.entity.** { *; }
-keep class com.musicdaw.data.entity.*Dao { *; }

# Keep serialization
-keep class kotlinx.serialization.** { *; }
-keep class com.musicdaw.domain.model.** { *; }

# Keep JNI native methods
-keep class com.musicdaw.audio.AudioEngine {
    native <methods>;
    public *;
}

# Keep Oboe
-keep class com.google.oboe.** { *; }

# Keep Kotlinx.coroutines
-keep class kotlinx.coroutines.** { *; }

# Keep Kotlinx.serialization
-keep class kotlinx.serialization.** { *; }

# Keep Hilt/ViewModel
-keep class androidx.lifecycle.ViewModel { *; }
-keep class androidx.hilt.** { *; }

# Keep Compose
-keep class androidx.compose.** { *; }

# Keep Material3
-keep class androidx.compose.material3.** { *; }

# Remove logging in release
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
}