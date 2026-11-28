# Minesaf AI (com.minesaf.in) ProGuard / R8 Keep Rules

-keepattributes *Annotation*
-keepattributes SourceFile,LineNumberTable

# --- Official Razorpay Android Standard Checkout SDK (com.razorpay:checkout:1.6.41) ---
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

-keep class com.razorpay.** { *; }
-keepclassmembers class com.razorpay.** { *; }
-dontwarn com.razorpay.**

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

-optimizations !method/inlining/*
