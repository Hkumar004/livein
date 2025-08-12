-keepattributes Signature
-keepattributes *Annotation*



# Keep your model classes with the fields
-keep class com.livein.tenant.home.data.model.** { *; }
-keepattributes *Annotation*
-keepattributes Signature
-keep class **.R
-dontwarn java.lang.invoke.StringConcatFactory



# Keep Firebase serializable classes
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes EnclosingMethod
-keepattributes InnerClasses

# Firebase Database
-keep class com.google.firebase.** { *; }
-keep class com.firebase.** { *; }
-keep class org.apache.** { *; }
-keepnames class com.fasterxml.jackson.** { *; }
-keepnames class javax.servlet.** { *; }
-keepnames class org.ietf.jgss.** { *; }
-dontwarn org.apache.**
-dontwarn org.w3c.dom.**

# Models - keep all your data model classes
-keep class com.livein.tenant.**.data.models.** { *; }
-keep class com.livein.tenant.**.domain.models.** { *; }
-keep class com.livein.tenant.services.ui.activities.** { *; }
-keep class com.livein.tenant.bookings.** { *; }
-keep class com.livein.tenant.community.** { *; }
-keep class com.livein.tenant.facilities.** { *; }

# Keep Razorpay classes as mentioned earlier
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface
-keepattributes *Annotation*
-dontwarn com.razorpay.**
-keep class com.razorpay.** {*;}
-optimizations !method/inlining/*
-keepclasseswithmembers class * {
    public void onPayment*(...);
}

# GSON specific rules
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn sun.misc.**
-keep class com.google.gson.** { *; }

