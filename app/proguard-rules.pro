# PealseGram release rules

# TDLib is accessed through reflection: keep the whole namespace if the native
# library is ever bundled.
-keep class org.drinkless.tdlib.** { *; }
-keep class com.github.tdlib.** { *; }
-dontwarn org.drinkless.tdlib.**

# Optional local JNI bridge used by TdLibNativeGateway.
-keep class com.pealsegram.tdjson.** { *; }
-keepclassmembers class com.pealsegram.tdjson.** {
    <init>(...);
    *** create(...);
    *** send(...);
    *** receive(...);
    *** close(...);
}

# Room generates implementations referenced by name.
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *

# Firebase messaging service and Glance widget receiver are framework entry points.
-keep class com.pealsegram.app.data.notifications.** { *; }
-keep class com.pealsegram.app.ui.widget.** { *; }
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**

# Kotlin serialization / reflection metadata used by generated code.
-keepattributes Signature,*Annotation*,EnclosingMethod,InnerClasses
-dontwarn kotlinx.coroutines.**
