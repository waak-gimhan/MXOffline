# Keep annotations & Room/Hilt metadata
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-dontwarn java.lang.instrument.*

# Retrofit + OkHttp
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn javax.annotation.**

# kotlinx.serialization
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.mxoffline.player.core.network.**$$serializer { *; }
-keepclassmembers class com.mxoffline.player.core.network.** {
    *** Companion;
}
-keepclasseswithmembers class com.mxoffline.player.core.network.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# NextLib FFmpeg Media3 Extension
-keep class io.github.anilbeesetti.nextlib.** { *; }
