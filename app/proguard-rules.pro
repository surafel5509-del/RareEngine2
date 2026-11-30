# Unity Mobile — Android app release rules.
-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*

# Engine entry points reached through explicit intents / framework reflection only.
-keep class com.unitymobile.app.** { *; }
-keep class com.unitymobile.engine.** { *; }

# Vendored Box2D (org.jbox2d) — pure code, no reflection, but keep symbols for crash readability.
-keep class org.jbox2d.** { *; }
-dontwarn org.jbox2d.**
