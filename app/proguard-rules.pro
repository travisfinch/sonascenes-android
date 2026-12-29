# Keep SonaScenes domain enums/models and service/activity entry points intact under R8
-keep class com.soundscapes.app.model.** { *; }
-keep class com.soundscapes.app.MainActivity { *; }
-keep class com.soundscapes.app.audio.SoundscapePlaybackService { *; }

# Keep AndroidX MediaSession / MediaStyle reflection hooks
-keep class androidx.media.app.NotificationCompat$MediaStyle { *; }
-keep class android.support.v4.media.** { *; }
-dontwarn android.support.v4.media.**
