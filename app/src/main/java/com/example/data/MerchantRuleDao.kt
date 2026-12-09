package com.example.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Remembers the user's preferred clean merchant display name and [ExpenseCategory]
 * whenever they edit or log a transaction for a merchant/payee. Future UPI PDF, CSV,
 * and SMS imports automatically apply these learned rules offline.
 */
@Entity(tableName = "merchant_rules")
data class MerchantRuleEntity(
    @PrimaryKey val merchantKey: String,
    val displayName: String,
    val category: ExpenseCategory,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

object MerchantRuleMatcher {

    /**
     * Normalizes noisy merchant strings (e.g., "SWIGGY*INSTAMART 1234", "Zomato Ltd.",
     * "Paid to   Airtel Prepaid") into a stable lookup key ("swiggy instamart", "zomato", etc.).
     */
    fun normalizeKey(raw: String): String {
        val cleaned = raw
            .lowercase()
            .replace(Regex("""^(paid to|sent to|to|transfer to|upi/|upi-)\s*"""), "")
            .replace(Regex("""\b(pvt|private|ltd|limited|llp|inc|india|payments?|upi|online)\b"""), " ")
            .replace(Regex("""[^a-z\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return cleaned.take(48)
    }

    /**
     * Finds the best matching rule for a candidate merchant/title string:
     * 1. Exact normalized key match
     * 2. Strong prefix/substring match (for rules with >= 4 chars)
     */
    fun findMatch(candidate: String, rules: List<MerchantRuleEntity>): MerchantRuleEntity? {
        if (candidate.isBlank() || rules.isEmpty()) return null
        val normalized = normalizeKey(candidate)
        if (normalized.length < 2) return null

        rules.firstOrNull { it.merchantKey == normalized }?.let { return it }

        return rules
            .filter { it.merchantKey.length >= 4 }
            .sortedByDescending { it.merchantKey.length }
            .firstOrNull { rule ->
                normalized.contains(rule.merchantKey) || rule.merchantKey.contains(normalized)
            }
    }
}

@Dao
interface MerchantRuleDao {

    @Query("SELECT * FROM merchant_rules ORDER BY updatedAtMillis DESC")
    fun observeAllRules(): Flow<List<MerchantRuleEntity>>

    @Query("SELECT * FROM merchant_rules ORDER BY updatedAtMillis DESC")
    suspend fun getAllRulesOnce(): List<MerchantRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: MerchantRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRules(rules: List<MerchantRuleEntity>)

    @Query("DELETE FROM merchant_rules WHERE merchantKey = :merchantKey")
    suspend fun deleteRule(merchantKey: String)
}
