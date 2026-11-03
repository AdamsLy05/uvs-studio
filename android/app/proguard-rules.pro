# kotlinx.serialization 自带规则；Room 生成的实现类无需额外保留
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.myai.uvs.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.myai.uvs.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
