package com.example.budget

import com.example.data.ExpenseCategory
import java.util.Locale

data class ParsedTransaction(
    val amount: Double,
    val merchant: String,
    val category: ExpenseCategory,
    val sourceLabel: String,
    val rawSnippet: String
)

/**
 * Pure on-device parser for bank SMS, UPI (GPay, PhonePe, Paytm, BHIM, CRED, Amazon Pay),
 * and card debit notifications.
 *
 * Strictly extracts outgoing SPEND / DEBIT transactions while ignoring credits, refunds,
 * OTPs, collect requests, balance-only alerts, and failed transactions.
 */
object TransactionMessageParser {

    private val currencyAmountRegex = Regex(
        pattern = """(?i)(?:rs\.?|inr|₹|\$|€|£)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )
    private val trailingCurrencyRegex = Regex(
        pattern = """(?i)\b([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:rs\.?|inr|rupees?)\b"""
    )

    private val ignoreKeywords = listOf(
        "otp",
        "one time password",
        "verification code",
        "do not share",
        "credited",
        "credit alert",
        "received",
        "has been credited",
        "refund",
        "cashback",
        "reversed",
        "reversal",
        "failed",
        "declined",
        "unsuccessful",
        "cancelled",
        "canceled",
        "requested money",
        "collect request",
        "wants to collect",
        "payment request",
        "offer",
        "win upto",
        "pre-approved",
        "loan approved",
        "emi due",
        "statement is ready",
        "bill generated",
        "minimum due"
    )

    private val debitKeywords = listOf(
        "debited",
        "spent",
        "paid",
        "sent",
        "deducted",
        "withdrawn",
        "withdrawal",
        "purchase",
        "charged",
        "payment of",
        "payment to",
        "txn of",
        "transaction of",
        "transferred",
        "upi/p2m",
        "upi/p2a",
        "debited by",
        "debited for",
        "used at",
        "made a payment",
        "you paid",
        "sent to"
    )

    private val merchantPatterns = listOf(
        Regex("""(?i)\b(?:paid to|sent to|transferred to|payment to)\s+([A-Za-z0-9 &._'-]{2,36})"""),
        Regex("""(?i)\b(?:at|to|via|for|merchant)\s+([A-Za-z0-9 &._'-]{2,36})"""),
        Regex("""(?i)\binfo[:\s-]+(?:upi/[a-z0-9]+/)?([A-Za-z0-9 &._'-]{2,36})"""),
        Regex("""(?i)\bvpa\s+([A-Za-z0-9._-]+)""")
    )

    private val merchantStopWords = listOf(
        " on ", " via ", " using ", " from ", " ref ", " utr ", " avl ", " avbl ",
        " bal ", " balance", " upi ", " a/c", " acct", " card", " ending", " xx",
        " if not", " call ", " sms ", " block", " successfully", " completed", " done"
    )

    fun parseDebitTransaction(
        title: String?,
        body: String?,
        packageName: String = ""
    ): ParsedTransaction? {
        val cleanTitle = title?.trim().orEmpty()
        val cleanBody = body?.trim().orEmpty()
        val combined = listOf(cleanTitle, cleanBody)
            .filter { it.isNotEmpty() }
            .joinToString(" • ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        if (combined.length < 8) return null
        val lower = combined.lowercase(Locale.US)

        // Ignore OTPs, credits, refunds, failed payments, and collect requests
        if (ignoreKeywords.any { lower.contains(it) }) {
            // Allow if message explicitly says "debited" AND only contains "available balance" (not in ignoreKeywords),
            // whereas "credited"/"failed"/"otp"/"refund" are always rejected.
            return null
        }

        // Must clearly indicate an outgoing spend/debit
        val hasDebitSignal = debitKeywords.any { lower.contains(it) } ||
            isKnownPaymentAppDebitTitle(cleanTitle, packageName)
        if (!hasDebitSignal) return null

        val amount = extractTransactionAmount(combined) ?: return null
        if (amount <= 0.0 || amount > 10_000_000.0) return null

        val sourceLabel = resolveSourceLabel(packageName, cleanTitle)
        val merchant = extractMerchant(combined, cleanTitle, sourceLabel)
        val category = classifyCategory("$merchant $combined")

        return ParsedTransaction(
            amount = amount,
            merchant = merchant,
            category = category,
            sourceLabel = sourceLabel,
            rawSnippet = combined.take(140)
        )
    }

    private fun isKnownPaymentAppDebitTitle(title: String, packageName: String): Boolean {
        val pkg = packageName.lowercase(Locale.US)
        val isPayApp = pkg.contains("nbu.paisa") || // Google Pay
            pkg.contains("phonepe") ||
            pkg.contains("paytm") ||
            pkg.contains("cred") ||
            pkg.contains("upi") ||
            pkg.contains("bhim") ||
            pkg.contains("amazon")
        if (!isPayApp) return false
        val t = title.lowercase(Locale.US)
        return t.contains("paid") || t.contains("sent") || t.contains("payment") || t.contains("spent")
    }

    private fun extractTransactionAmount(text: String): Double? {
        // Avoid accidentally picking "Avl Bal Rs 12,450" — inspect text BEFORE balance phrase first
        val balanceSplitIdx = listOf("avl bal", "avbl bal", "avail bal", "available bal", "bal:", "bal is", "balance")
            .map { text.lowercase(Locale.US).indexOf(it) }
            .filter { it > 4 }
            .minOrNull()

        val primaryWindow = if (balanceSplitIdx != null) text.substring(0, balanceSplitIdx) else text

        val match = currencyAmountRegex.find(primaryWindow)
            ?: trailingCurrencyRegex.find(primaryWindow)
            ?: currencyAmountRegex.find(text)
            ?: trailingCurrencyRegex.find(text)
            ?: return null

        val rawNum = match.groupValues.getOrNull(1)?.replace(",", "") ?: return null
        return rawNum.toDoubleOrNull()
    }

    private fun extractMerchant(combined: String, title: String, sourceLabel: String): String {
        for (pattern in merchantPatterns) {
            val match = pattern.find(combined) ?: continue
            var candidate = match.groupValues.getOrNull(1)?.trim().orEmpty()
            for (stop in merchantStopWords) {
                val idx = candidate.lowercase(Locale.US).indexOf(stop)
                if (idx >= 2) {
                    candidate = candidate.substring(0, idx).trim()
                }
            }
            candidate = candidate
                .trimEnd('.', ',', ';', ':', '-', '/', '•')
                .trim()
            if (candidate.length in 2..32 &&
                !candidate.equals("upi", ignoreCase = true) &&
                !candidate.equals("your account", ignoreCase = true) &&
                !candidate.equals("bank", ignoreCase = true) &&
                !candidate.all { it.isDigit() || it == 'x' || it == 'X' }
            ) {
                return candidate
            }
        }

        // Fall back to clean notification title if it's a merchant/sender name
        if (title.isNotBlank() && title.length <= 28 && !title.contains("Alert", ignoreCase = true)) {
            return title.trim()
        }
        return "$sourceLabel Spend"
    }

    private fun resolveSourceLabel(packageName: String, title: String): String {
        val pkg = packageName.lowercase(Locale.US)
        return when {
            pkg.contains("nbu.paisa") -> "GPay"
            pkg.contains("phonepe") -> "PhonePe"
            pkg.contains("paytm") -> "Paytm"
            pkg.contains("cred") -> "CRED"
            pkg.contains("amazon") -> "Amazon Pay"
            pkg.contains("whatsapp") -> "WhatsApp Pay"
            pkg.contains("messaging") || pkg.contains("mms") || pkg.contains("sms") -> "Bank SMS"
            title.isNotBlank() && title.length <= 16 -> title
            else -> "Auto Spend"
        }
    }

    private fun classifyCategory(text: String): ExpenseCategory {
        val lower = text.lowercase(Locale.US)
        return when {
            listOf(
                "zomato", "swiggy", "eat", "food", "cafe", "coffee", "starbucks", "tea", "chai",
                "restaurant", "domino", "pizza", "burger", "kfc", "mcdonald", "bakery", "dining",
                "lunch", "dinner", "breakfast", "snack", "hotel", "biryani"
            ).any { lower.contains(it) } -> ExpenseCategory.FOOD

            listOf(
                "uber", "ola", "rapido", "metro", "irctc", "rail", "petrol", "fuel", "diesel",
                "hpcl", "bpcl", "iocl", "shell", "fastag", "toll", "flight", "indigo", "bus",
                "redbus", "auto", "cab", "parking", "travel"
            ).any { lower.contains(it) } -> ExpenseCategory.TRAVEL

            listOf(
                "amazon", "flipkart", "myntra", "ajio", "nykaa", "meesho", "blinkit", "zepto",
                "instamart", "bigbasket", "dmart", "mart", "store", "mall", "reliance", "croma",
                "zudio", "trends", "shop", "grocery", "supermarket", "decathlon"
            ).any { lower.contains(it) } -> ExpenseCategory.SHOPPING

            listOf(
                "jio", "airtel", "vi ", "bsnl", "recharge", "broadband", "wifi", "electricity",
                "bescom", "mahavitran", "water", "gas", "bill", "netflix", "spotify", "prime",
                "youtube", "hotstar", "rent", "insurance", "emi", "credit card", "postpaid"
            ).any { lower.contains(it) } -> ExpenseCategory.BILLS

            else -> ExpenseCategory.OTHER
        }
    }
}
