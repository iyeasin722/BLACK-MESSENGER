# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Preserve readable stack traces while hiding original source file names.
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# Keep TDLib JNI entry points, DTOs, and reflection bridge intact when minification is enabled.
-keep class org.drinkless.tdlib.** { *; }
-keep class dev.g000sha256.tdl.** { *; }
-keep class com.example.core.tdlib.jni.** { *; }

# Keep native WebRTC & NTgCalls C++ JNI bindings and Kotlin VoIP callbacks intact.
-keep class org.webrtc.** { *; }
-keep class io.github.pytgcalls.** { *; }
-keep class org.jni_zero.** { *; }
-keep class J.N { *; }
-keepclassmembers class com.example.voip.** {
    native <methods>;
    public void on*(...);
}

# Keep kotlinx.serialization generated serializers and Companion fields.
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <1>$<2> {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class * implements kotlinx.serialization.KSerializer {
    public static final ** INSTANCE;
}
