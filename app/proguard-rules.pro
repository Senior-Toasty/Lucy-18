# Keep UniFFI / JNA classes required by native Rust bindings
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keepclassmembers class * extends com.sun.jna.Structure {
    public *;
    protected *;
}
-keepclassmembers class * extends com.sun.jna.Callback { *; }
-keep class uniffi.lucy_core.** { *; }
-dontwarn com.sun.jna.**
-dontwarn java.awt.**

# Keep kotlinx.serialization generated serializers and runtime attributes
-keepattributes *Annotation*,InnerClasses,EnclosingMethod,Signature
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.lucy.app.data.backup.** { *; }
-keep,includedescriptorclasses class com.lucy.app.data.cloud.** { *; }
-keep,includedescriptorclasses class com.lucy.app.data.backup.**$$serializer { *; }
-keep,includedescriptorclasses class com.lucy.app.data.cloud.**$$serializer { *; }
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Room database, entities, and generated DAO implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase {
    *;
}
-keepnames class com.lucy.app.data.local.**

# Keep WorkManager CoroutineWorker constructors instantiated via reflection
-keepnames class * extends androidx.work.ListenableWorker
-keepclassmembers class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep Hilt entry points and navigation routes
-keep @dagger.hilt.android.AndroidEntryPoint class * { *; }
-keep @dagger.hilt.EntryPoint interface * { *; }
-keep class com.lucy.app.ui.navigation.** { *; }

# Keep Firebase Auth / Firestore / Credential Manager classes cleanly
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**

# Preserve readable line numbers without exposing original source filenames
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute Lucy

# Strip verbose/debug/info Android Log calls in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
