package com.example.data

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LivePinV2FeaturesTest {

    @Test
    fun taskRecurrence_weekdaysSkipsWeekendToMonday() {
        val friday = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 4, 9, 30, 0) // Friday Dec 4, 2026
            set(Calendar.MILLISECOND, 0)
        }
        val next = Calendar.getInstance().apply {
            timeInMillis = TaskRecurrence.WEEKDAYS.nextDueMillis(friday.timeInMillis)
        }
        assertEquals(Calendar.MONDAY, next.get(Calendar.DAY_OF_WEEK))
        assertEquals(7, next.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, next.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, next.get(Calendar.MINUTE))
    }

    @Test
    fun taskRecurrence_dailyWeeklyMonthlyPreserveTimeOfDay() {
        val base = Calendar.getInstance().apply {
            set(2026, Calendar.OCTOBER, 10, 18, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nextDay = Calendar.getInstance().apply {
            timeInMillis = TaskRecurrence.DAILY.nextDueMillis(base.timeInMillis)
        }
        assertEquals(11, nextDay.get(Calendar.DAY_OF_MONTH))
        assertEquals(18, nextDay.get(Calendar.HOUR_OF_DAY))

        val nextWeek = Calendar.getInstance().apply {
            timeInMillis = TaskRecurrence.WEEKLY.nextDueMillis(base.timeInMillis)
        }
        assertEquals(17, nextWeek.get(Calendar.DAY_OF_MONTH))

        val nextMonth = Calendar.getInstance().apply {
            timeInMillis = TaskRecurrence.MONTHLY.nextDueMillis(base.timeInMillis)
        }
        assertEquals(Calendar.NOVEMBER, nextMonth.get(Calendar.MONTH))
        assertEquals(10, nextMonth.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun merchantRuleMatcher_normalizesAndMatchesNoisyUpiNames() {
        val rules = listOf(
            MerchantRuleEntity(
                merchantKey = MerchantRuleMatcher.normalizeKey("Swiggy Instamart"),
                displayName = "Swiggy Instamart",
                category = ExpenseCategory.GROCERIES
            ),
            MerchantRuleEntity(
                merchantKey = MerchantRuleMatcher.normalizeKey("Airtel Fiber"),
                displayName = "Airtel Wi-Fi",
                category = ExpenseCategory.BILLS
            )
        )

        val match1 = MerchantRuleMatcher.findMatch("Paid to SWIGGY*INSTAMART PVT LTD 9912", rules)
        assertNotNull(match1)
        assertEquals("Swiggy Instamart", match1?.displayName)
        assertEquals(ExpenseCategory.GROCERIES, match1?.category)

        val match2 = MerchantRuleMatcher.findMatch("UPI/AIRTEL FIBER PAYMENTS", rules)
        assertNotNull(match2)
        assertEquals("Airtel Wi-Fi", match2?.displayName)
        assertEquals(ExpenseCategory.BILLS, match2?.category)

        val miss = MerchantRuleMatcher.findMatch("Random Cafe", rules)
        assertNull(miss)
    }

    @Test
    fun offlineBackupManager_csvExportEscapesSpecialCharacters() {
        val expenses = listOf(
            ExpenseEntryEntity(
                id = 1L,
                title = "Dinner, drinks",
                amount = 450.5,
                category = ExpenseCategory.FOOD,
                note = "Split \"with\" friends",
                dayKey = "2026-12-08",
                createdAtMillis = 1_700_000_000_000L,
                paidTo = "Bistro, Hub"
            )
        )
        val csv = OfflineBackupManager.encodeExpensesToCsv(expenses, "₹")
        assertTrue(csv.startsWith("Date,Paid To,Title,Category,Amount (₹),Notes"))
        assertTrue(csv.contains("\"Bistro, Hub\""))
        assertTrue(csv.contains("\"Dinner, drinks\""))
        assertTrue(csv.contains("\"Split \"\"with\"\" friends\""))
        assertTrue(csv.contains("450.50"))
    }
}
