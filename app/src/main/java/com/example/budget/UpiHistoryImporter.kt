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
import java.util.zip.Inflater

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
 * - Never asks for UPI PINs, bank credentials, or OTPs; strips account digits and rejects incoming
 *   credits/refunds/failed payments automatically.
 *
 * Supports:
 * - CSV / TSV exports from PhonePe, Paytm, Google Pay / Takeout, HDFC, SBI, ICICI, Axis, Kotak.
 * - Unencrypted text-based PDF statements (PhonePe / Paytm / Bank PDF) via pure-Kotlin FlateDecode.
 * - Plain text / multi-line copied UPI history blocks from GPay, PhonePe, Paytm, BHIM, CRED.
 */
object UpiHistoryImporter {

    private val dateFormats = listOf(
        "yyyy-MM-dd",
        "dd-MM-yyyy",
        "dd/MM/yyyy",
        "dd.MM.yyyy",
        "MM/dd/yyyy",
        "dd-MM-yy",
        "dd/MM/yy",
        "dd MMM yyyy",
        "dd MMM, yyyy",
        "MMM dd, yyyy",
        "dd-MMM-yyyy",
        "dd-MMM-yy",
        "d MMM yyyy",
        "d MMM, yyyy",
        "yyyy/MM/dd"
    )

    private val inlineDateRegex = Regex(
        """\b(\d{4}[-/]\d{2}[-/]\d{2}|\d{1,2}[-/.]\d{1,2}[-/.]\d{2,4}|\d{1,2}\s+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*[,\s]+\d{2,4}|(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\s+\d{1,2}[,\s]+\d{2,4})\b""",
        RegexOption.IGNORE_CASE
    )

    private val refIdRegex = Regex(
        """(?i)\b(?:utr|ref(?:\s*no\.?|\s*id|#)?|rrn|txn(?:\s*id)?|transaction\s*id)[\s:.-]*([A-Za-z0-9]{6,22})\b"""
    )

    private val standalone12DigitUtrRegex = Regex("""\b(\d{12})\b""")

    private val currencyNumberRegex = Regex(
        """(?i)(?:₹|rs\.?|inr|\$|€|£)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )

    private val plainDecimalRegex = Regex("""\b([0-9][0-9,]*(?:\.[0-9]{1,2})?)\b""")

    private val rejectRowKeywords = listOf(
        "credit", "received from", "cashback", "refund", "failed", "declined",
        "pending", "cancelled", "canceled", "opening balance", "closing balance",
        "total debit", "total credit", "statement summary", "reversed"
    )

    fun parseFromUri(context: Context, uri: Uri): UpiStatementParseOutcome {
        val displayName = resolveDisplayName(context, uri)
        val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
        val rawBytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                // Cap single file read to 12 MB for safe memory usage
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                var total = 0
                while (total < 12 * 1024 * 1024) {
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
            (rawBytes.size >= 4 &&
                rawBytes[0] == '%'.code.toByte() &&
                rawBytes[1] == 'P'.code.toByte() &&
                rawBytes[2] == 'D'.code.toByte() &&
                rawBytes[3] == 'F'.code.toByte())

        if (isPdf) {
            return parsePdfBytes(rawBytes, displayName)
        }

        val textContent = rawBytes.toString(StandardCharsets.UTF_8)
        val parsed = parseTextOrCsv(textContent, displayName)
        return if (parsed.isEmpty()) {
            UpiStatementParseOutcome(
                sourceName = displayName,
                transactions = emptyList(),
                errorMessage = "No outgoing UPI or debit spends were found in $displayName. Make sure the file is a CSV/TXT statement or copied UPI history."
            )
        } else {
            UpiStatementParseOutcome(
                sourceName = displayName,
                transactions = parsed
            )
        }
    }

    fun parseTextOrCsv(rawContent: String, sourceHint: String = "UPI History"): List<ParsedTransaction> {
        val normalized = rawContent
            .replace("\uFEFF", "")
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .trim()
        if (normalized.isEmpty()) return emptyList()

        // 1. Try structured CSV / TSV statement parsing first
        val csvResults = parseDelimitedStatement(normalized, sourceHint)
        if (csvResults.isNotEmpty()) return deduplicateBatch(csvResults)

        // 2. Try UPI app copied history / PDF extracted lines (e.g. PhonePe, Paytm, GPay history)
        val historyResults = parseUpiHistoryLines(normalized, sourceHint)
        if (historyResults.isNotEmpty()) return deduplicateBatch(historyResults)

        // 3. Fallback to standard bank SMS / UPI alert batch parser
        val smsResults = TransactionMessageParser.parseMultipleDebitTransactions(normalized)
        return deduplicateBatch(smsResults)
    }

    private fun parsePdfBytes(bytes: ByteArray, sourceName: String): UpiStatementParseOutcome {
        val latin = String(bytes, StandardCharsets.ISO_8859_1)
        if (latin.contains("/Encrypt")) {
            return UpiStatementParseOutcome(
                sourceName = sourceName,
                transactions = emptyList(),
                isPasswordProtectedPdf = true,
                errorMessage = "This PDF statement is password-protected. Export an unencrypted PDF or CSV from PhonePe/Paytm, or copy-paste transactions from the PDF viewer."
            )
        }

        val extractedText = extractTextFromPdfStreams(bytes, latin)
        if (extractedText.isBlank()) {
            return UpiStatementParseOutcome(
                sourceName = sourceName,
                transactions = emptyList(),
                errorMessage = "Could not extract selectable text from this PDF (it may be scanned or use custom font encoding). Try exporting CSV from PhonePe/Paytm or copying text directly."
            )
        }

        val parsed = parseTextOrCsv(extractedText, sourceName)
        return if (parsed.isEmpty()) {
            UpiStatementParseOutcome(
                sourceName = sourceName,
                transactions = emptyList(),
                errorMessage = "No UPI debit spends matched in $sourceName. Try exporting as CSV or copy-pasting the rows."
            )
        } else {
            UpiStatementParseOutcome(
                sourceName = sourceName,
                transactions = parsed
            )
        }
    }

    /**
     * Lightweight, zero-dependency FlateDecode + raw PDF content stream text extractor.
     * Extracts text tokens from `(text) Tj` and `[(a) -10 (b)] TJ` operators.
     */
    private fun extractTextFromPdfStreams(bytes: ByteArray, latin: String): String {
        val sb = StringBuilder()
        val streamMarker = "stream"
        val endStreamMarker = "endstream"
        var cursor = 0

        while (cursor < latin.length) {
            val streamIdx = latin.indexOf(streamMarker, cursor)
            if (streamIdx < 0) break

            val headerWindowStart = (streamIdx - 320).coerceAtLeast(0)
            val dictHeader = latin.substring(headerWindowStart, streamIdx)
            var dataStart = streamIdx + streamMarker.length
            if (dataStart < latin.length && latin[dataStart] == '\r') dataStart++
            if (dataStart < latin.length && latin[dataStart] == '\n') dataStart++

            val endIdx = latin.indexOf(endStreamMarker, dataStart)
            if (endIdx < 0) break

            val dataEnd = if (endIdx > dataStart && latin[endIdx - 1] == '\n') endIdx - 1 else endIdx
            val streamSlice = if (dataEnd > dataStart) bytes.copyOfRange(dataStart, dataEnd) else ByteArray(0)
            val decoded = if (dictHeader.contains("FlateDecode", ignoreCase = true)) {
                inflateQuietly(streamSlice)
            } else {
                streamSlice
            }

            if (decoded != null && decoded.isNotEmpty()) {
                val streamText = String(decoded, StandardCharsets.ISO_8859_1)
                if (streamText.contains("Tj") || streamText.contains("TJ")) {
                    extractPdfTextOperators(streamText, sb)
                    sb.append('\n')
                }
            }
            cursor = endIdx + endStreamMarker.length
        }

        return sb.toString()
    }

    private fun inflateQuietly(data: ByteArray): ByteArray? {
        if (data.isEmpty()) return null
        val inflater = Inflater()
        return try {
            inflater.setInput(data)
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            var guard = 0
            while (!inflater.finished() && guard < 1024) {
                val count = inflater.inflate(buf)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                } else {
                    out.write(buf, 0, count)
                }
                guard++
            }
            out.toByteArray()
        } catch (_: Exception) {
            null
        } finally {
            inflater.end()
        }
    }

    private fun extractPdfTextOperators(content: String, out: StringBuilder) {
        val len = content.length
        var i = 0
        var inString = false
        var parenDepth = 0
        val currentToken = StringBuilder()

        while (i < len) {
            val ch = content[i]
            if (!inString) {
                if (ch == '(') {
                    inString = true
                    parenDepth = 1
                    currentToken.clear()
                } else if (ch == 'T' && i + 1 < len && (content[i + 1] == 'd' || content[i + 1] == 'D' || content[i + 1] == '*')) {
                    out.append('\n')
                    i++
                }
            } else {
                when {
                    ch == '\\' && i + 1 < len -> {
                        val next = content[i + 1]
                        when (next) {
                            'n' -> currentToken.append('\n')
                            'r' -> currentToken.append(' ')
                            't' -> currentToken.append(' ')
                            '(', ')', '\\' -> currentToken.append(next)
                            else -> currentToken.append(next)
                        }
                        i++
                    }
                    ch == '(' -> {
                        parenDepth++
                        currentToken.append(ch)
                    }
                    ch == ')' -> {
                        parenDepth--
                        if (parenDepth == 0) {
                            inString = false
                            val piece = currentToken.toString()
                                .filter { it == '\n' || it.code in 32..126 || it == '₹' }
                            if (piece.isNotBlank()) {
                                out.append(piece).append(' ')
                            }
                        } else {
                            currentToken.append(ch)
                        }
                    }
                    else -> currentToken.append(ch)
                }
            }
            i++
        }
    }

    private fun parseDelimitedStatement(content: String, sourceHint: String): List<ParsedTransaction> {
        val lines = content.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size < 2) return emptyList()

        val delimiter = detectDelimiter(lines.take(12))
        if (delimiter == null) return emptyList()

        // Find the header row (within first 15 rows — Indian bank CSVs often have account metadata above headers)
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
                    it.contains("merchant") || it.contains("payee") || it.contains("detail") ||
                    it.contains("name") || it.contains("paid to") || it.contains("to/from") ||
                    it.contains("remark") || it.contains("activity")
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
            if (statusVal.contains("fail") || statusVal.contains("declin") || statusVal.contains("cancel") || statusVal.contains("pend")) {
                continue
            }

            val rawDesc = descCol.takeIf { it in cols.indices }?.let { cols[it].trim() }
                ?: cols.joinToString(" ")
            val descLower = rawDesc.lowercase(Locale.US)
            if (descLower.contains("opening balance") || descLower.contains("closing balance") || descLower.contains("total")) {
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
                    if (descLower.contains("received from") || descLower.contains("refund") || descLower.contains("cashback")) continue
                    kotlin.math.abs(amt)
                }
            }

            if (finalAmount <= 0.0 || finalAmount > 10_000_000.0) continue

            val rawDate = dateCol.takeIf { it in cols.indices }?.let { cols[it].trim() }.orEmpty()
            val parsedDateMillis = parseDateMillis(rawDate)
            val dayKey = parsedDateMillis?.let { todayDayKey(it) }

            val rawRef = refCol.takeIf { it in cols.indices }?.let { cols[it].trim() }
                ?.takeIf { it.length >= 6 && !it.equals("na", ignoreCase = true) }
                ?: extractReferenceId(rawDesc)

            val merchant = cleanStatementMerchant(rawDesc, sourceApp)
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
     * Parses copied UPI history blocks or PDF statement text lines such as:
     * - "Dec 01, 2026  Paid to Zomato  DEBIT  ₹245.00  UTR 412890123456"
     * - Multi-line GPay/PhonePe copied entries:
     *     Paid to Swiggy
     *     ₹320
     *     02 Dec 2026
     */
    private fun parseUpiHistoryLines(content: String, sourceHint: String): List<ParsedTransaction> {
        val lines = content.lines().map { it.replace(Regex("""\s+"""), " ").trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()

        val sourceApp = detectStatementSource(sourceHint, lines.take(8).joinToString(" "))
        val results = mutableListOf<ParsedTransaction>()

        // Pass A: Single-line tabular PDF / statement rows containing date + debit/paid + amount
        var currentDateMillis: Long? = null
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val lower = line.lowercase(Locale.US)

            val lineDate = inlineDateRegex.find(line)?.groupValues?.getOrNull(1)?.let { parseDateMillis(it) }
            if (lineDate != null) {
                currentDateMillis = lineDate
            }

            // Skip obvious incoming / non-spend lines
            if (rejectRowKeywords.any { lower.contains(it) } &&
                !lower.contains("debit") && !lower.contains("paid to") && !lower.contains("sent to")
            ) {
                i++
                continue
            }

            val looksLikePaidHeader = lower.startsWith("paid to ") ||
                lower.startsWith("sent to ") ||
                lower.startsWith("payment to ") ||
                lower.startsWith("transfer to ") ||
                lower.contains(" paid to ") ||
                lower.contains(" sent to ")

            if (looksLikePaidHeader) {
                // Combine this line + up to 2 following lines if amount/date/UTR are on separate lines
                val window = buildString {
                    append(line)
                    var lookAhead = 1
                    while (lookAhead <= 3 && i + lookAhead < lines.size) {
                        val next = lines[i + lookAhead]
                        val nextLower = next.lowercase(Locale.US)
                        if (nextLower.startsWith("paid to ") || nextLower.startsWith("sent to ") ||
                            nextLower.startsWith("received from ") || nextLower.startsWith("money received")
                        ) {
                            break
                        }
                        append(" | ").append(next)
                        lookAhead++
                    }
                }
                val windowLower = window.lowercase(Locale.US)
                if (!windowLower.contains("failed") && !windowLower.contains("declined")) {
                    val amount = extractHistoryAmount(window)
                    if (amount != null && amount > 0.0) {
                        val dateMillis = inlineDateRegex.find(window)?.groupValues?.getOrNull(1)?.let { parseDateMillis(it) }
                            ?: currentDateMillis
                        val merchant = extractPaidToMerchant(line, sourceApp)
                        val ref = extractReferenceId(window)
                        results += ParsedTransaction(
                            amount = amount,
                            merchant = merchant,
                            category = TransactionMessageParser.classifyCategory("$merchant $window"),
                            sourceLabel = sourceApp,
                            paymentMode = "UPI",
                            referenceId = ref,
                            rawSnippet = window.take(140),
                            dayKey = dateMillis?.let { todayDayKey(it) },
                            occurredAtMillis = dateMillis
                        )
                    }
                }
                i++
                continue
            }

            // Check single-line statement entry with DEBIT / DR marker + date or currency
            val hasDebitTag = lower.contains(" debit") || lower.contains(" dr ") ||
                lower.endsWith(" dr") || lower.contains("upi/") || lower.contains("debited")
            if (hasDebitTag && (lineDate != null || currencyNumberRegex.containsMatchIn(line))) {
                val amount = extractHistoryAmount(line)
                if (amount != null && amount > 0.0) {
                    val ref = extractReferenceId(line)
                    val merchant = cleanStatementMerchant(line, sourceApp)
                    results += ParsedTransaction(
                        amount = amount,
                        merchant = merchant,
                        category = TransactionMessageParser.classifyCategory("$merchant $line"),
                        sourceLabel = sourceApp,
                        paymentMode = "UPI",
                        referenceId = ref,
                        rawSnippet = line.take(140),
                        dayKey = (lineDate ?: currentDateMillis)?.let { todayDayKey(it) },
                        occurredAtMillis = lineDate ?: currentDateMillis
                    )
                }
            }

            i++
        }

        return results
    }

    private fun extractPaidToMerchant(line: String, fallbackSource: String): String {
        val cleaned = line
            .replace(inlineDateRegex, " ")
            .replace(currencyNumberRegex, " ")
            .replace(Regex("""(?i)\b(?:paid to|sent to|payment to|transfer to|debit|debited|utr.*|ref.*|txn.*)$"""), "")
            .replace(Regex("""(?i)^.*?\b(?:paid to|sent to|payment to|transfer to)\s+"""), "")
            .replace(Regex("""(?i)\b(?:debit|dr|upi|success|completed)\b.*$"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', '-', ':', '|', '.', ',', '•')

        return if (cleaned.length in 2..36) {
            TransactionMessageParser.prettifyMerchantName(cleaned)
        } else {
            "$fallbackSource Spend"
        }
    }

    private fun cleanStatementMerchant(raw: String, fallbackSource: String): String {
        var text = raw.trim()
        // Handle Indian bank UPI narrations like "UPI/DR/412890123456/ZOMATO/HDFC/zomato@okaxis"
        if (text.contains("/")) {
            val parts = text.split("/").map { it.trim() }.filter { it.isNotEmpty() }
            val bestPart = parts.firstOrNull { part ->
                val pLower = part.lowercase(Locale.US)
                part.length in 3..32 &&
                    !part.all { it.isDigit() } &&
                    pLower !in setOf("upi", "dr", "cr", "p2m", "p2a", "imps", "neft", "rtgs", "pos", "atm", "in", "pay", "payment") &&
                    !pLower.startsWith("hdfc") && !pLower.startsWith("sbi") &&
                    !pLower.startsWith("icic") && !pLower.startsWith("axis") &&
                    !pLower.startsWith("utib") && !pLower.startsWith("kkbk") &&
                    !pLower.startsWith("yesb") && !pLower.startsWith("cnrb") &&
                    !pLower.contains("@")
            }
            if (bestPart != null) {
                return TransactionMessageParser.prettifyMerchantName(bestPart)
            }
        }

        text = text
            .replace(inlineDateRegex, " ")
            .replace(currencyNumberRegex, " ")
            .replace(refIdRegex, " ")
            .replace(standalone12DigitUtrRegex, " ")
            .replace(Regex("""(?i)\b(?:paid to|sent to|payment to|upi|debit|debited|dr|txn|transaction|via|phonepe|gpay|paytm|google pay|from|a/c|account|xx\d+)\b"""), " ")
            .replace(Regex("""@[A-Za-z0-9._-]+"""), "")
            .replace(Regex("""[|_]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', '-', ':', '.', ',', '/', '•')

        return if (text.length in 2..34 && !text.all { it.isDigit() || it == '.' || it == ',' }) {
            TransactionMessageParser.prettifyMerchantName(text)
        } else {
            "$fallbackSource Spend"
        }
    }

    private fun extractHistoryAmount(text: String): Double? {
        val currencyMatch = currencyNumberRegex.find(text)
        if (currencyMatch != null) {
            return currencyMatch.groupValues.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
        }
        // Fallback: look for a decimal number like 245.00 that isn't a 4-digit year or long UTR
        val sanitized = text
            .replace(inlineDateRegex, " ")
            .replace(refIdRegex, " ")
            .replace(standalone12DigitUtrRegex, " ")
        val candidates = plainDecimalRegex.findAll(sanitized)
            .mapNotNull { m ->
                val raw = m.groupValues[1]
                if (raw.length >= 9) return@mapNotNull null
                val v = raw.replace(",", "").toDoubleOrNull() ?: return@mapNotNull null
                if (v in 1.0..1_000_000.0 && (raw.contains('.') || v !in 1990.0..2099.0)) v else null
            }
            .toList()
        return candidates.firstOrNull()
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

    private fun parseDateMillis(raw: String): Long? {
        val cleaned = raw.trim().replace(Regex("""\s+"""), " ")
        if (cleaned.length < 6) return null
        val dateToken = inlineDateRegex.find(cleaned)?.groupValues?.getOrNull(1) ?: cleaned.substringBefore(" ")
        for (pattern in dateFormats) {
            val fmt = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
            val parsed: Date? = runCatching { fmt.parse(dateToken) }.getOrNull()
                ?: runCatching { fmt.parse(cleaned) }.getOrNull()
            if (parsed != null) {
                val cal = Calendar.getInstance().apply {
                    time = parsed
                    if (get(Calendar.YEAR) < 100) {
                        add(Calendar.YEAR, 2000)
                    }
                    // Anchor parsed date at noon local time to avoid timezone boundary drift
                    set(Calendar.HOUR_OF_DAY, 12)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val year = cal.get(Calendar.YEAR)
                if (year in 2015..2040) {
                    return cal.timeInMillis
                }
            }
        }
        return null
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

    private fun detectStatementSource(fileName: String, headerText: String): String {
        val combined = "$fileName $headerText".lowercase(Locale.US)
        return when {
            combined.contains("phonepe") -> "PhonePe"
            combined.contains("paytm") -> "Paytm"
            combined.contains("gpay") || combined.contains("google pay") || combined.contains("takeout") -> "GPay"
            combined.contains("bhim") -> "BHIM UPI"
            combined.contains("cred") -> "CRED"
            combined.contains("amazon") -> "Amazon Pay"
            combined.contains("hdfc") -> "HDFC"
            combined.contains("sbi") -> "SBI"
            combined.contains("icici") -> "ICICI"
            combined.contains("axis") -> "Axis"
            combined.contains("kotak") -> "Kotak"
            else -> "UPI History"
        }
    }

    private fun deduplicateBatch(items: List<ParsedTransaction>): List<ParsedTransaction> {
        val seen = mutableSetOf<String>()
        val unique = mutableListOf<ParsedTransaction>()
        for (item in items) {
            val key = item.referenceId?.lowercase(Locale.US)
                ?: "${item.dayKey ?: "today"}|${String.format(Locale.US, "%.2f", item.amount)}|${item.merchant.lowercase(Locale.US)}"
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
