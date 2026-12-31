# CloudPool Release ProGuard / R8 Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.ksm.cloudpool.**$$serializer { *; }
-keepclassmembers class com.ksm.cloudpool.** {
    *** Companion;
}
-keepclasseswithmembers class com.ksm.cloudpool.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Navigation Compose @Serializable routes
-keep @kotlinx.serialization.Serializable class com.ksm.cloudpool.navigation.** { *; }

# Room Database
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class com.ksm.cloudpool.** { *; }
-keep @androidx.room.Dao interface com.ksm.cloudpool.** { *; }
-dontwarn androidx.room.paging.**

# Google Play Services Auth / Identity
-keep class com.google.android.gms.auth.** { *; }
-keep class com.google.android.gms.common.** { *; }
-dontwarn com.google.android.gms.**

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Coroutines
-dontwarn kotlinx.coroutines.**

# Biometric / Glance / WorkManager
-keep class androidx.biometric.** { *; }
-keep class androidx.glance.** { *; }
-keep class com.ksm.cloudpool.widget.** { *; }
-keep class com.ksm.cloudpool.data.worker.** { *; }

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
