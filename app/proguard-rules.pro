# kotlinx.serialization: keep generated serializers and companion accessors.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class sh.instabox.app.data.** {
    *** Companion;
}
-keepclasseswithmembers class sh.instabox.app.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class dev.agentsanywhere.v3.core.** {
    *** Companion;
}
-keepclasseswithmembers class dev.agentsanywhere.v3.core.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class io.github.t4wefan.meshcall.** {
    *** Companion;
}
-keepclasseswithmembers class io.github.t4wefan.meshcall.** {
    kotlinx.serialization.KSerializer serializer(...);
}
