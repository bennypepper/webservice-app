# Keep Retrofit / Gson DTO models
-keep class io.github.bennypepper.webserviceapp.data.remote.** { *; }
-keep class io.github.bennypepper.webserviceapp.data.model.** { *; }
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# OkHttp / Retrofit standard rules
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
