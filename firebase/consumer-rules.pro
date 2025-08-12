-keepattributes *Annotation*
-keepattributes Signature
-keep class **.R
-dontwarn java.lang.invoke.StringConcatFactory

-keep class com.livein.tenant.firebase.utils.FirebaseModule { *; }
-keep class com.livein.tenant.firebase.auth.FirebaseAuthManager { *; }
-keep class com.livein.tenant.firebase.database.FirebaseDatabaseManager { *; }
-keep class com.livein.tenant.firebase.storage.FirebaseStorageManager { *; }
