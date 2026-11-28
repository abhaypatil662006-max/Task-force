package com.example.budget

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.data.ExpenseEntryEntity
import com.example.data.LivePinDatabase
import com.example.data.SettingsDataStore
import com.example.data.todayDayKey
import com.example.livealert.LivePinService
import com.example.widget.LiveCapsuleWidgetProvider
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Play-compliant NotificationListenerService that automatically detects outgoing bank SMS
 * and UPI payment notifications (GPay, PhonePe, Paytm, bank alerts) on-device, logs them
 * into the Daily Budget tracker, and immediately refreshes the Live Capsule & Home Screen Widget.
 */
class TransactionNotificationListenerService : NotificationListenerService() {

    private val listenerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return

        // Never inspect our own notifications or ongoing system status notifications
        if (pkg == applicationContext.packageName) return
        if (sbn.isOngoing) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val body = bigText?.takeIf { it.isNotBlank() } ?: text.orEmpty()

        val parsed = TransactionMessageParser.parseDebitTransaction(
            title = title,
            body = body,
            packageName = pkg
        ) ?: return

        val now = System.currentTimeMillis()
        if (isRecentDuplicate(parsed.amount, now)) {
            Log.d(TAG, "Skipped duplicate transaction notification for amount=${parsed.amount}")
            return
        }

        listenerScope.launch {
            try {
                val settingsStore = SettingsDataStore(applicationContext)
                val settings = settingsStore.getSettingsOnce()
                if (!settings.autoTrackTransactionMessages) return@launch

                val db = LivePinDatabase.getInstance(applicationContext)
                db.expenseDao().insertExpense(
                    ExpenseEntryEntity(
                        title = parsed.merchant,
                        amount = parsed.amount,
                        category = parsed.category,
                        note = "Auto (${parsed.sourceLabel})",
                        dayKey = todayDayKey(now),
                        createdAtMillis = now
                    )
                )

                LiveCapsuleWidgetProvider.requestUpdateAll(applicationContext)
                LivePinService.requestSync(applicationContext, LivePinService.ACTION_SYNC)
                Log.i(TAG, "Auto-logged spend ${parsed.amount} (${parsed.merchant}) from $pkg")
            } catch (e: Exception) {
                Log.e(TAG, "Failed auto-logging transaction from $pkg", e)
            }
        }
    }

    override fun onDestroy() {
        listenerScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "TxnNotifListener"
        private const val DEDUPE_WINDOW_MS = 120_000L // 2 minutes (prevents GPay + Bank SMS double-log)
        private val recentFingerprints = ConcurrentHashMap<String, Long>()

        private fun isRecentDuplicate(amount: Double, nowMillis: Long): Boolean {
            // Prune stale keys
            recentFingerprints.entries.removeIf { (_, ts) -> nowMillis - ts > DEDUPE_WINDOW_MS }
            val key = String.format("%.2f", amount)
            val prev = recentFingerprints.putIfAbsent(key, nowMillis)
            if (prev != null && nowMillis - prev <= DEDUPE_WINDOW_MS) {
                return true
            }
            recentFingerprints[key] = nowMillis
            return false
        }
    }
}
