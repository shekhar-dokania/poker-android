# Ace Kicker Android — Release R8 / ProGuard Rules (SEC-27)

# Preserve source file & line numbers for readable Sentry stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod,Exceptions

# App BuildConfig & Protobuf/Wire models
-keep class com.example.clubpoker.BuildConfig { *; }
-keep class com.example.clubpoker.proto.** { *; }

# Google Protobuf & Square Wire (transitive / optional runtime classes)
-keep class com.google.protobuf.** { *; }
-dontwarn com.google.protobuf.**
-keep class com.squareup.wire.** { *; }
-dontwarn com.squareup.wire.**

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.clubpoker.**$$serializer { *; }
-keepclassmembers class com.example.clubpoker.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.clubpoker.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-dontwarn kotlinx.serialization.**

# OkHttp & Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# Sentry crash & breadcrumb SDK
-keep class io.sentry.** { *; }
-dontwarn io.sentry.**

# Google Play Billing
-keep class com.android.billingclient.api.** { *; }
-dontwarn com.android.billingclient.**

# Firebase Cloud Messaging & Google Play Services
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**

# AndroidX Credential Manager & Google Identity
-keep class androidx.credentials.** { *; }
-dontwarn androidx.credentials.**
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn com.google.android.libraries.identity.googleid.**

# AndroidX Security Crypto / Tink (EncryptedSharedPreferences)
-keep class androidx.security.crypto.** { *; }
-keep class com.google.crypto.tink.** { *; }
-dontwarn com.google.crypto.tink.**

# Facebook SDK (kept ready if SDK is added; app currently uses PKCE browser OAuth)
-keep class com.facebook.** { *; }
-dontwarn com.facebook.**
-keepclassmembers class * {
    @com.facebook.react.uimanager.annotations.ReactProp <methods>;
}
