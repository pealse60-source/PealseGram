# PealseGram release rules

# TDLib is accessed through reflection: keep the whole namespace if the native
# library is ever bundled.
-keep class org.drinkless.tdlib.** { *; }
-keep class com.github.tdlib.** { *; }
-dontwarn org.drinkless.tdlib.**

# Room generates implementations referenced by name.
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *

# Firebase messaging service is instantiated by the framework.
-keep class com.pealsegram.app.data.notifications.** { *; }
