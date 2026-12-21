# OpenWeibo R8 / ProGuard rules

# Preserve annotations, inner classes, and generic signatures required by kotlinx.serialization
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt

# kotlinx.serialization runtime & generated serializers
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.openweibo.app.**$$serializer { *; }
-keepclasseswithmembers @kotlinx.serialization.Serializable class com.openweibo.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.openweibo.app.**$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}

# Coil 3 ServiceLoader targets (coil-network-okhttp & coil-gif do not ship consumer proguard.txt)
-keep class * implements coil3.util.FetcherServiceLoaderTarget { <init>(); }
-keep class * implements coil3.util.DecoderServiceLoaderTarget { <init>(); }

# Strip verbose/debug/info logs from release DEX (retain Log.w / Log.e for diagnostics)
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# OkHttp / Okio optional platform integrations
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Jsoup optional Re2j dependency
-dontwarn com.google.re2j.**
