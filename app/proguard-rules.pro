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

# Keep source and line information for readable crash stack traces.
-keepattributes SourceFile,LineNumberTable

# MediaPipe Tasks uses JNI and reflective task/model infrastructure.
-keep class com.google.mediapipe.** { *; }
-keepclasseswithmembers,includedescriptorclasses class * {
    native <methods>;
}

# Preserve protobuf message and builder APIs used by MediaPipe Tasks.
-keep class com.google.protobuf.** { *; }

# Preserve CameraX providers and implementation classes loaded through services.
-keep class androidx.camera.** { *; }