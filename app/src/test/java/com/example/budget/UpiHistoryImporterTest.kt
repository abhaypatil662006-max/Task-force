package com.example.budget

import com.example.data.ExpenseCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.Deflater

class UpiHistoryImporterTest {

    @Test
    fun parsesNaviPayTabularStatementAndSkipsCreditsFailedAndTotals() {
        val sampleNaviText = """
            Navi UPI Transaction Statement
            Name: Aarav Verma
            UPI ID: aarav@naviaxis
            Statement Period: 01 Nov 2026 - 30 Nov 2026
            Total Paid: ₹1,134.50   Total Received: ₹1,015.00
            Date & Time | Transaction Details | UTR / Ref No | Status | Amount
            28 Nov 2026, 08:15 PM  Paid to Zomato  UTR: 433298765432  DEBIT  ₹245.00
            27 Nov 2026 07:20 PM   Swiggy Instamart  swiggy@naviaxis  433111223344  Success  -₹389.50
            26 Nov 2026 09:10 AM   Rahul Sharma  rahul@okaxis  UPI/433098765432  Completed  ₹500.00
            25 Nov 2026 06:30 PM   Received from Amit Kumar  CREDIT  +₹1,000.00
            24 Nov 2026 01:15 PM   Cashback from Navi  CREDIT  +₹15.00
            23 Nov 2026 08:00 PM   Paid to Uber India  FAILED  ₹180.00
            Opening Balance  ₹10,000.00
            Closing Balance  ₹9,880.50
            Page 1 of 1
        """.trimIndent()

        val txns = UpiHistoryImporter.parseTextOrCsv(sampleNaviText, "Navi_UPI_Statement_Nov2026.pdf")

        assertEquals(3, txns.size)

        assertEquals("Navi Pay", txns[0].sourceLabel)
        assertEquals("Zomato", txns[0].merchant)
        assertEquals(245.0, txns[0].amount, 0.01)
        assertEquals("2026-11-28", txns[0].dayKey)
        assertEquals("433298765432", txns[0].referenceId)
        assertEquals(ExpenseCategory.FOOD, txns[0].category)

        assertEquals("Swiggy Instamart", txns[1].merchant)
        assertEquals(389.50, txns[1].amount, 0.01)
        assertEquals("2026-11-27", txns[1].dayKey)
        assertEquals("433111223344", txns[1].referenceId)
        assertEquals(ExpenseCategory.GROCERIES, txns[1].category)

        assertEquals("Rahul Sharma", txns[2].merchant)
        assertEquals(500.0, txns[2].amount, 0.01)
        assertEquals("2026-11-26", txns[2].dayKey)
    }

    @Test
    fun parsesNaviPayMultiLineWrappedRowsAndIgnoresOwnBankLine() {
        val multiLineText = """
            Navi Pay UPI Statement
            Generated on 02 Dec 2026
            01 Dec 2026
            09:42 AM
            Paid to Blinkit
            blinkit@okhdfcbank
            UTR No: 433598765432
            Paid by HDFC Bank XX1234
            DEBIT
            ₹412.00
            30 Nov'26
            06:15 PM
            Airtel Prepaid Recharge
            airtel@naviaxis
            Txn ID: T261130181500
            Success
            -Rs. 299.00
        """.trimIndent()

        val txns = UpiHistoryImporter.parseTextOrCsv(multiLineText, "navi_statement.pdf")

        assertEquals(2, txns.size)
        assertEquals("Blinkit", txns[0].merchant)
        assertEquals(412.0, txns[0].amount, 0.01)
        assertEquals("2026-12-01", txns[0].dayKey)
        assertEquals("433598765432", txns[0].referenceId)

        assertEquals("Airtel Prepaid Recharge", txns[1].merchant)
        assertEquals(299.0, txns[1].amount, 0.01)
        assertEquals("2026-11-30", txns[1].dayKey)
        assertEquals(ExpenseCategory.BILLS, txns[1].category)
    }

    @Test
    fun parsesDayGroupedTransactionsUnderSingleDateHeader() {
        val groupedText = """
            Navi UPI Statement
            02 Dec 2026
            Paid to Zomato  04:15 PM  -₹245.00
            Paid to Uber    01:10 PM  -₹180.00
            Received from Priya  11:00 AM  +₹1,000.00
        """.trimIndent()

        val txns = UpiHistoryImporter.parseTextOrCsv(groupedText, "navi_daily.pdf")

        assertEquals(2, txns.size)
        assertEquals("Zomato", txns[0].merchant)
        assertEquals(245.0, txns[0].amount, 0.01)
        assertEquals("2026-12-02", txns[0].dayKey)

        assertEquals("Uber", txns[1].merchant)
        assertEquals(180.0, txns[1].amount, 0.01)
        assertEquals("2026-12-02", txns[1].dayKey)
    }

    @Test
    fun parsesFlateCompressedPdfBytesAndFlagsEncryptedPdf() {
        val pdfBytes = buildMinimalFlatePdf(
            listOf(
                "Navi UPI Transaction Statement",
                "Statement Period: 01 Dec 2026 - 02 Dec 2026",
                "01 Dec 2026, 02:30 PM  Paid to Zomato  UTR: 433612345678  DEBIT  Rs. 245.00",
                "02 Dec 2026, 09:15 AM  Paid to Metro Card  UTR: 433712345679  DEBIT  Rs. 120.00",
                "02 Dec 2026, 11:00 AM  Received from Amit  CREDIT  Rs. 500.00"
            )
        )

        val outcome = UpiHistoryImporter.parsePdfBytes(
            context = null,
            bytes = pdfBytes,
            sourceName = "Navi_Pay_UPI_Statement.pdf"
        )

        assertFalse(outcome.isPasswordProtectedPdf)
        assertEquals(2, outcome.transactions.size)
        assertEquals("Navi Pay", outcome.transactions[0].sourceLabel)
        assertEquals("Zomato", outcome.transactions[0].merchant)
        assertEquals(245.0, outcome.transactions[0].amount, 0.01)
        assertEquals("2026-12-01", outcome.transactions[0].dayKey)
        assertEquals("Metro Card", outcome.transactions[1].merchant)
        assertEquals(120.0, outcome.transactions[1].amount, 0.01)
    }

    @Test
    fun normalizesBrokenRupeeGlyphsFromIndianPdfFonts() {
        val normalized = PdfStatementTextExtractor.normalizeExtractedPdfText(
            "02 Dec 2026  Paid to Chai Point  \u2212\uF0B9 85.00"
        )
        val txns = UpiHistoryImporter.parseTextOrCsv(normalized, "navi_statement.pdf")
        assertEquals(1, txns.size)
        assertEquals("Chai Point", txns[0].merchant)
        assertEquals(85.0, txns[0].amount, 0.01)
    }

    @Test
    fun parsesIndianBankSlashNarrationFormat() {
        val bankText = """
            HDFC Bank Account Statement
            01/12/2026  UPI/DR/433612345678/SWIGGY/HDFC/swiggy@okaxis  315.00  12,450.50
            02/12/2026  UPI/CR/433712345679/RAHUL/SBI/rahul@sbi  1000.00  13,450.50
        """.trimIndent()

        val txns = UpiHistoryImporter.parseTextOrCsv(bankText, "HDFC_Statement.pdf")
        assertEquals(1, txns.size)
        assertEquals("HDFC", txns[0].sourceLabel)
        assertEquals("Swiggy", txns[0].merchant)
        assertEquals(315.0, txns[0].amount, 0.01)
        assertEquals("2026-12-01", txns[0].dayKey)
        assertTrue(txns[0].referenceId == "433612345678")
    }

    private fun buildMinimalFlatePdf(lines: List<String>): ByteArray {
        val content = buildString {
            append("BT\n/F1 11 Tf\n40 720 Td\n16 TL\n")
            lines.forEachIndexed { idx, line ->
                val escaped = line.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
                if (idx > 0) append("T*\n")
                append("($escaped) Tj\n")
            }
            append("ET\n")
        }.toByteArray(StandardCharsets.ISO_8859_1)

        val compressed = ByteArrayOutputStream().apply {
            val deflater = Deflater()
            deflater.setInput(content)
            deflater.finish()
            val buf = ByteArray(1024)
            while (!deflater.finished()) {
                val n = deflater.deflate(buf)
                write(buf, 0, n)
            }
            deflater.end()
        }.toByteArray()

        val out = ByteArrayOutputStream()
        fun w(s: String) = out.write(s.toByteArray(StandardCharsets.ISO_8859_1))

        val offsets = mutableListOf<Int>()
        w("%PDF-1.4\n")
        offsets += out.size()
        w("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")
        offsets += out.size()
        w("2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n")
        offsets += out.size()
        w("3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>\nendobj\n")
        offsets += out.size()
        w("4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n")
        offsets += out.size()
        w("5 0 obj\n<< /Filter /FlateDecode /Length ${compressed.size} >>\nstream\n")
        out.write(compressed)
        w("\nendstream\nendobj\n")

        val xrefPos = out.size()
        w("xref\n0 ${offsets.size + 1}\n")
        w("0000000000 65535 f \n")
        offsets.forEach { off ->
            w(String.format("%010d 00000 n \n", off))
        }
        w("trailer\n<< /Size ${offsets.size + 1} /Root 1 0 R >>\nstartxref\n$xrefPos\n%%EOF\n")
        return out.toByteArray()
    }
}
