# LockItAll release shrink rules.
# Keep Firebase and ML Kit entry points that load classes by name (sign-in, Google services,
# on-device image labeling and pose detection). These libraries are not fully checked by
# R8 consumer rules alone on every version, so keep them whole.
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.odml.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**
-dontwarn com.google.mlkit.**

# Kotlin coroutines / serialization names used by Firebase callbacks.
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*,SourceFile,LineNumberTable
