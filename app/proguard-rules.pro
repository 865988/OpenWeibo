# OpenWeibo R8 / ProGuard rules

# Preserve Kotlin metadata & kotlinx.serialization serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.openweibo.app.**$$serializer { *; }
-keepclassmembers class com.openweibo.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.openweibo.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp optional platform integrations
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Jsoup optional Re2j dependency
-dontwarn com.google.re2j.**
