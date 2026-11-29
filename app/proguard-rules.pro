# Keep rules for Arrow Blast + Unity Ads SDK 4.x + Coroutines + DataStore

# Unity Ads SDK 4.x keep rules
-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class com.unity3d.ads.** { *; }
-keep class com.unity3d.services.** { *; }
-keep class com.unity3d.scar.** { *; }
-dontwarn com.unity3d.**
-dontwarn com.unity3d.services.**
-dontwarn com.unity3d.ads.**
-dontwarn com.unity3d.scar.**

# Google Play Services Ads identifier used by Unity Ads
-keep class com.google.android.gms.ads.identifier.** { *; }
-dontwarn com.google.android.gms.ads.identifier.**

# Android WebView JavaScript interfaces used by Unity Ads
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface
-keepclassmembers class com.unity3d.services.core.webview.bridge.Invocation {
    <methods>;
}

# Kotlin & Coroutines
-keepclassmembers class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**

# DataStore
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite { *; }
