# ---------------------------------------------------------------------------
# PrismPlay — R8 / ProGuard rules for release builds
# ---------------------------------------------------------------------------

# Keep line numbers so release crash reports stay readable.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# --- Kotlin metadata / coroutines -----------------------------------------
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
-dontwarn kotlinx.coroutines.**
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }

# --- kotlinx.serialization -------------------------------------------------
# Generated serializers are looked up reflectively by name.
-keepattributes RuntimeVisibleAnnotations, AnnotationDefault
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class ** {
    public static ** INSTANCE;
}
-keepclassmembers class <1> {
    public static <1> INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.prismplay.player.**$$serializer { *; }
-keepclassmembers class com.prismplay.player.** {
    *** Companion;
}
-keepclasseswithmembers class com.prismplay.player.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# --- Room ------------------------------------------------------------------
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# --- Media3 / ExoPlayer ----------------------------------------------------
-dontwarn androidx.media3.**
-keep class androidx.media3.exoplayer.** { *; }
-keep class androidx.media3.extractor.** { *; }
-keep class androidx.media3.decoder.** { *; }
-keep class androidx.media3.session.** { *; }

# --- OkHttp / Okio ---------------------------------------------------------
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# --- App entry points ------------------------------------------------------
-keep class com.prismplay.player.PrismPlayApplication { *; }
-keep class com.prismplay.player.MainActivity { *; }
-keep class com.prismplay.player.PlaybackService { *; }
