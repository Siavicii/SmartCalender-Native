# Keep BroadcastReceivers and AppWidgetProviders referenced in AndroidManifest.xml
-keep class com.smartcal.app.** extends android.content.BroadcastReceiver { *; }
-keep class com.smartcal.app.** extends android.appwidget.AppWidgetProvider { *; }
-keep class com.smartcal.app.SmartCalViewModel { <init>(android.app.Application); }
