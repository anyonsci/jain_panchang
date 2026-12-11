# commons-suncalc optional annotations (compile-only, not on Android classpath)
-dontwarn edu.umd.cs.findbugs.annotations.**
-keep class org.shredzone.commons.suncalc.** { *; }

# kotlinx.serialization (Navigation3 NavKey)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keep @kotlinx.serialization.Serializable class com.example.jainpanchang.** { *; }
-keepclassmembers class com.example.jainpanchang.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.jainpanchang.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Glance widget
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }
-keep class com.example.jainpanchang.widget.** { *; }
-keep class com.example.jainpanchang.data.** { *; }

# Jetpack Glance Shaded Protobuf and Callbacks
-keep class * extends androidx.glance.appwidget.action.ActionCallback { <init>(); }
-keep class androidx.glance.appwidget.protobuf.** { *; }
-keepclassmembers class * extends androidx.glance.appwidget.protobuf.GeneratedMessageLite {
    <fields>;
}

# Keep Room database generated implementation classes
-keep class * extends androidx.room.RoomDatabase { *; }

# Keep WorkManager database generated implementation
-keep class androidx.work.impl.WorkDatabase_Impl { *; }

# WorkManager input mergers and workers
-keep class androidx.work.OverwritingInputMerger {
    public <init>();
}
-keep class androidx.work.ArrayCreatingInputMerger {
    public <init>();
}
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

