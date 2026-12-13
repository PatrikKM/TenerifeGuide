-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class cz.tenerife.guide.core.data.treks.dto.**$$serializer { *; }
-keepclassmembers class cz.tenerife.guide.core.data.treks.dto.** {
    *** Companion;
}
-keepclasseswithmembers class cz.tenerife.guide.core.data.treks.dto.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class cz.tenerife.guide.core.data.preferences.**$$serializer { *; }
-keepclassmembers class cz.tenerife.guide.core.data.preferences.** {
    *** Companion;
}
-keepclasseswithmembers class cz.tenerife.guide.core.data.preferences.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keepclassmembers class cz.tenerife.guide.core.navigation.** {
    *;
}
