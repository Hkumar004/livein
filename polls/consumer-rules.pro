-keepattributes Signature
-keepattributes *Annotation*



# Keep your model classes with the fields
-keep class com.livein.tenant.polls.data.model.** { *; }

-keepattributes *Annotation*
-keepattributes Signature
-keep class **.R
-dontwarn java.lang.invoke.StringConcatFactory