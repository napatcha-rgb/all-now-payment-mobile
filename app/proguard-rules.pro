# Kotlin serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keep,includedescriptorclasses class com.allnow.payments.**$$serializer { *; }
-keepclassmembers class com.allnow.payments.** {
    *** Companion;
}
-keepclasseswithmembers class com.allnow.payments.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp/Retrofit
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
