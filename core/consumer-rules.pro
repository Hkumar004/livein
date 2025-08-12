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
