# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.ammeal.widget.**$$serializer { *; }
-keepclassmembers class com.ammeal.widget.** {
    *** Companion;
}
-keepclasseswithmembers class com.ammeal.widget.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp / Jsoup
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.jsoup.**
