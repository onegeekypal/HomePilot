# HomePurser release R8 rules.
#
# kotlinx-serialization, Ktor, Koin, Coil and AndroidX ship consumer rules, so keep this file to
# what they do not cover. Smoke-test a release build (sign-in, dashboard, agenda) after changing it.

# Keep line numbers for readable release stack traces, but hide the original source file names.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# @Serializable models are reached through generated serializers (kept by the library rules);
# also keep their companion serializer() accessors for classes looked up by type.
-keepclassmembers @kotlinx.serialization.Serializable class pl.onegeekypal.homepurser.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}

# Optional dependencies referenced by Ktor and Tink (via KVault) that are not on the classpath.
-dontwarn org.slf4j.**
-dontwarn java.lang.management.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
