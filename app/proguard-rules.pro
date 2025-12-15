# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile


-keepattributes Signature
-keepattributes *Annotation*



# Keep your model classes with the fields
-keep class com.livein.tenant.models.** { *; }


-keepattributes *Annotation*
-keepattributes Signature
-keep class **.R
-dontwarn java.lang.invoke.StringConcatFactory

# Please add these rules to your existing keep rules in order to suppress warnings.
# This is generated automatically by the Android Gradle plugin.
-dontwarn com.livein.tenant.account.ui.fragments.AccountApprovalFragment
-dontwarn com.livein.tenant.account.ui.fragments.AccountSetupFragment
-dontwarn com.livein.tenant.account.ui.fragments.AccountUpdateFragment
-dontwarn com.livein.tenant.services.ui.fragments.PayBillsFragment
-dontwarn com.livein.tenant.bookings.ui.fragments.BookedFacilitiesFragment
-dontwarn com.livein.tenant.core.navigation.AppNavigator$DefaultImpls
-dontwarn com.livein.tenant.core.navigation.AppNavigator
-dontwarn com.livein.tenant.core.navigation.Destination$AttendingEventsFragment
-dontwarn com.livein.tenant.core.navigation.Destination$BillsFragment
-dontwarn com.livein.tenant.core.navigation.Destination$BookedFacilitiesFragment
-dontwarn com.livein.tenant.core.navigation.Destination$BookingsFragment
-dontwarn com.livein.tenant.core.navigation.Destination$EventSearchResult
-dontwarn com.livein.tenant.core.navigation.Destination$EventsFragment
-dontwarn com.livein.tenant.core.navigation.Destination$HomeFragment
-dontwarn com.livein.tenant.core.navigation.Destination$LoginFragment
-dontwarn com.livein.tenant.core.navigation.Destination$NotificationsFragment
-dontwarn com.livein.tenant.core.navigation.Destination$PollsFragment
-dontwarn com.livein.tenant.core.navigation.Destination$SettingsFragment
-dontwarn com.livein.tenant.core.navigation.Destination$VisitorsFragment
-dontwarn com.livein.tenant.core.navigation.Destination
-dontwarn com.livein.tenant.core.utils.SharedPrefManager
-dontwarn com.livein.tenant.events.ui.fragments.AttendingEventsFragment
-dontwarn com.livein.tenant.events.ui.fragments.EventDetailsFragment
-dontwarn com.livein.tenant.events.ui.fragments.EventSearchResult
-dontwarn com.livein.tenant.firebase.utils.FirebaseModule
-dontwarn com.livein.tenant.onboarding.ui.fragments.LoginFragment
-dontwarn com.livein.tenant.onboarding.ui.fragments.RegisterFragment

# Keep Application class and MainActivity
-keep class com.livein.tenant.App { *; }
-keep class com.livein.tenant.ui.main.MainActivity { *; }

# Keep all classes in the main package
-keep class com.livein.tenant.** { *; }
-keepclassmembers class * {
    public static ** newInstance(...);
}
-keep class com.livein.tenant.**.*Fragment { *; }


# Please add these rules to your existing keep rules in order to suppress warnings.
# This is generated automatically by the Android Gradle plugin.
-dontwarn com.livein.tenant.account.ui.fragments.AccountApprovalFragment$Companion
-dontwarn com.livein.tenant.account.ui.fragments.AccountSetupFragment$Companion
-dontwarn com.livein.tenant.account.ui.fragments.AccountUpdateFragment$Companion
-dontwarn com.livein.tenant.services.ui.fragments.BillsFragment$Companion
-dontwarn com.livein.tenant.services.ui.fragments.BillsFragment
-dontwarn com.livein.tenant.services.ui.fragments.PayBillsFragment$Companion
-dontwarn com.livein.tenant.bookings.ui.fragments.BookedFacilitiesFragment$Companion
-dontwarn com.livein.tenant.bookings.ui.fragments.BookingsFragment$Companion
-dontwarn com.livein.tenant.bookings.ui.fragments.BookingsFragment
-dontwarn com.livein.tenant.events.ui.fragments.AttendingEventsFragment$Companion
-dontwarn com.livein.tenant.events.ui.fragments.EventDetailsFragment$Companion
-dontwarn com.livein.tenant.events.ui.fragments.EventSearchResult$Companion
-dontwarn com.livein.tenant.events.ui.fragments.EventsFragment$Companion
-dontwarn com.livein.tenant.events.ui.fragments.EventsFragment
-dontwarn com.livein.tenant.home.ui.fragments.HomeFragment$Companion
-dontwarn com.livein.tenant.home.ui.fragments.HomeFragment
-dontwarn com.livein.tenant.onboarding.ui.fragments.LoginFragment$Companion
-dontwarn com.livein.tenant.onboarding.ui.fragments.RegisterFragment$Companion
-dontwarn com.livein.tenant.polls.ui.fragments.PollsFragment$Companion
-dontwarn com.livein.tenant.polls.ui.fragments.PollsFragment
-dontwarn com.livein.tenant.shops.ui.fragments.ExploreShopsFragment$Companion
-keep class com.livein.tenant.shops.ui.fragments.ExploreShopsFragment { *; }
-keep class com.livein.tenant.shops.ui.fragments.ExploreShopsFragment$Companion { *; }

# Keep all databinding classes to prevent multi-dex issues
-keep class com.livein.tenant.**.databinding.** { *; }
-keep class com.livein.tenant.shops.databinding.** { *; }
-dontwarn com.livein.tenant.shops.databinding.**

# CRITICAL: Keep specific binding classes in primary dex to prevent NoClassDefFoundError
-keep class com.livein.tenant.shops.databinding.FragmentExploreShopsBinding { *; }
-keepclassmembers class com.livein.tenant.shops.databinding.FragmentExploreShopsBinding { *; }

# Keep all fragments, especially navigation fragments, to prevent multi-dex issues
-keep class com.livein.tenant.onboarding.ui.fragments.** { *; }
-keep class com.livein.tenant.account.ui.fragments.** { *; }
-keep class com.livein.tenant.home.ui.fragments.** { *; }
-keep class com.livein.tenant.community.ui.fragments.** { *; }
-keep class com.livein.tenant.bookings.ui.fragments.** { *; }
-keep class com.livein.tenant.polls.ui.fragments.** { *; }
-keep class com.livein.tenant.services.ui.fragments.** { *; }
-keep class com.livein.tenant.shops.ui.fragments.** { *; }
-keep class com.livein.tenant.events.ui.fragments.** { *; }

# CRITICAL: Keep fragment classes that are navigation start destinations or commonly used
-keep class com.livein.tenant.shops.ui.fragments.ExploreShopsFragment { *; }
-keep class com.livein.tenant.onboarding.ui.fragments.LoginFragment { *; }
-keep class com.livein.tenant.onboarding.ui.fragments.RegisterFragment { *; }
-keep class com.livein.tenant.LocalShopsFragment { *; }
-keep class com.livein.tenant.CityShopsFragment { *; }

-keep class com.livein.tenant.core.navigation.AppNavigator { *; }
-keep class com.livein.tenant.core.navigation.Destination { *; }
-keep class com.livein.tenant.core.navigation.Destination$* { *; }

-keep class com.livein.tenant.core.utils.SharedPrefManager { *; }

-keepclassmembers class * {
    public static ** newInstance(...);
}

-keep interface com.livein.tenant.core.navigation.AppNavigator
-keepclassmembers class com.livein.tenant.core.navigation.AppNavigator$* { *; }

# Prevent obfuscation and removal of the Destination sealed class and its objects
-keep class com.livein.tenant.core.navigation.Destination { *; }
-keep class com.livein.tenant.core.navigation.Destination$* { *; }

# Prevent obfuscation of AppNavigator interface and its implementing classes
-keep interface com.livein.tenant.core.navigation.AppNavigator { *; }
-keep class * implements com.livein.tenant.core.navigation.AppNavigator { *; }

# If you're using specific fragment classes in the navigation, keep them from being obfuscated
-keep class com.livein.tenant.*Fragment { *; }

# If you're using shared elements with custom transition names, keep those methods as well
-keep class com.livein.tenant.* { *; }

-keep class androidx.fragment.app.FragmentTransaction { *; }
-keep class androidx.fragment.app.FragmentManager { *; }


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

-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** {
  *;
}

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
-keepclassmembers enum * { *; }
-keep class com.olivelib.** {*;}
-keep class com.olive.** {*;}
-keep class org.apache.xml.security.** {*;}
-keep interface org.apache.xml.security.** {*;}
-keep class org.npci.** {*;}
-keep interface org.npci.** {*;}
-keep class retrofit2.** { *; }
-keep class okhttp3.** { *; }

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
-keep interface com.livein.tenant.bookings.ui.activities.RazorpayApiService { *; }
-keep interface com.livein.tenant.services.ui.activities.RazorpayApiService { *; }

# Keep method return types in Retrofit interfaces
-keepclasseswithmembers,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}

# Keep generic signatures and return types
-keepattributes Signature, Exceptions




