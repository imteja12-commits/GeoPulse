# GeoPulse R8 / ProGuard keep rules

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod

# App models & Navigation 3 keys
-keep class dev.geopulse.app.domain.model.** { *; }
-keep class dev.geopulse.app.domain.location.** { *; }
-keep class dev.geopulse.app.ui.navigation.** { *; }
-keep class dev.geopulse.app.data.network.** { *; }

# Kotlinx Serialization
-keep,includedescriptorclasses class **$$serializer { *; }
-keepclassmembers class ** {
    *** Companion;
}
-keepclasseswithmembers class ** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Eclipse Paho MQTT client
-keep class org.eclipse.paho.client.mqttv3.** { *; }
-dontwarn org.eclipse.paho.client.mqttv3.**

# Jakarta Mail & Eclipse Angus Mail (SMTP integration)
-keep class jakarta.mail.** { *; }
-keep class jakarta.activation.** { *; }
-keep class org.eclipse.angus.** { *; }
-dontwarn java.awt.**
-dontwarn java.beans.**
-dontwarn javax.naming.**
-dontwarn javax.security.sasl.**
-dontwarn org.eclipse.angus.**
-dontwarn jakarta.mail.**
-dontwarn jakarta.activation.**

# Google Tink & Play Services
-dontwarn com.google.crypto.tink.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
