# Keep TDLib native JNI entry points, DTOs, and reflection bridge intact in consuming apps.
-keep class org.drinkless.tdlib.** { *; }
-keep class dev.g000sha256.tdl.** { *; }
-keep class com.example.core.tdlib.jni.** { *; }
