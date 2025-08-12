-keepattributes *Annotation*
-keepattributes Signature
-keep class **.R
-dontwarn java.lang.invoke.StringConcatFactory

-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** {
  *;
}