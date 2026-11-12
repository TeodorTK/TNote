# Room, Hilt, Compose, Coil, WorkManager aduc propriile reguli consumer. Mai jos: clase create prin reflexie.

# Glance: ActionCallback si GlanceAppWidget sunt instantiate dupa numele clasei
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { <init>(); }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { <init>(); }

# WorkManager instantiaza workerii prin reflexie
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }

# Stack traces utile fara a pastra numele fisierelor sursa originale
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
