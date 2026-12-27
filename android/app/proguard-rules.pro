# قواعد ProGuard: لا شيء خاصاً حالياً. مكتبة vosk تحتاج الإبقاء على أصناف JNI.
-keep class org.vosk.** { *; }
-dontwarn org.vosk.**
