# Kept minimal: reflection-free codebase (kotlinx.serialization uses compile-time codegen).

# Tink (pulled in by androidx.security:security-crypto) references compile-only
# annotation jars that are not on the runtime classpath; R8 fails on them otherwise.
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn com.google.api.client.http.**
-dontwarn org.joda.time.**

# kotlinx.serialization: keep generated serializers for our @Serializable models
# (the library ships consumer rules; these cover companion lookups on R8 full mode).
-keepclassmembers @kotlinx.serialization.Serializable class com.shortcutalter.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.shortcutalter.**$$serializer { *; }

# Classes referenced only from the manifest/widget XML are kept by AAPT rules; app
# widget providers are additionally kept so their names stay stable for pinned widgets.
-keep class com.shortcutalter.app.widget.** extends android.appwidget.AppWidgetProvider
