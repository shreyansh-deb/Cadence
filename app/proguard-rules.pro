# Cadence ProGuard / R8 Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable

# Room entities, DAOs, database & KSP-generated implementations
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.cadence.routine.data.local.** { *; }
-dontwarn androidx.room.**

# DataStore & Preferences models
-keep class com.cadence.routine.data.preferences.** { *; }
-dontwarn androidx.datastore.**

# Jetpack Glance AppWidget & ActionCallback classes
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { <init>(...); *; }
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(...); *; }
-keep class com.cadence.routine.feature.widget.** { *; }

# Manifest components & background alarm/shield engines
-keep public class * extends android.app.Application { *; }
-keep public class * extends android.app.Activity { *; }
-keep public class * extends android.app.Service { <init>(...); *; }
-keep public class * extends android.content.BroadcastReceiver { <init>(...); *; }
-keep class com.cadence.routine.core.alarm.** { *; }
-keep class com.cadence.routine.core.shield.** { *; }
-keep class com.cadence.routine.feature.lockdown.** { *; }
-keep class com.cadence.routine.feature.shields.** { *; }
-keep class com.cadence.routine.MainActivity { *; }
-keep class com.cadence.routine.CadenceApplication { *; }

# Kotlin Enums & Serialization safety
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Kotlin Coroutines
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
