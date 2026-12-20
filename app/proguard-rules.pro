# kotlinx.serialization: keep generated serializers and companion accessors.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class sh.instabox.app.data.** {
    *** Companion;
}
-keepclasseswithmembers class sh.instabox.app.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
