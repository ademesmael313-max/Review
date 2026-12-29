# ReviewHub release rules.
#
# Room, DataStore, Hilt and Compose ship consumer rules; only app-specific keep rules live
# here. Keep model classes that are reflected on by Room or serialized by DataStore.

-keep class com.reviewhub.domain.model.** { *; }
-keep class com.reviewhub.data.local.** { *; }

# Firebase Messaging receives Intents and RemoteMessage objects from the framework.
-keep class com.google.firebase.messaging.** { *; }

# Google Play Billing callbacks are delivered to listeners created by reflection.
-keep class com.android.billingclient.api.** { *; }
-keepclassmembers class * {
    @com.google.protobuf.ProtoField <fields>;
}

-dontwarn org.jetbrains.annotations.**
-dontwarn kotlin.Unit
