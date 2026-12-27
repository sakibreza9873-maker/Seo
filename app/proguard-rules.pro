# ==============================================================================
# SKRIPZO / Minesaf AI (com.minesaf.in) ProGuard / R8 Keep Rules
# Ensures safe shrinking without stripping reflection, JNI, WebView JS bridges,
# Firebase/Firestore/Auth/AppCheck, Razorpay Checkout, or the 3-Engine Transcript Engine.
# ==============================================================================

-keepattributes *Annotation*,JavascriptInterface,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,RuntimeVisibleTypeAnnotations,AnnotationDefault,InnerClasses,EnclosingMethod,Signature,Exceptions
-keepattributes SourceFile,LineNumberTable
-optimizations !method/inlining/*
-dontobfuscate
-dontoptimize
-dontwarn **

# ------------------------------------------------------------------------------
# 1. Application Core, Kotlin Metadata, Coroutines & @Keep Annotations
# ------------------------------------------------------------------------------
-keep class kotlin.Metadata { *; }
-keep class kotlinx.coroutines.android.AndroidDispatcherFactory { *; }
-keep class kotlinx.coroutines.android.AndroidExceptionPreHandler { *; }

-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

-keep class com.example.** { *; }
-keepclassmembers class com.example.** { *; }
-keep interface com.example.** { *; }

# Keep all WebView @JavascriptInterface methods across the app & SDKs
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# ------------------------------------------------------------------------------
# 2. Core 3-Engine YouTube Transcript & Media Extraction Pipeline
#    (YouTubeTranscriptExtractor, YouTubeWebViewTranscriptFallback, ServerAiApiService,
#     MinesafAiRepository, OkHttp/Okio, AndroidX WebKit, XML/JSON parsers)
# ------------------------------------------------------------------------------
-keep class com.example.core.YouTubeTranscriptExtractor { *; }
-keep class com.example.core.YouTubeTranscriptExtractor$* { *; }
-keep class com.example.core.YouTubeWebViewTranscriptFallback { *; }
-keep class com.example.core.YouTubeWebViewTranscriptFallback$* { *; }
-keepclassmembers class com.example.core.YouTubeWebViewTranscriptFallback$* {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.example.core.YouTubeLinkValidation { *; }
-keep class com.example.core.YouTubeCaptionTrack { *; }
-keep class com.example.core.YouTubeTranscriptSegment { *; }
-keep class com.example.core.YouTubeTranscriptBundle { *; }
-keep class com.example.core.OnDeviceVideoTranscriber { *; }
-keep class com.example.core.OnDeviceVideoTranscriber$* { *; }
-keep class com.example.data.ai.** { *; }
-keep class com.example.data.remote.ServerAiApiService { *; }
-keep class com.example.data.remote.ServerAiApiService$* { *; }

-keep class androidx.webkit.** { *; }
-keepclassmembers class androidx.webkit.** { *; }
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase
-keep class okhttp3.** { *; }
-keepclassmembers class okhttp3.** { *; }
-keep class okio.** { *; }
-keepclassmembers class okio.** { *; }

# ------------------------------------------------------------------------------
# 3. Official Razorpay Android Standard Checkout SDK (com.razorpay:checkout:1.6.41)
# ------------------------------------------------------------------------------
-keep class com.razorpay.** { *; }
-keepclassmembers class com.razorpay.** { *; }
-keep class com.razorpay.**.R$* { *; }
-dontwarn com.razorpay.**

-keepclasseswithmembers class * {
    public void onPayment*(...);
}
-keepclasseswithmembers class * {
    public void onPaymentSuccess(java.lang.String);
}
-keepclasseswithmembers class * {
    public void onPaymentSuccess(java.lang.String, com.razorpay.PaymentData);
}
-keepclasseswithmembers class * {
    public void onPaymentError(int, java.lang.String);
}
-keepclasseswithmembers class * {
    public void onPaymentError(int, java.lang.String, com.razorpay.PaymentData);
}
-keepclasseswithmembers class * {
    public void onExternalWalletSelected(java.lang.String, com.razorpay.PaymentData);
}

-keep class * implements com.razorpay.PaymentResultListener { *; }
-keep class * implements com.razorpay.PaymentResultWithDataListener { *; }
-keep class * implements com.razorpay.ExternalWalletListener { *; }

# ------------------------------------------------------------------------------
# 4. Firebase (Auth, Firestore, App Check, ReCAPTCHA, Protobuf, gRPC, Gson, Tink)
#    & Firestore POJO / Reflection Models
# ------------------------------------------------------------------------------
-keep class com.example.data.model.** { *; }
-keepclassmembers class com.example.data.model.** { *; }

-keep class com.google.firebase.** { *; }
-keepclassmembers class com.google.firebase.** { *; }
-keep class com.google.firestore.** { *; }
-keepclassmembers class com.google.firestore.** { *; }
-keep class com.google.protobuf.** { *; }
-keepclassmembers class com.google.protobuf.** { *; }
-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite { *; }
-keep class com.google.api.** { *; }
-keep class com.google.rpc.** { *; }
-keep class com.google.type.** { *; }
-keep class io.grpc.** { *; }
-keepclassmembers class io.grpc.** { *; }
-keep class com.google.gson.** { *; }
-keepclassmembers class com.google.gson.** { *; }
-keep class com.google.crypto.tink.** { *; }
-keepclassmembers class com.google.crypto.tink.** { *; }
-keep class com.google.android.recaptcha.** { *; }
-keepclassmembers class com.google.android.recaptcha.** { *; }
-keep class com.google.android.gms.** { *; }
-keepclassmembers class com.google.android.gms.** { *; }
-keep class com.google.android.play.** { *; }
-keepclassmembers class com.google.android.play.** { *; }

# ------------------------------------------------------------------------------
# 5. Jetpack Credential Manager, Google Identity Services & DataStore Protobuf
# ------------------------------------------------------------------------------
-keep class androidx.credentials.** { *; }
-keepclassmembers class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keepclassmembers class com.google.android.libraries.identity.googleid.** { *; }

-keep class androidx.datastore.** { *; }
-keepclassmembers class androidx.datastore.** { *; }
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite { *; }

# ------------------------------------------------------------------------------
# 6. AndroidX Startup, Lifecycle, WorkManager, Emoji2, ProfileInstaller & Coil
# ------------------------------------------------------------------------------
-keep class androidx.startup.** { *; }
-keepclassmembers class androidx.startup.** { *; }
-keep class androidx.lifecycle.** { *; }
-keepclassmembers class androidx.lifecycle.** { *; }
-keep class androidx.work.** { *; }
-keepclassmembers class androidx.work.** { *; }
-keep class androidx.profileinstaller.** { *; }
-keepclassmembers class androidx.profileinstaller.** { *; }
-keep class androidx.emoji2.** { *; }
-keepclassmembers class androidx.emoji2.** { *; }
-keep class coil.** { *; }
-keepclassmembers class coil.** { *; }

# ------------------------------------------------------------------------------
# 7. Upload Reminder Receiver, Security Guard & Pro Channel Review Models
# ------------------------------------------------------------------------------
-keep class com.example.core.UploadReminderReceiver { *; }
-keep class com.example.core.AppIntegrityGuard { *; }
-keep class com.example.core.PlayIntegrityVerifier { *; }
-keep class com.example.core.AdGateManager { *; }
-keep class com.example.core.ToolConfigManager { *; }
-keep class com.example.data.model.ChannelReview* { *; }
-keep class com.example.data.model.RefundRequest { *; }
-keep class com.example.data.model.SocialProfileLink { *; }

