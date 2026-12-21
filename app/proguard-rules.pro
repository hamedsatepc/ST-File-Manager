# Minification is disabled for this first release.

# LiteRT-LM uses JNI entry points from its native runtime.
-keep class com.google.ai.edge.litertlm.** { *; }
-dontwarn com.google.ai.edge.litertlm.**
