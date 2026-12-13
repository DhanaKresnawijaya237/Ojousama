# Keep Kotlinx Serialization generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.ojousama.ittgtb.**$$serializer { *; }
-keepclassmembers class com.ojousama.ittgtb.** {
    *** Companion;
}
-keepclasseswithmembers class com.ojousama.ittgtb.** {
    kotlinx.serialization.KSerializer serializer(...);
}
