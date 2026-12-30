package com.smartcal.app

import android.util.Log

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.concurrent.Executors

class DateChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val appCtx = context.applicationContext
        bgExecutor.execute {
            try {
                // 1. Always re-arm next midnight alarm first (forced on date/time/boot broadcast)
                try { IconUpdater.scheduleNextMidnight(appCtx, force = true) } catch (e: Exception) { Log.w("SmartCal", "DateChangeReceiver.kt operation failed", e) }

                // 2. Refresh persistent status bar date notification BEFORE icon alias switch
                try { IconUpdater.refreshStatusDateNotificationIfEnabled(appCtx) } catch (e: Exception) { Log.w("SmartCal", "DateChangeReceiver.kt operation failed", e) }

                // 3. Update all home-screen widgets off the main thread
                try { SmartCalMonthWidgetProvider.resetAndUpdateAll(appCtx) } catch (e: Exception) { Log.w("SmartCal", "DateChangeReceiver.kt operation failed", e) }
                try { SmartCalWidgetProvider.updateAllWidgets(appCtx, includeMonth = false) } catch (e: Exception) { Log.w("SmartCal", "DateChangeReceiver.kt operation failed", e) }
                try { SmartCalMarketWidgetProvider.updateAllWidgets(appCtx) } catch (e: Exception) { Log.w("SmartCal", "DateChangeReceiver.kt operation failed", e) }

                // 4. Re-register saved user note/event alarms
                try { AlarmReceiver.rescheduleAllSavedAlarms(appCtx) } catch (e: Exception) { Log.w("SmartCal", "DateChangeReceiver.kt operation failed", e) }

                // 5. Switch launcher icon activity-alias LAST
                try { IconUpdater.updateTodayIcon(appCtx) } catch (e: Exception) { Log.w("SmartCal", "DateChangeReceiver.kt operation failed", e) }
            } finally {
                try { pendingResult.finish() } catch (e: Exception) { Log.w("SmartCal", "DateChangeReceiver.kt operation failed", e) }
            }
        }
    }

    companion object {
        private val bgExecutor = Executors.newSingleThreadExecutor()
    }
}
