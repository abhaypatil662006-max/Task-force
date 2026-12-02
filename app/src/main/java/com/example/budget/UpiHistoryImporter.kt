package com.example.budget

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.todayDayKey
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class UpiStatementParseOutcome(
    val sourceName: String,
    val transactions: List<ParsedTransaction>,
    val isPasswordProtectedPdf: Boolean = false,
    val errorMessage: String? = null
)

/**
 * 100% offline, zero-permission on-device UPI & Bank statement history importer.
 *
 * Security & Privacy Guarantees:
 * - Operates strictly on files explicitly chosen by the user via Android Storage Access Framework
 *   (OpenDocument) or shared via Android Share Sheet.
 * - Requires ZERO storage, SMS, NotificationListener, Accessibility, or Internet permissions.
 * - Never asks for UPI PINs, bank credentials, or OTPs; rejects incoming credits, refunds,
 *   cashbacks, failed/pending transactions, and statement summary totals automatically.
 *
 * Supports:
 * - PDF statements from Navi Pay (Navi UPI), PhonePe, Paytm, GPay, BHIM, CRED, and Indian banks
 *   via Apache PDFBox-Android (full CID/Identity-H font, ToUnicode CMap, visual table sorting,
 *   and optional offline PDF password unlock).
 * - CSV / TSV exports from Navi Pay, PhonePe, Paytm, GPay / Takeout, HDFC, SBI, ICICI, Axis, Kotak.
 * - Plain text / multi-line copied UPI history blocks and bank debit SMS alerts.
 */
object UpiHistoryImporter {

    private val dateFormats = listOf(
        "yyyy-MM-dd",
        "yyyy/MM/dd",
        "dd-MM-yyyy",
        "dd/MM/yyyy",
        "dd.MM.yyyy",
        "dd-MM-yy",
        "dd/MM/yy",
        "dd.MM.yy",
        "dd MMM yyyy",
        "d MMM yyyy",
        "dd MMM, yyyy",
        "d MMM, yyyy",
        "dd MMM yy",
        "d MMM yy",
        "dd-MMM-yyyy",
        "d-MMM-yyyy",
        "dd-MMM-yy",
        "d-MMM-yy",
        "dd/MMM/yyyy",
        "dd/MMM/yy",
        "MMM dd, yyyy",
        "MMM d, yyyy",
        "MMM dd yyyy",
        "MMM d yyyy",
        "MMMM dd, yyyy",
        "MMMM d, yyyy",
        "dd MMMM yyyy",
        "d MMMM yyyy",
        "MM/dd/yyyy"
    )

    private val monthPattern = "(?:Jan(?:uary)?|Feb(?:ruary)?|Mar(?:ch)?|Apr(?:il)?|May|Jun(?:e)?|Jul(?:y)?|Aug(?:ust)?|Sep(?:t(?:ember)?)?|Oct(?:ober)?|Nov(?:ember)?|Dec(?:ember)?)"

    private val inlineDateRegex = Regex(
        """\b(\d{4}[-/]\d{2}[-/]\d{2}|\d{1,2}[-/.]\d{1,2}[-/.]\d{2,4}|\d{1,2}(?:st|nd|rd|th)?[\s/-]+$monthPattern[,\s'/-]+\d{2,4}|$monthPattern\s+\d{1,2}(?:st|nd|rd|th)?[,\s']+\d{2,4})\b""",
        RegexOption.IGNORE_CASE
    )

    private val inlineTimeRegex = Regex(
        """\b([0-2]?\d):([0-5]\d)(?::[0-5]\d)?\s*(am|pm)?\b""",
        RegexOption.IGNORE_CASE
    )

    private val refIdRegex = Regex(
        """(?i)\b(?:utr(?:\s*no\.?|\s*id)?|upi\s*ref(?:\s*no\.?|\s*id)?|ref(?:\s*no\.?|\s*id|#)?|rrn|txn(?:\s*id)?|transaction\s*id|order\s*id)[\s:./#-]*([A-Za-z0-9]{6,26})\b"""
    )

    private val standalone12DigitUtrRegex = Regex("""\b(\d{12})\b""")

    private val negativeCurrencyRegex = Regex(
        """(?i)(?:-\s*(?:₹|rs\.?|inr|\$|€|£)\s*|(?:₹|rs\.?|inr|\$|€|£)\s*-\s*)([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )

    private val positiveCurrencyRegex = Regex(
        """(?i)(?:\+\s*(?:₹|rs\.?|inr|\$|€|£)\s*|(?:₹|rs\.?|inr|\$|€|£)\s*\+\s*)([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )

    private val currencyNumberRegex = Regex(
        """(?i)(?:₹|rs\.?|inr|\$|€|£)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )

    private val trailingDrAmountRegex = Regex(
        """(?i)\b([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:dr|debit)\b"""
    )

    private val negativePlainDecimalRegex = Regex(
        """(?<![A-Za-z0-9])-\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)\b"""
    )

    private val plainDecimalRegex = Regex("""\b([0-9][0-9,]*(?:\.[0-9]{1,2})?)\b""")

    private val vpaRegex = Regex("""\b([A-Za-z0-9][A-Za-z0-9._-]{1,40})@([A-Za-z0-9.-]{2,24})\b""")

    private val explicitPaidToRegex = Regex(
        """(?i)\b(?:paid\s+to|sent\s+to|money\s+sent\s+to|payment\s+to|transfer(?:red)?\s+to|merchant\s*[:\-]|recipient\s*[:\-]|payee\s*[:\-])\s+([^\n|]+)"""
    )

    private val headerOrSummaryKeywords = listOf(
        "statement period",
        "statement for",
        "statement generated",
        "generated on",
        "downloaded on",
        "account summary",
        "transaction summary",
        "statement summary",
        "opening balance",
        "closing balance",
        "available balance",
        "total paid",
        "total spent",
        "total debit",
        "total debits",
        "total credit",
        "total credits",
        "total received",
        "total sent",
        "total amount",
        "total transactions",
        "net spent",
        "date & time",
        "date and time",
        "transaction details",
        "paid to / received from",
        "powered by npci",
        "customer support",
        "this is a computer generated",
        "system generated statement"
    )

    private val nonCompletedStatusKeywords = listOf(
        "failed",
        "declined",
        "unsuccessful",
        "pending",
        "processing",
        "cancelled",
        "canceled",
        "reversed",
        "reversal",
        "expired",
        "rejected"
    )

    private val incomingCreditKeywords = listOf(
        "received from",
        "money received",
        "payment received",
        "cashback",
        "reward",
        "refund",
        "credited to your",
        "credited in your",
        "added to wallet",
        "wallet top-up",
        "deposit",
        "interest credited",
        "salary"
    )

    private val explicitDebitKeywords = listOf(
        "debit",
        "debited",
        "paid to",
        "sent to",
        "money sent",
        "payment to",
        "transfer to",
        "transferred to",
        "scan & pay",
        "scan and pay",
        "upi payment",
        "upi pay",
        "bill payment",
        "mobile recharge",
        "recharge",
        "autopay",
        "mandate",
        "purchase",
        "withdrawal",
        "spent",
        "upi/",
        "p2m",
        "p2a"
    )

    private val ownAccountNoisePrefixes = listOf(
        "paid by ",
        "paid from ",
        "debited from ",
        "from bank",
        "bank a/c",
        "a/c ",
        "account ",
        "utr",
        "upi ref",
        "ref no",
        "ref id",
        "txn id",
        "transaction id",
        "order id",
        "rrn"
    )

    fun parseFromUri(
        context: Context,
        uri: Uri,
        password: String = ""
    ): UpiStatementParseOutcome {
        val displayName = resolveDisplayName(context, uri)
        val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
        val rawBytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                // Cap single file read to 16 MB for safe on-device memory usage
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                var total = 0
                while (total < 16 * 1024 * 1024) {
                    val read = input.read(chunk)
                    if (read <= 0) break
                    buffer.write(chunk, 0, read)
                    total += read
                }
                buffer.toByteArray()
            }
        }.getOrNull()

        if (rawBytes == null || rawBytes.isEmpty()) {
            return UpiStatementParseOutcome(
                sourceName = displayName,
                transactions = emptyList(),
                errorMessage = "Could not read the selected file."
            )
        }

        val isPdf = mimeType.contains("pdf", ignoreCase = true) ||
            displayName.endsWith(".pdf", ignoreCase = true) ||
            hasPdfHeader(rawBytes)

        if (isPdf) {
            return parsePdfBytes(
                context = context,
                bytes = rawBytes,
                sourceName = displayName,
                password = password
            )
        }

        val textContent = rawBytes.toString(StandardCharsets.UTF_8)
        val parsed = parseTextOrCsv(textContent, displayName)
        return if (parsed.isEmpty()) {
            UpiStatementParseOutcome(
                sourceName = displayName,
                transactions = emptyList(),
                errorMessage = "No outgoing UPI or debit spends were found in $displayName."
            )
        } else {
            UpiStatementParseOutcome(
                sourceName = displayName,
                transactions = parsed
            )
        }
    }

    fun parsePdfBytes(
        context: Context?,
        bytes: ByteArray,
        sourceName: String = "UPI Statement.pdf",
        password: String = ""
    ): UpiStatementParseOutcome {
        return when (val extracted = PdfStatementTextExtractor.extract(context, bytes, password)) {
            is PdfExtractionResult.PasswordRequired -> {
                UpiStatementParseOutcome(
                    sourceName = sourceName,
                    transactions = emptyList(),
                    isPasswordProtectedPdf = true,
                    errorMessage = if (password.isBlank()) {
                        "This PDF statement is password-protected. Enter the PDF password to unlock and auto-log offline."
                    } else {
                        "Incorrect PDF password. Please try again."
                    }
                )
            }

            is PdfExtractionResult.Failure -> {
                UpiStatementParseOutcome(
                    sourceName = sourceName,
                    transactions = emptyList(),
                    errorMessage = extracted.reason
                )
            }

            is PdfExtractionResult.Success -> {
                val sortedParsed = if (extracted.sortedText.isNotBlank()) {
                    parseTextOrCsv(extracted.sortedText, sourceName)
                } else {
                    emptyList()
                }
                val rawParsed = if (extracted.rawOrderText.isNotBlank() && extracted.rawOrderText != extracted.sortedText) {
                    parseTextOrCsv(extracted.rawOrderText, sourceName)
                } else {
                    emptyList()
                }
                val best = when {
                    sortedParsed.isNotEmpty() && rawParsed.size > sortedParsed.size * 2 -> rawParsed
                    sortedParsed.isNotEmpty() -> sortedParsed
                    else -> rawParsed
                }

                if (best.isEmpty()) {
                    UpiStatementParseOutcome(
                        sourceName = sourceName,
                        transactions = emptyList(),
                        errorMessage = "Read $sourceName, but no outgoing UPI debit spends were matched. Make sure the PDF contains completed payments (not only credits or scanned images)."
                    )
                } else {
                    UpiStatementParseOutcome(
                        sourceName = sourceName,
                        transactions = best
                    )
                }
            }
        }
    }

    fun parseTextOrCsv(rawContent: String, sourceHint: String = "UPI History"): List<ParsedTransaction> {
        val normalized = PdfStatementTextExtractor.normalizeExtractedPdfText(rawContent)
        if (normalized.isEmpty()) return emptyList()

        // 1. Structured CSV / TSV statement parsing
        val csvResults = parseDelimitedStatement(normalized, sourceHint)
        if (csvResults.isNotEmpty()) return deduplicateBatch(csvResults)

        // 2. Date-anchored PDF / UPI statement block parser (Navi Pay, PhonePe, Paytm, GPay, Banks)
        val blockResults = parseDateAnchoredStatement(normalized, sourceHint)
        if (blockResults.isNotEmpty()) return deduplicateBatch(blockResults)

        // 3. Copied UPI history lines parser (handles "Paid to X" appearing before date)
        val historyResults = parseUpiHistoryLines(normalized, sourceHint)
        if (historyResults.isNotEmpty()) return deduplicateBatch(historyResults)

        // 4. Fallback to standard bank SMS / UPI alert batch parser
        val smsResults = TransactionMessageParser.parseMultipleDebitTransactions(normalized)
        return deduplicateBatch(smsResults)
    }

    /**
     * Parses Navi Pay, PhonePe, Paytm, GPay, and Bank PDF statements extracted by PDFTextStripper.
     * Supports both single-line tabular rows and multi-line wrapped rows, plus day-grouped headers.
     */
    private fun parseDateAnchoredStatement(content: String, sourceHint: String): List<ParsedTransaction> {
        val rawLines = content.lines()
            .map { it.replace(Regex("""\s+"""), " ").trim() }
            .filter { it.isNotEmpty() && !isPageNumberLine(it) }
        if (rawLines.isEmpty()) return emptyList()

        val sourceApp = detectStatementSource(sourceHint, rawLines.take(25).joinToString(" "))
        val isRecognizedUpiApp = sourceApp in setOf(
            "Navi Pay", "PhonePe", "Paytm", "GPay", "BHIM UPI", "CRED", "Amazon Pay", "WhatsApp Pay"
        )

        // Group lines into date-anchored blocks
        val blocks = mutableListOf<Pair<Long, MutableList<String>>>()
        var currentBlock: Pair<Long, MutableList<String>>? = null

        for (line in rawLines) {
            if (isHeaderOrSummaryLine(line)) {
                // Close any active block so summary lines at footer don't contaminate the last row
                if (currentBlock != null) {
                    blocks += currentBlock
                    currentBlock = null
                }
                continue
            }

            val dateMatches = inlineDateRegex.findAll(line).toList()
            val isDateRangeHeader = dateMatches.size >= 2 &&
                !hasAnyCurrencyOrAmount(line) &&
                !explicitPaidToRegex.containsMatchIn(line)
            if (isDateRangeHeader) {
                if (currentBlock != null) {
                    blocks += currentBlock
                    currentBlock = null
                }
                continue
            }

            val lineDateMillis = dateMatches.firstOrNull()?.groupValues?.getOrNull(1)
                ?.let { parseDateTimeMillis(it, line) }

            if (lineDateMillis != null) {
                if (currentBlock != null) {
                    blocks += currentBlock
                }
                currentBlock = lineDateMillis to mutableListOf(line)
            } else if (currentBlock != null) {
                // Limit orphan continuation lines per transaction row so footer disclaimers don't pile up
                if (currentBlock.second.size < 16) {
                    currentBlock.second += line
                }
            }
        }
        if (currentBlock != null) {
            blocks += currentBlock
        }

        val parsed = mutableListOf<ParsedTransaction>()
        for ((dateMillis, blockLines) in blocks) {
            val subBlocks = splitGroupedDayBlockIfNeeded(blockLines)
            for (subLines in subBlocks) {
                parseStatementBlock(
                    blockLines = subLines,
                    anchorDateMillis = dateMillis,
                    sourceApp = sourceApp,
                    isRecognizedUpiApp = isRecognizedUpiApp
                )?.let { parsed += it }
            }
        }

        return parsed
    }

    /**
     * Handles statements that print a standalone date header (e.g. "02 Dec 2026") followed by
     * multiple transactions on that day, each with its own merchant/amount/time.
     */
    private fun splitGroupedDayBlockIfNeeded(blockLines: List<String>): List<List<String>> {
        if (blockLines.size <= 2) return listOf(blockLines)

        val firstLine = blockLines.first()
        val firstLineWithoutDate = firstLine
            .replace(inlineDateRegex, "")
            .replace(Regex("""(?i)\b(?:mon|tue|wed|thu|fri|sat|sun)[a-z]*\b"""), "")
            .trim(' ', ',', '-', '|', '•', ':')

        val remaining = blockLines.drop(1)
        val amountLineCount = remaining.count { hasExplicitCurrencyOrSignedAmount(it) }
        val paidHeaderCount = remaining.count {
            val l = it.lowercase(Locale.US)
            l.startsWith("paid to ") || l.startsWith("sent to ") ||
                l.startsWith("received from ") || l.startsWith("money received") ||
                l.startsWith("money sent") || l.startsWith("payment to ")
        }

        // Only split if first line was purely a date heading AND there are multiple transactions underneath
        if (firstLineWithoutDate.length > 6 || (amountLineCount < 2 && paidHeaderCount < 2)) {
            return listOf(blockLines)
        }

        val subBlocks = mutableListOf<MutableList<String>>()
        var active = mutableListOf<String>()
        for (line in remaining) {
            val lower = line.lowercase(Locale.US)
            val startsNewEntry = lower.startsWith("paid to ") || lower.startsWith("sent to ") ||
                lower.startsWith("received from ") || lower.startsWith("money received") ||
                lower.startsWith("money sent") || lower.startsWith("payment to ") ||
                (active.isNotEmpty() && active.any { hasExplicitCurrencyOrSignedAmount(it) } &&
                    (hasExplicitCurrencyOrSignedAmount(line) || inlineTimeRegex.containsMatchIn(line)))

            if (startsNewEntry && active.isNotEmpty()) {
                subBlocks += active
                active = mutableListOf(line)
            } else {
                active += line
            }
        }
        if (active.isNotEmpty()) {
            subBlocks += active
        }
        return subBlocks
    }

    private fun parseStatementBlock(
        blockLines: List<String>,
        anchorDateMillis: Long,
        sourceApp: String,
        isRecognizedUpiApp: Boolean
    ): ParsedTransaction? {
        val joined = blockLines.joinToString(" | ")
        val lower = joined.lowercase(Locale.US)

        // 1. Reject failed / pending / reversed / cancelled rows
        if (nonCompletedStatusKeywords.any { keyword ->
                Regex("""\b${Regex.escape(keyword)}\b""").containsMatchIn(lower)
            }
        ) {
            return null
        }

        // 2. Reject summary / balance rows that slipped into a block
        if (headerOrSummaryKeywords.any { lower.contains(it) }) {
            return null
        }

        // 3. Detect debit vs credit intent
        val hasNegativeAmount = negativeCurrencyRegex.containsMatchIn(joined) ||
            negativePlainDecimalRegex.containsMatchIn(joined)
        val hasPositiveCreditAmount = positiveCurrencyRegex.containsMatchIn(joined) && !hasNegativeAmount
        val hasExplicitCreditWord = lower.contains("upi/cr") ||
            Regex("""\b(?:credit|credited|cr)\b""").containsMatchIn(lower)
        val hasIncomingPhrase = incomingCreditKeywords.any { lower.contains(it) }
        val hasExplicitDebitWord = Regex("""\b(?:debit|debited|dr|paid|sent)\b""").containsMatchIn(lower) ||
            explicitDebitKeywords.any { lower.contains(it) }

        if (hasPositiveCreditAmount || hasIncomingPhrase) {
            return null
        }
        if (hasExplicitCreditWord && !hasNegativeAmount && !lower.contains("paid to") &&
            !lower.contains("sent to") && !lower.contains("debit") && !lower.contains("debited")
        ) {
            return null
        }

        // 4. Extract amount
        val amount = extractStatementAmount(joined) ?: return null
        if (amount <= 0.0 || amount > 10_000_000.0) return null

        // 5. Require either explicit debit signal OR recognized UPI statement row with recipient/UTR/currency
        val refId = extractReferenceId(joined)
        val merchant = extractBlockMerchant(blockLines, sourceApp)
        val hasSpecificMerchant = merchant != "$sourceApp Spend"
        val hasCurrencySymbol = currencyNumberRegex.containsMatchIn(joined) || hasNegativeAmount

        val looksLikeValidUpiRow = isRecognizedUpiApp &&
            hasCurrencySymbol &&
            (hasSpecificMerchant || refId != null || lower.contains("success") || lower.contains("completed"))

        if (!hasNegativeAmount && !hasExplicitDebitWord && !looksLikeValidUpiRow) {
            return null
        }

        // 6. Refine timestamp with any time-of-day found in the block (e.g., "04:15 PM" on line 2)
        val finalMillis = applyTimeIfPresent(anchorDateMillis, joined)
        val dayKey = todayDayKey(finalMillis)

        val paymentMode = when {
            lower.contains("credit card") -> "Credit Card"
            lower.contains("debit card") -> "Debit Card"
            lower.contains("card") && !lower.contains("upi") -> "Card"
            else -> "UPI"
        }

        return ParsedTransaction(
            amount = amount,
            merchant = merchant,
            category = TransactionMessageParser.classifyCategory("$merchant $joined"),
            sourceLabel = sourceApp,
            paymentMode = paymentMode,
            referenceId = refId,
            rawSnippet = joined.take(150),
            dayKey = dayKey,
            occurredAtMillis = finalMillis
        )
    }

    private fun extractBlockMerchant(blockLines: List<String>, sourceApp: String): String {
        val joined = blockLines.joinToString("\n")

        // 1. Explicit "Paid to X", "Sent to X", "Merchant: X", etc.
        val explicitMatch = explicitPaidToRegex.find(joined)
        if (explicitMatch != null) {
            val candidate = sanitizeMerchantFragment(explicitMatch.groupValues[1])
            if (candidate != null) return candidate
        }

        // 2. Bank UPI slash format ("UPI/DR/433612345678/ZOMATO/HDFC/...") — requires at least 2 slashes
        for (line in blockLines) {
            val slashWithoutDates = line.replace(inlineDateRegex, " ")
            if (slashWithoutDates.count { it == '/' } >= 2) {
                val slashName = extractSlashNarrationMerchant(slashWithoutDates)
                if (slashName != null) return slashName
            }
        }

        // 3. Dedicated name line in a multi-line Navi Pay / PhonePe / Paytm row
        for (line in blockLines) {
            val lower = line.lowercase(Locale.US)
            if (ownAccountNoisePrefixes.any { lower.startsWith(it) }) continue
            if (isPureMetaLine(line)) continue

            val stripped = sanitizeMerchantFragment(line)
            if (stripped != null) return stripped
        }

        // 4. VPA username fallback (e.g. "rahul.sharma@naviaxis" -> "Rahul Sharma")
        val vpaMatch = vpaRegex.find(joined)
        if (vpaMatch != null) {
            val userPart = vpaMatch.groupValues[1]
                .replace(Regex("""[._-]+"""), " ")
                .replace(Regex("""\d{6,}"""), "")
                .replace(Regex("""\s+"""), " ")
                .trim()
            if (userPart.length in 2..32 && userPart.any { it.isLetter() }) {
                return TransactionMessageParser.prettifyMerchantName(userPart)
            }
        }

        return "$sourceApp Spend"
    }

    private fun sanitizeMerchantFragment(raw: String): String? {
        var text = raw.trim()
        // Cut off trailing "Paid by HDFC Bank..." or "Debited from..." or "UTR..."
        text = text.replace(
            Regex("""(?i)\b(?:paid\s+by|paid\s+from|debited\s+from|utr(?:\s*no\.?)?|upi\s*ref|ref\s*no\.?|txn\s*id|transaction\s*id|order\s*id|rrn)\b.*$"""),
            " "
        )
        text = text
            .replace(inlineDateRegex, " ")
            .replace(inlineTimeRegex, " ")
            .replace(negativeCurrencyRegex, " ")
            .replace(positiveCurrencyRegex, " ")
            .replace(currencyNumberRegex, " ")
            .replace(trailingDrAmountRegex, " ")
            .replace(Regex("""(?i)\bupi/[A-Za-z0-9]{6,24}\b"""), " ")
            .replace(refIdRegex, " ")
            .replace(standalone12DigitUtrRegex, " ")
            .replace(vpaRegex, " ")
            .replace(
                Regex("""(?i)\b(?:paid\s+to|sent\s+to|money\s+sent\s+to|payment\s+to|transfer(?:red)?\s+to|money\s+sent|scan\s*&\s*pay|scan\s+and\s+pay|upi\s+payment|upi\s+pay|navi\s+upi|navi\s+pay|phonepe|paytm|gpay|google\s+pay|bhim|debit|debited|dr|paid|sent|upi|success|successful|completed|complete|done|processed|verified|from|a/c|account|xx\d+|\*+\d+)\b"""),
                " "
            )
            .replace(Regex("""[|_•]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', '-', ':', '.', ',', '/', '(', ')', '#', '*')

        // Strip trailing standalone decimal amount if one remained without currency symbol
        text = text.replace(Regex("""\s+[+-]?\d[\d,]*(?:\.\d{1,2})?$"""), "").trim(' ', '-', ':', '.', ',')

        if (text.length !in 2..40) return null
        if (!text.any { it.isLetter() }) return null
        val lower = text.lowercase(Locale.US)
        if (lower in setOf(
                "navi", "upi", "bank", "payment", "transfer", "debit", "credit",
                "success", "completed", "paid", "sent", "to", "from", "inr", "rs",
                "self", "online", "mobile", "bill", "statement"
            )
        ) {
            return null
        }
        return TransactionMessageParser.prettifyMerchantName(text)
    }

    private fun extractSlashNarrationMerchant(text: String): String? {
        val parts = text.split("/").map { it.trim() }.filter { it.isNotEmpty() }
        val bestPart = parts.firstOrNull { part ->
            val pLower = part.lowercase(Locale.US)
            part.length in 3..34 &&
                part.any { it.isLetter() } &&
                !part.all { it.isDigit() } &&
                pLower !in setOf(
                    "upi", "dr", "cr", "p2m", "p2a", "imps", "neft", "rtgs",
                    "pos", "atm", "in", "pay", "payment", "navi", "debit", "success", "completed"
                ) &&
                !pLower.startsWith("hdfc") && !pLower.startsWith("sbi") &&
                !pLower.startsWith("icic") && !pLower.startsWith("axis") &&
                !pLower.startsWith("utib") && !pLower.startsWith("kkbk") &&
                !pLower.startsWith("yesb") && !pLower.startsWith("cnrb") &&
                !pLower.contains("@") &&
                !inlineDateRegex.containsMatchIn(part)
        }
        return bestPart?.let { sanitizeMerchantFragment(it) }
    }

    private fun isPureMetaLine(line: String): Boolean {
        val stripped = line
            .replace(inlineDateRegex, " ")
            .replace(inlineTimeRegex, " ")
            .replace(negativeCurrencyRegex, " ")
            .replace(positiveCurrencyRegex, " ")
            .replace(currencyNumberRegex, " ")
            .replace(trailingDrAmountRegex, " ")
            .replace(refIdRegex, " ")
            .replace(standalone12DigitUtrRegex, " ")
            .replace(vpaRegex, " ")
            .replace(
                Regex("""(?i)\b(?:debit|debited|credit|credited|dr|cr|success|successful|completed|complete|done|processed|upi|navi\s+upi|navi\s+pay|paid|sent|money\s+sent|upi\s+payment|scan\s*&\s*pay|utr|ref|txn|transaction|id|no)\b"""),
                " "
            )
            .replace(Regex("""[\s,.:;|/\-+•*()\[\]₹$€£0-9]+"""), "")
        return stripped.length < 2
    }

    private fun extractStatementAmount(text: String): Double? {
        // 1. Explicit negative currency amount ("-₹245.00" or "₹ -245.00")
        negativeCurrencyRegex.find(text)?.groupValues?.getOrNull(1)
            ?.replace(",", "")?.toDoubleOrNull()
            ?.takeIf { it > 0.0 }
            ?.let { return it }

        // 2. Explicit currency amount not preceded by "+" and not part of a balance phrase
        val withoutBalance = stripTrailingBalanceSegment(text)
        val currencyMatches = currencyNumberRegex.findAll(withoutBalance).toList()
        for (m in currencyMatches) {
            val prefixStart = (m.range.first - 3).coerceAtLeast(0)
            val prefix = withoutBalance.substring(prefixStart, m.range.first)
            if (prefix.contains('+')) continue
            val value = m.groupValues.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
            if (value != null && value > 0.0) return value
        }

        // 3. Trailing "245.00 Dr" / "245.00 DEBIT"
        trailingDrAmountRegex.find(withoutBalance)?.groupValues?.getOrNull(1)
            ?.replace(",", "")?.toDoubleOrNull()
            ?.takeIf { it > 0.0 }
            ?.let { return it }

        // 4. Negative plain decimal ("-245.00" or "-500")
        val sanitized = withoutBalance
            .replace(inlineDateRegex, " ")
            .replace(inlineTimeRegex, " ")
            .replace(refIdRegex, " ")
            .replace(standalone12DigitUtrRegex, " ")
            .replace(vpaRegex, " ")
            .replace(Regex("""(?i)\b(?:xx|x{2,}|\*{2,})\d{2,6}\b"""), " ")

        negativePlainDecimalRegex.find(sanitized)?.groupValues?.getOrNull(1)
            ?.let { raw ->
                val v = raw.replace(",", "").toDoubleOrNull()
                if (v != null && v in 1.0..1_000_000.0 && raw.length <= 10) return v
            }

        // 5. Fallback plain decimal (e.g., bank statement withdrawal column "245.00 14,520.50")
        // Take the FIRST decimal candidate (withdrawal), never the trailing closing balance.
        val decimalCandidates = plainDecimalRegex.findAll(sanitized)
            .mapNotNull { m ->
                val raw = m.groupValues[1]
                val digitsOnly = raw.replace(",", "").replace(".", "")
                if (digitsOnly.length >= 9) return@mapNotNull null // skip phone/UTR numbers
                val v = raw.replace(",", "").toDoubleOrNull() ?: return@mapNotNull null
                if (v in 1.0..1_000_000.0 && (raw.contains('.') || v !in 1990.0..2099.0)) v else null
            }
            .toList()
        return decimalCandidates.firstOrNull()
    }

    private fun stripTrailingBalanceSegment(text: String): String {
        val lower = text.lowercase(Locale.US)
        val balIdx = listOf("closing bal", "avl bal", "avbl bal", "avail bal", "bal:", "balance")
            .map { lower.indexOf(it) }
            .filter { it > 4 }
            .minOrNull()
        return if (balIdx != null) text.substring(0, balIdx) else text
    }

    private fun parseDelimitedStatement(content: String, sourceHint: String): List<ParsedTransaction> {
        val lines = content.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size < 2) return emptyList()

        val delimiter = detectDelimiter(lines.take(12))
        if (delimiter == null) return emptyList()

        // Find the header row (within first 18 rows — Indian bank CSVs often have account metadata above headers)
        var headerIndex = -1
        var dateCol = -1
        var descCol = -1
        var debitCol = -1
        var creditCol = -1
        var amountCol = -1
        var typeCol = -1
        var refCol = -1
        var statusCol = -1

        for (idx in 0 until minOf(18, lines.size)) {
            val cols = splitDelimitedRow(lines[idx], delimiter).map { it.trim().lowercase(Locale.US) }
            if (cols.size < 3) continue
            val dIdx = cols.indexOfFirst { it.contains("date") || it.contains("time") }
            val descIdx = cols.indexOfFirst {
                it.contains("narration") || it.contains("description") || it.contains("particular") ||
                    it.contains("merchant") || it.contains("payee") || it.contains("recipient") ||
                    it.contains("detail") || it.contains("name") || it.contains("paid to") ||
                    it.contains("sent to") || it.contains("to/from") || it.contains("remark") ||
                    it.contains("activity")
            }
            val debIdx = cols.indexOfFirst {
                it.contains("debit") || it.contains("withdrawal") || it.contains("dr amt") ||
                    it == "dr" || it.contains("paid") || it.contains("spent")
            }
            val credIdx = cols.indexOfFirst {
                it.contains("credit") || it.contains("deposit") || it.contains("cr amt") || it == "cr"
            }
            val amtIdx = cols.indexOfFirst {
                it == "amount" || it.contains("amount") || it.contains("value") || it.contains("inr") || it.contains("rs")
            }
            val tIdx = cols.indexOfFirst {
                it == "type" || it.contains("dr/cr") || it.contains("cr/dr") ||
                    it.contains("transaction type") || it.contains("txn type")
            }
            val rIdx = cols.indexOfFirst {
                it.contains("utr") || it.contains("ref") || it.contains("transaction id") || it.contains("txn id")
            }
            val sIdx = cols.indexOfFirst { it.contains("status") }

            val hasMoneyCol = debIdx >= 0 || amtIdx >= 0
            if (hasMoneyCol && (dIdx >= 0 || descIdx >= 0)) {
                headerIndex = idx
                dateCol = dIdx
                descCol = descIdx
                debitCol = debIdx
                creditCol = credIdx
                amountCol = amtIdx
                typeCol = tIdx
                refCol = rIdx
                statusCol = sIdx
                break
            }
        }

        if (headerIndex < 0) return emptyList()

        val sourceApp = detectStatementSource(sourceHint, lines.take(headerIndex + 1).joinToString(" "))
        val parsed = mutableListOf<ParsedTransaction>()

        for (i in (headerIndex + 1) until lines.size) {
            val cols = splitDelimitedRow(lines[i], delimiter)
            if (cols.size < 2) continue

            val statusVal = statusCol.takeIf { it in cols.indices }?.let { cols[it].lowercase(Locale.US) }.orEmpty()
            if (nonCompletedStatusKeywords.any { statusVal.contains(it) }) {
                continue
            }

            val rawDesc = descCol.takeIf { it in cols.indices }?.let { cols[it].trim() }
                ?: cols.joinToString(" ")
            val descLower = rawDesc.lowercase(Locale.US)
            if (headerOrSummaryKeywords.any { descLower.contains(it) }) {
                continue
            }

            val typeVal = typeCol.takeIf { it in cols.indices }?.let { cols[it].trim().lowercase(Locale.US) }.orEmpty()
            val debitAmount = debitCol.takeIf { it in cols.indices }?.let { parseNumericAmount(cols[it]) }
            val creditAmount = creditCol.takeIf { it in cols.indices }?.let { parseNumericAmount(cols[it]) }
            val genericAmount = amountCol.takeIf { it in cols.indices }?.let { parseNumericAmount(cols[it], allowNegative = true) }

            val finalAmount: Double = when {
                debitCol >= 0 -> {
                    val d = debitAmount ?: 0.0
                    if (d <= 0.0) continue
                    d
                }
                else -> {
                    val amt = genericAmount ?: continue
                    val isExplicitCredit = typeVal == "cr" || typeVal.contains("credit") ||
                        typeVal.contains("received") || typeVal.contains("refund") ||
                        typeVal.contains("cashback") ||
                        (creditAmount != null && creditAmount > 0.0 && amt == creditAmount)
                    val isExplicitDebit = typeVal == "dr" || typeVal.contains("debit") ||
                        typeVal.contains("paid") || typeVal.contains("sent") ||
                        typeVal.contains("purchase") || typeVal.contains("transfer") ||
                        amt < 0.0 ||
                        descLower.contains("paid to") || descLower.contains("sent to") ||
                        descLower.contains("upi/") || descLower.contains("pos ")

                    if (isExplicitCredit) continue
                    if (typeCol >= 0 && typeVal.isNotBlank() && !isExplicitDebit) continue
                    if (incomingCreditKeywords.any { descLower.contains(it) }) continue
                    kotlin.math.abs(amt)
                }
            }

            if (finalAmount <= 0.0 || finalAmount > 10_000_000.0) continue

            val rawDate = dateCol.takeIf { it in cols.indices }?.let { cols[it].trim() }.orEmpty()
            val parsedDateMillis = parseDateTimeMillis(rawDate, rawDate)
            val dayKey = parsedDateMillis?.let { todayDayKey(it) }

            val rawRef = refCol.takeIf { it in cols.indices }?.let { cols[it].trim() }
                ?.takeIf { it.length >= 6 && !it.equals("na", ignoreCase = true) }
                ?: extractReferenceId(rawDesc)

            val merchant = extractBlockMerchant(listOf(rawDesc), sourceApp)
            val category = TransactionMessageParser.classifyCategory("$merchant $rawDesc")

            parsed += ParsedTransaction(
                amount = finalAmount,
                merchant = merchant,
                category = category,
                sourceLabel = sourceApp,
                paymentMode = if (descLower.contains("card") && !descLower.contains("upi")) "Card" else "UPI",
                referenceId = rawRef,
                rawSnippet = rawDesc.take(140),
                dayKey = dayKey,
                occurredAtMillis = parsedDateMillis
            )
        }

        return parsed
    }

    /**
     * Parses copied UPI history blocks where "Paid to Swiggy" appears BEFORE the date/amount:
     *   Paid to Swiggy
     *   ₹320
     *   02 Dec 2026
     */
    private fun parseUpiHistoryLines(content: String, sourceHint: String): List<ParsedTransaction> {
        val lines = content.lines().map { it.replace(Regex("""\s+"""), " ").trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()

        val sourceApp = detectStatementSource(sourceHint, lines.take(12).joinToString(" "))
        val results = mutableListOf<ParsedTransaction>()

        var currentDateMillis: Long? = null
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val lower = line.lowercase(Locale.US)

            if (isHeaderOrSummaryLine(line)) {
                i++
                continue
            }

            val lineDate = inlineDateRegex.find(line)?.groupValues?.getOrNull(1)?.let { parseDateTimeMillis(it, line) }
            if (lineDate != null) {
                currentDateMillis = lineDate
            }

            val looksLikePaidHeader = lower.startsWith("paid to ") ||
                lower.startsWith("sent to ") ||
                lower.startsWith("money sent to ") ||
                lower.startsWith("payment to ") ||
                lower.startsWith("transfer to ") ||
                lower.contains(" paid to ") ||
                lower.contains(" sent to ")

            if (looksLikePaidHeader) {
                val windowLines = mutableListOf(line)
                var lookAhead = 1
                while (lookAhead <= 4 && i + lookAhead < lines.size) {
                    val next = lines[i + lookAhead]
                    val nextLower = next.lowercase(Locale.US)
                    if (nextLower.startsWith("paid to ") || nextLower.startsWith("sent to ") ||
                        nextLower.startsWith("received from ") || nextLower.startsWith("money received") ||
                        isHeaderOrSummaryLine(next)
                    ) {
                        break
                    }
                    windowLines += next
                    lookAhead++
                }
                val window = windowLines.joinToString(" | ")
                val windowLower = window.lowercase(Locale.US)
                val failed = nonCompletedStatusKeywords.any {
                    Regex("""\b${Regex.escape(it)}\b""").containsMatchIn(windowLower)
                }
                if (!failed && !positiveCurrencyRegex.containsMatchIn(window)) {
                    val amount = extractStatementAmount(window)
                    if (amount != null && amount > 0.0) {
                        val rawDateMillis = inlineDateRegex.find(window)?.groupValues?.getOrNull(1)
                            ?.let { parseDateTimeMillis(it, window) }
                            ?: currentDateMillis
                        val finalMillis = rawDateMillis?.let { applyTimeIfPresent(it, window) }
                        val merchant = extractBlockMerchant(windowLines, sourceApp)
                        val ref = extractReferenceId(window)
                        results += ParsedTransaction(
                            amount = amount,
                            merchant = merchant,
                            category = TransactionMessageParser.classifyCategory("$merchant $window"),
                            sourceLabel = sourceApp,
                            paymentMode = "UPI",
                            referenceId = ref,
                            rawSnippet = window.take(140),
                            dayKey = finalMillis?.let { todayDayKey(it) },
                            occurredAtMillis = finalMillis
                        )
                    }
                }
                i++
                continue
            }

            val hasDebitTag = (lower.contains(" debit") || lower.contains(" dr ") ||
                lower.endsWith(" dr") || lower.contains("upi/dr") || lower.contains("debited") ||
                negativeCurrencyRegex.containsMatchIn(line)) && !lower.contains("upi/cr")
            if (hasDebitTag && (lineDate != null || currencyNumberRegex.containsMatchIn(line))) {
                val failed = nonCompletedStatusKeywords.any {
                    Regex("""\b${Regex.escape(it)}\b""").containsMatchIn(lower)
                }
                val credit = incomingCreditKeywords.any { lower.contains(it) } ||
                    positiveCurrencyRegex.containsMatchIn(line) ||
                    Regex("""\b(?:credit|credited|cr)\b""").containsMatchIn(lower)
                if (!failed && !credit) {
                    val amount = extractStatementAmount(line)
                    if (amount != null && amount > 0.0) {
                        val ref = extractReferenceId(line)
                        val merchant = extractBlockMerchant(listOf(line), sourceApp)
                        val ts = (lineDate ?: currentDateMillis)?.let { applyTimeIfPresent(it, line) }
                        results += ParsedTransaction(
                            amount = amount,
                            merchant = merchant,
                            category = TransactionMessageParser.classifyCategory("$merchant $line"),
                            sourceLabel = sourceApp,
                            paymentMode = "UPI",
                            referenceId = ref,
                            rawSnippet = line.take(140),
                            dayKey = ts?.let { todayDayKey(it) },
                            occurredAtMillis = ts
                        )
                    }
                }
            }

            i++
        }

        return results
    }

    private fun isHeaderOrSummaryLine(line: String): Boolean {
        val lower = line.lowercase(Locale.US)
        if (headerOrSummaryKeywords.any { lower.contains(it) }) return true
        // Skip pure table header lines like "Date Details Amount" or "Date | Paid To | Type | Amount"
        val hasDateWord = Regex("""\bdate\b""").containsMatchIn(lower)
        val hasAmountWord = Regex("""\b(?:amount|debit|credit|status|utr)\b""").containsMatchIn(lower)
        if (hasDateWord && hasAmountWord && !hasAnyCurrencyOrAmount(line) && !inlineDateRegex.containsMatchIn(line)) {
            return true
        }
        return false
    }

    private fun isPageNumberLine(line: String): Boolean {
        return Regex("""(?i)^page\s+\d+(?:\s+of\s+\d+)?$""").matches(line.trim())
    }

    private fun hasExplicitCurrencyOrSignedAmount(text: String): Boolean {
        return currencyNumberRegex.containsMatchIn(text) ||
            negativeCurrencyRegex.containsMatchIn(text) ||
            positiveCurrencyRegex.containsMatchIn(text) ||
            negativePlainDecimalRegex.containsMatchIn(text)
    }

    private fun hasAnyCurrencyOrAmount(text: String): Boolean {
        return hasExplicitCurrencyOrSignedAmount(text) || trailingDrAmountRegex.containsMatchIn(text)
    }

    private fun extractReferenceId(text: String): String? {
        return refIdRegex.find(text)?.groupValues?.getOrNull(1)
            ?: standalone12DigitUtrRegex.find(text)?.groupValues?.getOrNull(1)
    }

    private fun parseNumericAmount(raw: String, allowNegative: Boolean = false): Double? {
        val cleaned = raw
            .replace("₹", "")
            .replace("Rs.", "", ignoreCase = true)
            .replace("Rs", "", ignoreCase = true)
            .replace("INR", "", ignoreCase = true)
            .replace("$", "")
            .replace("€", "")
            .replace("£", "")
            .replace(",", "")
            .replace(" ", "")
            .trim()
        if (cleaned.isEmpty() || cleaned == "-" || cleaned == "--") return null
        val value = cleaned.toDoubleOrNull() ?: return null
        return if (allowNegative) value else value.takeIf { it > 0.0 }
    }

    internal fun parseDateTimeMillis(rawDate: String, contextLine: String = rawDate): Long? {
        val cleaned = rawDate
            .replace(Regex("""(?i)(\d{1,2})(?:st|nd|rd|th)\b"""), "$1")
            .replace("'", " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (cleaned.length < 6) return null

        val dateToken = inlineDateRegex.find(cleaned)?.groupValues?.getOrNull(1)
            ?.replace(Regex("""(?i)(\d{1,2})(?:st|nd|rd|th)\b"""), "$1")
            ?.replace("'", " ")
            ?.replace(Regex("""\s+"""), " ")
            ?.trim()
            ?: cleaned.substringBefore(" ")

        // Normalize "Sept" to "Sep" for Java SimpleDateFormat compatibility
        val normalizedToken = dateToken.replace(Regex("""(?i)\bsept\b"""), "Sep")
        val normalizedCleaned = cleaned.replace(Regex("""(?i)\bsept\b"""), "Sep")

        for (pattern in dateFormats) {
            val fmt = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
            val parsed: Date? = runCatching { fmt.parse(normalizedToken) }.getOrNull()
                ?: runCatching { fmt.parse(normalizedCleaned) }.getOrNull()
            if (parsed != null) {
                val cal = Calendar.getInstance().apply {
                    time = parsed
                    if (get(Calendar.YEAR) < 100) {
                        add(Calendar.YEAR, 2000)
                    }
                    set(Calendar.HOUR_OF_DAY, 12)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val year = cal.get(Calendar.YEAR)
                if (year in 2015..2040) {
                    return applyTimeIfPresent(cal.timeInMillis, contextLine)
                }
            }
        }
        return null
    }

    private fun applyTimeIfPresent(baseMillis: Long, text: String): Long {
        val timeMatch = inlineTimeRegex.find(text) ?: return baseMillis
        val rawHour = timeMatch.groupValues[1].toIntOrNull() ?: return baseMillis
        val minute = timeMatch.groupValues[2].toIntOrNull() ?: return baseMillis
        val amPm = timeMatch.groupValues.getOrNull(3)?.lowercase(Locale.US).orEmpty()

        val hour24 = when {
            amPm == "pm" && rawHour in 1..11 -> rawHour + 12
            amPm == "am" && rawHour == 12 -> 0
            amPm.isEmpty() && rawHour in 0..23 -> rawHour
            amPm.isNotEmpty() && rawHour in 1..12 -> rawHour
            else -> return baseMillis
        }

        return Calendar.getInstance().apply {
            timeInMillis = baseMillis
            set(Calendar.HOUR_OF_DAY, hour24)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun hasPdfHeader(bytes: ByteArray): Boolean {
        val scanLimit = minOf(bytes.size - 4, 1024)
        for (i in 0..scanLimit) {
            if (bytes[i] == '%'.code.toByte() &&
                bytes[i + 1] == 'P'.code.toByte() &&
                bytes[i + 2] == 'D'.code.toByte() &&
                bytes[i + 3] == 'F'.code.toByte()
            ) {
                return true
            }
        }
        return false
    }

    private fun detectDelimiter(sampleLines: List<String>): Char? {
        val commaCount = sampleLines.sumOf { it.count { ch -> ch == ',' } }
        val tabCount = sampleLines.sumOf { it.count { ch -> ch == '\t' } }
        val semiCount = sampleLines.sumOf { it.count { ch -> ch == ';' } }
        return when {
            commaCount >= sampleLines.size && commaCount >= tabCount && commaCount >= semiCount -> ','
            tabCount >= sampleLines.size && tabCount >= semiCount -> '\t'
            semiCount >= sampleLines.size -> ';'
            else -> null
        }
    }

    private fun splitDelimitedRow(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    result += current.toString().trim()
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result += current.toString().trim()
        return result
    }

    internal fun detectStatementSource(fileName: String, headerText: String): String {
        val combined = "$fileName $headerText".lowercase(Locale.US)
        return when {
            combined.contains("navi pay") || combined.contains("navipay") ||
                combined.contains("navi upi") || combined.contains("@naviaxis") ||
                combined.contains("navi technologies") || combined.contains("navi finserv") ||
                Regex("""\bnavi\b""").containsMatchIn(combined) -> "Navi Pay"
            combined.contains("phonepe") -> "PhonePe"
            combined.contains("paytm") -> "Paytm"
            combined.contains("gpay") || combined.contains("google pay") || combined.contains("takeout") -> "GPay"
            combined.contains("bhim") -> "BHIM UPI"
            combined.contains("cred") -> "CRED"
            combined.contains("amazon") -> "Amazon Pay"
            combined.contains("whatsapp") -> "WhatsApp Pay"
            combined.contains("hdfc") -> "HDFC"
            combined.contains("sbi") -> "SBI"
            combined.contains("icici") -> "ICICI"
            combined.contains("axis") -> "Axis"
            combined.contains("kotak") -> "Kotak"
            combined.contains("idfc") -> "IDFC"
            combined.contains("indusind") -> "IndusInd"
            combined.contains("yes bank") -> "Yes Bank"
            combined.contains("pnb") -> "PNB"
            combined.contains("canara") -> "Canara"
            combined.contains("slice") -> "Slice"
            else -> "UPI History"
        }
    }

    private fun deduplicateBatch(items: List<ParsedTransaction>): List<ParsedTransaction> {
        val seen = mutableSetOf<String>()
        val unique = mutableListOf<ParsedTransaction>()
        for (item in items) {
            val minuteBucket = item.occurredAtMillis?.div(60_000L)?.toString() ?: "none"
            val key = item.referenceId?.lowercase(Locale.US)
                ?: "${item.dayKey ?: "today"}|$minuteBucket|${String.format(Locale.US, "%.2f", item.amount)}|${item.merchant.lowercase(Locale.US)}"
            if (seen.add(key)) {
                unique += item
            }
        }
        return unique
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "UPI Statement" } ?: "UPI Statement"
    }
}
