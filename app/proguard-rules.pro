# YS Calendar — R8 configuration.
#
# The app is almost entirely Kotlin + Compose, so there is very little to keep
# by hand: Compose ships its own consumer rules, and the receivers are kept
# because the manifest references them (R8 always keeps manifest entry points).
#
# What is left is defensive: the Calendar Provider contract columns are read by
# name, and anything reflective would break silently if stripped.

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep the line-number attribute out of release stack traces only if you also
# upload mapping.txt; keeping it is cheap and makes field crashes readable.
-dontwarn org.jetbrains.annotations.**

# A clean build prints seven lines like
#   Info: Proguard configuration rule does not match anything:
#     `-keepclassmembers class j$.util.concurrent.ConcurrentHashMap { int sizeCtl; ... }`
# They are not warnings and they are not about this app. desugar_jdk_libs_configuration
# ships those keep rules in desugar.json ("shrinker_config") for the j$ backport
# classes it emits below minSdk 26. At minSdk 26 java.time is in the platform, so
# those classes are never emitted and every rule in that block matches nothing.
# They cannot be filtered: R8's -dontnote applies to diagnostics that carry a class,
# and a "rule did not match" note does not. The desugaring itself is load-bearing
# here (LocalDate.ofInstant is Java 9 and is retargeted to j$/time/DesugarLocalDate),
# so the fix is not to turn it off — it is to ignore these seven lines.

# WorkManager instantiates workers by class name.
-keep class * extends androidx.work.Worker { <init>(...); }
-keep class * extends androidx.work.CoroutineWorker { <init>(...); }

# Receivers and the Application are launched by the framework.
-keep class com.ys.calendar.YsCalendarApp { *; }
-keep class com.ys.calendar.icon.DateChangeReceiver { *; }
-keep class com.ys.calendar.reminder.ReminderReceiver { *; }
-keep class com.ys.calendar.reminder.RescheduleReceiver { *; }

# Data classes are only used from Kotlin, but keeping their names makes the
# generated mapping far easier to read when a provider row misbehaves.
-keepnames class com.ys.calendar.data.** { *; }

# Strip logging from release builds.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
