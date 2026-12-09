# Release is shrunk and optimized by R8 (isMinifyEnabled + isShrinkResources).
# The app uses no reflection of its own; Media3, OkHttp, Coil, DataStore and Compose ship
# their own consumer rules. Add a -keep here only for something R8 provably breaks.

# OkHttp optional platform integrations that are not on the classpath.
-dontwarn org.bouncycastle.jsse.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
