# Keep Room entities, DAOs and the generated database implementation.
-keep class com.md3chat.data.local.** { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# Network DTOs are parsed reflectively in tests and via org.json paths.
-keep class com.md3chat.data.remote.dto.** { *; }

# OkHttp / Okio.
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Kotlin / coroutines metadata.
-dontwarn kotlinx.coroutines.**
-dontwarn org.jetbrains.annotations.**

-keepattributes *Annotation*, InnerClasses, Signature, RuntimeVisibleAnnotations
