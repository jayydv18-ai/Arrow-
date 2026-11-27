# Keep rules for Arrow Blast + Unity Ads SDK 4.x + Coroutines + DataStore

# Unity Ads SDK keep rules
-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*
-keep class com.unity3d.ads.** { *; }
-keep class com.unity3d.services.** { *; }
-dontwarn com.unity3d.services.**
-dontwarn com.unity3d.ads.**

# Android WebView JavaScript interfaces used by Unity Ads
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Kotlin & Coroutines
-keepclassmembers class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**

# DataStore
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite { *; }
