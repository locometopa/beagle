# Beagle: el código propio se conserva tal cual (nombres incluidos) por seguridad; R8 optimiza el resto.
-keep class es.locometopa.beagle.** { *; }
-keepattributes SourceFile,LineNumberTable,*Annotation*
-dontwarn org.slf4j.**
-dontwarn javax.annotation.**
