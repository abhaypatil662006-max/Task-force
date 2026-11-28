package com.example.budget

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.example.LivePinApplication
import com.example.data.formatMoney
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Zero-permission transparent receiver for Android Share Sheet (ACTION_SEND) and
 * text selection menu (ACTION_PROCESS_TEXT -> "Log Spend to LivePin").
 *
 * Lets users share any bank SMS or UPI receipt from Messages, GPay, PhonePe, Paytm, or WhatsApp
 * to LivePin for instant background parsing, deduplication, and Live Capsule + Widget update
 * with ZERO sensitive SMS or NotificationListener permissions.
 */
class TransactionShareActivity : ComponentActivity() {

    private val shareScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedText = extractIncomingText(intent)?.trim().orEmpty()
        if (sharedText.isEmpty()) {
            Toast.makeText(this, "No transaction message text found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val app = application as LivePinApplication
        val repo = app.taskRepository

        shareScope.launch {
            val settings = runCatching { repo.settings.first() }.getOrNull()
            val currency = settings?.currencySymbol ?: "₹"
            val result = repo.importTransactionMessages(sharedText)

            withContext(Dispatchers.Main) {
                val toastText = when {
                    result.logged.size == 1 -> {
                        val txn = result.logged.first()
                        "LivePin logged ${formatMoney(txn.amount, currency)} • ${txn.merchant} (${txn.category.label})"
                    }
                    result.logged.size > 1 -> {
                        val total = result.logged.sumOf { it.amount }
                        "LivePin logged ${result.logged.size} spends (${formatMoney(total, currency)})"
                    }
                    result.skippedDuplicates > 0 -> {
                        "Already logged in today's budget"
                    }
                    else -> {
                        "No debit spend detected in that message"
                    }
                }
                Toast.makeText(applicationContext, toastText, Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }

    private fun extractIncomingText(intent: Intent?): String? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_SEND -> {
                val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
                val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                listOf(subject, text).filter { it.isNotBlank() }.joinToString(" ")
            }
            Intent.ACTION_PROCESS_TEXT -> {
                intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            }
            else -> null
        }
    }
}
