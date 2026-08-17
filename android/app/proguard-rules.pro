# OkHttp ships with these platform-specific references that are absent on
# Android; without these rules R8 warns about missing classes.
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
