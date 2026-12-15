# Keep Media3 session service discoverable
-keep class com.ownwave.app.playback.PlaybackService { *; }
-keep class com.ownwave.app.widget.** { *; }
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
