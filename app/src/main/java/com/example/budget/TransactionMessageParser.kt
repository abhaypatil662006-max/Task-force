package com.example.budget

import com.example.data.ExpenseCategory
import java.util.Locale

data class ParsedTransaction(
    val amount: Double,
    val merchant: String,
    val category: ExpenseCategory,
    val sourceLabel: String,
    val paymentMode: String = "UPI",
    val referenceId: String? = null,
    val rawSnippet: String,
    val dayKey: String? = null,
    val occurredAtMillis: Long? = null
)

/**
 * Zero-permission on-device parser for Indian & international bank SMS, UPI (GPay, PhonePe,
 * Paytm, BHIM, CRED, Amazon Pay, WhatsApp Pay), and debit/credit card spend messages.
 *
 * Improvements:
 * - Correctly handles Indian bank UPI alerts like "A/C debited by 245.0 and credited to VPA ..."
 *   (no longer falsely rejects debits that mention "credited to <merchant>").
 * - Handles currency-less SBI/bank alerts like "debited by 450.0 on date ...".
 * - Supports multi-message batch parsing so users can paste or share multiple alerts at once.
 * - Extracts UTR / Ref IDs for duplicate prevention, cleans VPA handles, and maps all 6 categories
 *   including Groceries (Blinkit, Zepto, Instamart, BigBasket, DMart, etc.).
 */
object TransactionMessageParser {

    private val currencyAmountRegex = Regex(
        pattern = """(?i)(?:rs\.?|inr|₹|\$|€|£)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )
    private val trailingCurrencyRegex = Regex(
        pattern = """(?i)\b([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:rs\.?|inr|rupees?)\b"""
    )
    // Handles SBI / HDFC / Axis alerts like "debited by 450.0" or "spent 299.00 on" without Rs prefix
    private val debitVerbAmountRegex = Regex(
        pattern = """(?i)\b(?:debited(?:\s+by|\s+for|\s+with)?|spent|paid|deducted(?:\s+by)?|sent|withdrawn|charged)\s+(?:rs\.?|inr|₹|\$|€|£)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\b"""
    )

    private val referenceRegex = Regex(
        pattern = """(?i)\b(?:utr|ref(?:\s*no\.?|\s*id|#)?|rrn|txn(?:\s*id)?)[\s:.-]*([A-Za-z0-9]{6,22})\b"""
    )

    // Always-reject signals (OTPs, refunds, failures, collect requests, promos)
    private val hardIgnoreKeywords = listOf(
        "otp",
        "one time password",
        "verification code",
        "do not share",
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
        "pre-approved",
        "loan approved",
        "statement is ready",
        "bill generated",
        "minimum due",
        "win upto"
    )

    // Incoming credit phrases (rejected UNLESS preceded by an outgoing debit on the user's account)
    private val incomingCreditRegex = Regex(
        pattern = """(?i)\b(?:has been credited|is credited|credited to your|credited in your|credit alert|money received|received\s+(?:rs\.?|inr|₹))\b"""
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
        "trf to",
        "upi/p2m",
        "upi/p2a",
        "used at",
        "made a payment",
        "you paid",
        "amt sent",
        "amount sent"
    )

    private val merchantPatterns = listOf(
        Regex("""(?i)\b(?:paid to|sent to|transferred to|trf to|payment to|credited to(?:\s+vpa)?)\s+([A-Za-z0-9 &._'/@-]{2,42})"""),
        Regex("""(?i)\b(?:at|to|merchant)\s+([A-Za-z0-9 &._'/@-]{2,40})"""),
        Regex("""(?i)\binfo[:\s-]+(?:upi/[a-z0-9]+/[0-9]+/)?([A-Za-z0-9 &._'-]{2,36})"""),
        Regex("""(?i)\bvpa\s+([A-Za-z0-9._@-]{2,40})""")
    )

    private val merchantStopWords = listOf(
        " on ", " via ", " using ", " from ", " ref", " utr", " rrn", " avl", " avbl",
        " bal", " balance", " upi ", " a/c", " acct", " account", " card", " ending",
        " xx", " if not", " call ", " sms ", " block", " successfully", " completed",
        " done", " date", " not you", " report"
    )

    /**
     * Parses a block that may contain one or multiple transaction messages separated by blank lines
     * or message headers.
     */
    fun parseMultipleDebitTransactions(rawBlock: String): List<ParsedTransaction> {
        val trimmed = rawBlock.trim()
        if (trimmed.isEmpty()) return emptyList()

        // First split on blank lines; if single chunk, also check single newlines if multiple debit lines exist
        val blankLineChunks = trimmed
            .split(Regex("""\n\s*\n+"""))
            .map { it.trim() }
            .filter { it.length >= 8 }

        val candidateChunks = if (blankLineChunks.size > 1) {
            blankLineChunks
        } else {
            val lineChunks = trimmed.lines().map { it.trim() }.filter { it.length >= 8 }
            if (lineChunks.size > 1 && lineChunks.count { parseDebitTransaction(null, it) != null } >= 2) {
                lineChunks
            } else {
                listOf(trimmed)
            }
        }

        val results = mutableListOf<ParsedTransaction>()
        val seenKeys = mutableSetOf<String>()
        candidateChunks.forEach { chunk ->
            val parsed = parseDebitTransaction(title = null, body = chunk) ?: return@forEach
            val dedupeKey = parsed.referenceId?.lowercase(Locale.US)
                ?: "${String.format(Locale.US, "%.2f", parsed.amount)}|${parsed.merchant.lowercase(Locale.US)}"
            if (seenKeys.add(dedupeKey)) {
                results += parsed
            }
        }
        return results
    }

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

        if (hardIgnoreKeywords.any { lower.contains(it) }) return null

        val hasDebitSignal = debitKeywords.any { lower.contains(it) }
        if (!hasDebitSignal) return null

        // Allow "A/c debited by Rs.500 and credited to merchant@upi",
        // but reject pure incoming credits ("A/c credited with Rs.500").
        val debitIdx = listOf("debited", "spent", "paid", "sent", "deducted", "withdrawn", "charged", "amt sent")
            .map { lower.indexOf(it) }
            .filter { it >= 0 }
            .minOrNull()
        val creditMatch = incomingCreditRegex.find(lower)
        if (creditMatch != null && (debitIdx == null || creditMatch.range.first < debitIdx)) {
            return null
        }

        val amount = extractTransactionAmount(combined) ?: return null
        if (amount <= 0.0 || amount > 10_000_000.0) return null

        val paymentMode = detectPaymentMode(lower, packageName)
        val sourceLabel = resolveSourceLabel(packageName, cleanTitle, lower, paymentMode)
        val merchant = extractMerchant(combined, cleanTitle, sourceLabel)
        val category = classifyCategory("$merchant $combined")
        val refId = referenceRegex.find(combined)?.groupValues?.getOrNull(1)

        return ParsedTransaction(
            amount = amount,
            merchant = merchant,
            category = category,
            sourceLabel = sourceLabel,
            paymentMode = paymentMode,
            referenceId = refId,
            rawSnippet = combined.take(160)
        )
    }

    private fun extractTransactionAmount(text: String): Double? {
        // Inspect portion BEFORE balance phrase first so "Avl Bal Rs 12,450" is never selected
        val lower = text.lowercase(Locale.US)
        val balanceSplitIdx = listOf(
            "avl bal", "avbl bal", "avail bal", "available bal",
            "bal:", "bal is", "balance", "clear bal"
        ).map { lower.indexOf(it) }
            .filter { it > 4 }
            .minOrNull()

        val primaryWindow = if (balanceSplitIdx != null) text.substring(0, balanceSplitIdx) else text

        val match = currencyAmountRegex.find(primaryWindow)
            ?: trailingCurrencyRegex.find(primaryWindow)
            ?: debitVerbAmountRegex.find(primaryWindow)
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
            // Strip UPI VPA domain like "@okaxis", "@ybl", "@ibl", "@paytm"
            val atIdx = candidate.indexOf('@')
            if (atIdx >= 2) {
                candidate = candidate.substring(0, atIdx)
            }
            candidate = candidate
                .replace(Regex("""[._]+"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trimEnd('.', ',', ';', ':', '-', '/', '•')
                .trim()

            if (candidate.length in 2..32 &&
                !candidate.equals("upi", ignoreCase = true) &&
                !candidate.equals("your account", ignoreCase = true) &&
                !candidate.equals("your a/c", ignoreCase = true) &&
                !candidate.equals("bank", ignoreCase = true) &&
                !candidate.equals("account", ignoreCase = true) &&
                !candidate.all { it.isDigit() || it == 'x' || it == 'X' || it == '*' }
            ) {
                return prettifyMerchantName(candidate)
            }
        }

        if (title.isNotBlank() && title.length <= 28 && !title.contains("Alert", ignoreCase = true)) {
            return prettifyMerchantName(title.trim())
        }
        return "$sourceLabel Spend"
    }

    internal fun prettifyMerchantName(raw: String): String {
        val cleaned = raw
            .replace(Regex("""(?i)\b(pvt\.?\s*ltd\.?|private limited|limited|ltd\.?|india)\b"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .ifEmpty { raw }

        // Convert ALL-CAPS bank merchant strings like "ZOMATO ONLINE" to "Zomato Online"
        val letters = cleaned.filter { it.isLetter() }
        val isMostlyUpper = letters.isNotEmpty() && letters.count { it.isUpperCase() } >= letters.length * 0.85
        return if (isMostlyUpper) {
            cleaned.lowercase(Locale.US)
                .split(" ")
                .joinToString(" ") { word ->
                    word.replaceFirstChar { ch -> ch.titlecase(Locale.US) }
                }
        } else {
            cleaned
        }
    }

    private fun detectPaymentMode(lower: String, packageName: String): String {
        val pkg = packageName.lowercase(Locale.US)
        return when {
            pkg.contains("navi") || lower.contains("navi pay") || lower.contains("navi upi") || lower.contains("@naviaxis") -> "Navi Pay"
            pkg.contains("nbu.paisa") || lower.contains("gpay") || lower.contains("google pay") -> "GPay"
            pkg.contains("phonepe") || lower.contains("phonepe") -> "PhonePe"
            pkg.contains("paytm") || lower.contains("paytm") -> "Paytm"
            pkg.contains("cred") || lower.contains("cred ") -> "CRED"
            lower.contains("credit card") -> "Credit Card"
            lower.contains("debit card") || lower.contains("atm") -> "Debit Card"
            lower.contains("card") -> "Card"
            lower.contains("upi") || lower.contains("vpa") || lower.contains("@") -> "UPI"
            else -> "Bank"
        }
    }

    private fun resolveSourceLabel(
        packageName: String,
        title: String,
        lower: String,
        paymentMode: String
    ): String {
        val pkg = packageName.lowercase(Locale.US)
        return when {
            pkg.contains("navi") || lower.contains("navi pay") || lower.contains("navi upi") || lower.contains("@naviaxis") -> "Navi Pay"
            pkg.contains("nbu.paisa") -> "GPay"
            pkg.contains("phonepe") -> "PhonePe"
            pkg.contains("paytm") -> "Paytm"
            pkg.contains("cred") -> "CRED"
            pkg.contains("amazon") -> "Amazon Pay"
            lower.contains("hdfc") -> "HDFC"
            lower.contains("sbi") -> "SBI"
            lower.contains("icici") -> "ICICI"
            lower.contains("axis") -> "Axis"
            lower.contains("kotak") -> "Kotak"
            lower.contains("idfc") -> "IDFC"
            lower.contains("indusind") -> "IndusInd"
            lower.contains("yes bank") -> "Yes Bank"
            lower.contains("pnb") -> "PNB"
            lower.contains("canara") -> "Canara"
            lower.contains("slice") -> "Slice"
            title.isNotBlank() && title.length <= 16 -> title
            else -> paymentMode
        }
    }

    internal fun classifyCategory(text: String): ExpenseCategory {
        val lower = text.lowercase(Locale.US)
        return when {
            listOf(
                "blinkit", "zepto", "instamart", "bigbasket", "dmart", "d-mart", "grocer",
                "supermarket", "kirana", "dairy", "milk", "vegetable", "fruit", "reliance fresh",
                "more supermarket", "spencer", "jiomart", "nature basket", "bbnow", "swiggy instamart"
            ).any { lower.contains(it) } -> ExpenseCategory.GROCERIES

            listOf(
                "zomato", "swiggy", "eat", "food", "cafe", "coffee", "starbucks", "tea", "chai",
                "restaurant", "domino", "pizza", "burger", "kfc", "mcdonald", "bakery", "dining",
                "lunch", "dinner", "breakfast", "snack", "hotel", "biryani", "subway", "haldiram",
                "sweet", "juice", "ice cream", "barista", "third wave", "blue tokai"
            ).any { lower.contains(it) } -> ExpenseCategory.FOOD

            listOf(
                "uber", "ola", "rapido", "metro", "irctc", "rail", "petrol", "fuel", "diesel",
                "hpcl", "bpcl", "iocl", "indian oil", "bharat petroleum", "shell", "fastag",
                "toll", "flight", "indigo", "air india", "vistara", "bus", "redbus", "auto",
                "cab", "parking", "travel", "makemytrip", "goibibo", "ixigo", "namma yatri"
            ).any { lower.contains(it) } -> ExpenseCategory.TRAVEL

            listOf(
                "jio", "airtel", "vi ", "vodafone", "bsnl", "recharge", "broadband", "wifi",
                "electricity", "bescom", "mahavitran", "mseb", "tata power", "adani electricity",
                "water", "gas", "indane", "bharatgas", "hp gas", "bill", "netflix", "spotify",
                "prime", "youtube", "hotstar", "rent", "insurance", "emi", "credit card", "postpaid",
                "apple.com", "google play", "icloud", "cred"
            ).any { lower.contains(it) } -> ExpenseCategory.BILLS

            listOf(
                "amazon", "flipkart", "myntra", "ajio", "nykaa", "meesho", "mart", "store",
                "mall", "reliance", "croma", "zudio", "trends", "shop", "decathlon", "westside",
                "h&m", "zara", "uniqlo", "nike", "adidas", "puma", "lenskart", "tata cliq", "ikea"
            ).any { lower.contains(it) } -> ExpenseCategory.SHOPPING

            else -> ExpenseCategory.OTHER
        }
    }
}
