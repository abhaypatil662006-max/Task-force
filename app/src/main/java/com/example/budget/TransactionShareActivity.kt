package com.example.budget

import android.content.Intent
import android.net.Uri
import android.os.Build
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
 * Zero-permission transparent receiver for Android Share Sheet (ACTION_SEND for text or CSV/TXT/PDF
 * UPI statements) and text selection menu (ACTION_PROCESS_TEXT -> "Log Spend to LivePin").
 *
 * Lets users share any bank SMS, UPI receipt, or exported PhonePe/Paytm/GPay statement file to
 * LivePin for instant 100% offline parsing, duplicate protection, and Live Capsule + Widget sync
 * with ZERO sensitive SMS, Storage, Accessibility, or NotificationListener permissions.
 */
class TransactionShareActivity : ComponentActivity() {

    private val shareScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedStreamUri = extractIncomingStreamUri(intent)
        val sharedText = extractIncomingText(intent)?.trim().orEmpty()

        if (sharedStreamUri == null && sharedText.isEmpty()) {
            Toast.makeText(this, "No transaction text or UPI statement file found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val app = application as LivePinApplication
        val repo = app.taskRepository

        shareScope.launch {
            val settings = runCatching { repo.settings.first() }.getOrNull()
            val currency = settings?.currencySymbol ?: "₹"

            val (result, errorOverride) = if (sharedStreamUri != null) {
                val parsedOutcome = repo.parseUpiStatementUri(sharedStreamUri)
                if (parsedOutcome.transactions.isEmpty()) {
                    null to (parsedOutcome.errorMessage ?: "No UPI spends found in shared file")
                } else {
                    repo.importParsedTransactions(parsedOutcome.transactions) to null
                }
            } else {
                repo.importTransactionMessages(sharedText) to null
            }

            withContext(Dispatchers.Main) {
                val toastText = when {
                    errorOverride != null -> errorOverride
                    result != null && result.logged.size == 1 -> {
                        val txn = result.logged.first()
                        "LivePin logged ${formatMoney(txn.amount, currency)} • ${txn.merchant} (${txn.category.label})"
                    }
                    result != null && result.logged.size > 1 -> {
                        val total = result.logged.sumOf { it.amount }
                        "LivePin logged ${result.logged.size} UPI spends (${formatMoney(total, currency)})"
                    }
                    result != null && result.skippedDuplicates > 0 -> {
                        "Already logged (${result.skippedDuplicates} duplicate skipped)"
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

    private fun extractIncomingStreamUri(intent: Intent?): Uri? {
        if (intent == null || intent.action != Intent.ACTION_SEND) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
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
