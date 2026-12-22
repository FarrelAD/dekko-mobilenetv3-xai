# Keep ONNX Runtime classes and JNI native entry points
-keep class ai.onnxruntime.** { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
