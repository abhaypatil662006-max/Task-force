package com.example.budget

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.Inflater

sealed interface PdfExtractionResult {
    data class Success(
        val sortedText: String,
        val rawOrderText: String
    ) : PdfExtractionResult

    data object PasswordRequired : PdfExtractionResult

    data class Failure(val reason: String) : PdfExtractionResult
}

/**
 * 100% offline PDF text extractor powered by Apache PDFBox-Android.
 *
 * Handles Type0/CID Identity-H subset fonts, /ToUnicode CMap tables, compressed Object Streams,
 * visual table row sorting (sortByPosition = true), and password-protected UPI / Bank PDFs
 * (Navi Pay, PhonePe, Paytm, GPay, HDFC, SBI, ICICI, Axis, Kotak, etc.).
 */
object PdfStatementTextExtractor {

    private val initialized = AtomicBoolean(false)

    // Private Use Area glyphs or backtick sometimes mapped to the Indian Rupee symbol in PDF fonts
    private val puaRupeeBeforeDigitRegex = Regex("""[\uE000-\uF8FF]\s*(?=\d)""")
    private val backtickRupeeRegex = Regex("""(?<=^|[\s\-+])`\s*(?=\d)""")
    private val unicodeMinusBeforeCurrencyRegex = Regex("""[\u2212\u2013\u2014]\s*(?=(?:₹|rs\.?|inr|\d))""", RegexOption.IGNORE_CASE)

    fun ensureInitialized(context: Context?) {
        if (context == null) return
        if (initialized.compareAndSet(false, true)) {
            runCatching { PDFBoxResourceLoader.init(context.applicationContext) }
                .onFailure { initialized.set(false) }
        }
    }

    fun extract(
        context: Context?,
        bytes: ByteArray,
        password: String = ""
    ): PdfExtractionResult {
        ensureInitialized(context)

        try {
            PDDocument.load(bytes, password).use { document ->
                val sortedStripper = PDFTextStripper().apply {
                    sortByPosition = true
                    lineSeparator = "\n"
                    wordSeparator = " "
                }
                val rawStripper = PDFTextStripper().apply {
                    sortByPosition = false
                    lineSeparator = "\n"
                    wordSeparator = " "
                }

                val sorted = normalizeExtractedPdfText(
                    runCatching { sortedStripper.getText(document) }.getOrDefault("")
                )
                val raw = normalizeExtractedPdfText(
                    runCatching { rawStripper.getText(document) }.getOrDefault("")
                )

                if (sorted.isNotBlank() || raw.isNotBlank()) {
                    return PdfExtractionResult.Success(
                        sortedText = sorted,
                        rawOrderText = raw
                    )
                }
            }
        } catch (_: InvalidPasswordException) {
            return PdfExtractionResult.PasswordRequired
        } catch (_: Throwable) {
            // Fall through to lightweight FlateDecode fallback for non-standard/malformed PDFs
        }

        // Fallback raw stream extraction (handles edge-case malformed PDFs without XRef)
        val latin = String(bytes, StandardCharsets.ISO_8859_1)
        if (latin.contains("/Encrypt") && password.isEmpty()) {
            return PdfExtractionResult.PasswordRequired
        }
        val fallback = normalizeExtractedPdfText(extractTextFromRawPdfStreams(bytes, latin))
        return if (fallback.isNotBlank()) {
            PdfExtractionResult.Success(sortedText = fallback, rawOrderText = fallback)
        } else {
            PdfExtractionResult.Failure(
                "Could not read selectable text from this PDF. It may be a scanned image PDF — try sharing text or exporting the statement again."
            )
        }
    }

    internal fun normalizeExtractedPdfText(raw: String): String {
        if (raw.isEmpty()) return ""
        return raw
            .replace("\uFEFF", "")
            .replace("\u00A0", " ")
            .replace("\u200B", "")
            .replace("\u00AD", "")
            .replace("\u2019", "'")
            .replace("\u2018", "'")
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(puaRupeeBeforeDigitRegex, "₹")
            .replace(backtickRupeeRegex, "₹")
            .replace(unicodeMinusBeforeCurrencyRegex, "-")
            .trim()
    }

    private fun extractTextFromRawPdfStreams(bytes: ByteArray, latin: String): String {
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
}
