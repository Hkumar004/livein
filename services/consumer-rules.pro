-keepattributes Signature
-keepattributes *Annotation*



# Keep your model classes with the fields
-keep class com.livein.tenant.services.data.model.** { *; }

-keepattributes *Annotation*
-keepattributes Signature
-keep class **.R
-dontwarn java.lang.invoke.StringConcatFactory


#Razorpay Rules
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
-keepclassmembers,allowobfuscation class * { @com.google.gson.annotations.SerializedName <fields>; }
-keepclassmembers enum * { *; }
-keep class com.olivelib.** {*;}
-keep class com.olive.** {*;}
-keep class org.apache.xml.security.** {*;}
-keep interface org.apache.xml.security.** {*;}
-keep class org.npci.** {*;}
-keep interface org.npci.** {*;}
-keep class retrofit2.** { *; }
-keep class okhttp3.** { *; }


# Keep Retrofit interfaces and their type information
-keep,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}

# Keep generic type information
-keepattributes RuntimeVisibleAnnotations, RuntimeInvisibleAnnotations
-keepattributes RuntimeVisibleParameterAnnotations, RuntimeInvisibleParameterAnnotations
-keepattributes EnclosingMethod


# Keep your API interface
# Change from class to interface
-keep interface com.livein.tenant.services.ui.activities.RazorpayApiService { *; }

# Keep method return types in Retrofit interfaces
-keepclasseswithmembers,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}

# Keep generic signatures and return types
-keepattributes Signature, Exceptions

# Keep all Response objects from Retrofit
-keep class retrofit2.Response { *; }


