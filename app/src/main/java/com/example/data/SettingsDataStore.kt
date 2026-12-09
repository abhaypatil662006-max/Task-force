package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.livePinDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "livepin_settings"
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val SWIPE_GUARD_ENABLED = booleanPreferencesKey("swipe_guard_enabled")
        val FLOATING_ISLAND_OVERLAY_ENABLED = booleanPreferencesKey("floating_island_overlay_enabled")
        val KEEP_PINNED_WHEN_EMPTY = booleanPreferencesKey("keep_pinned_when_empty")
        val PIN_EACH_SEPARATELY = booleanPreferencesKey("pin_each_separately")
        val SHOW_CHRONOMETER_IN_PILL = booleanPreferencesKey("show_chronometer_in_pill")
        val VIBRATE_ON_TRIGGER = booleanPreferencesKey("vibrate_on_trigger")
        val ACTIVE_FOCUS_TASK_ID = longPreferencesKey("active_focus_task_id")

        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val GLOSS_INTENSITY = stringPreferencesKey("gloss_intensity")
        val CARD_TRANSLUCENCY = floatPreferencesKey("card_translucency")
        val CARD_ROUNDNESS = stringPreferencesKey("card_roundness")
        val CARD_DENSITY = stringPreferencesKey("card_density")
        val AURORA_ENABLED = booleanPreferencesKey("aurora_enabled")
        val FLUID_MOTION_ENABLED = booleanPreferencesKey("fluid_motion_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val DEFAULT_SNOOZE_MINUTES = intPreferencesKey("default_snooze_minutes")
        val DAILY_BUDGET_AMOUNT = doublePreferencesKey("daily_budget_amount")
        val MONTHLY_BUDGET_AMOUNT = doublePreferencesKey("monthly_budget_amount")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val PIN_DAILY_BUDGET_LIVE = booleanPreferencesKey("pin_daily_budget_live")
        val AUTO_TRACK_TRANSACTION_MESSAGES = booleanPreferencesKey("auto_track_transaction_messages")
        val CAPSULE_RIGHT_STYLE = stringPreferencesKey("capsule_right_style")
        val BACKDROP_STYLE = stringPreferencesKey("backdrop_style")
        val CUSTOM_BACKDROP_PATH = stringPreferencesKey("custom_backdrop_path")
        val CUSTOM_BACKDROP_VERSION = longPreferencesKey("custom_backdrop_version")
        val CATEGORY_BUDGETS_RAW = stringPreferencesKey("category_budgets_raw")
    }

    val settingsFlow: Flow<LivePinSettings> = context.livePinDataStore.data.map { prefs ->
        LivePinSettings(
            swipeGuardEnabled = prefs[Keys.SWIPE_GUARD_ENABLED] ?: true,
            floatingIslandOverlayEnabled = prefs[Keys.FLOATING_ISLAND_OVERLAY_ENABLED] ?: true,
            keepPinnedWhenEmpty = prefs[Keys.KEEP_PINNED_WHEN_EMPTY] ?: false,
            pinEachTaskSeparately = prefs[Keys.PIN_EACH_SEPARATELY] ?: false,
            showChronometerInPill = prefs[Keys.SHOW_CHRONOMETER_IN_PILL] ?: true,
            vibrateOnTrigger = prefs[Keys.VIBRATE_ON_TRIGGER] ?: true,
            activeFocusTaskId = prefs[Keys.ACTIVE_FOCUS_TASK_ID] ?: -1L,
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                AppThemeMode.entries.firstOrNull { it.name == name }
            } ?: AppThemeMode.SYSTEM,
            accentPreset = prefs[Keys.ACCENT_PRESET]?.let { name ->
                AccentPreset.entries.firstOrNull { it.name == name }
            } ?: AccentPreset.CRIMSON,
            glossIntensity = prefs[Keys.GLOSS_INTENSITY]?.let { name ->
                GlossIntensity.entries.firstOrNull { it.name == name }
            } ?: GlossIntensity.CRYSTAL,
            cardTranslucency = (prefs[Keys.CARD_TRANSLUCENCY] ?: 0.55f).coerceIn(0f, 0.85f),
            cardRoundness = prefs[Keys.CARD_ROUNDNESS]?.let { name ->
                CardRoundness.entries.firstOrNull { it.name == name }
            } ?: CardRoundness.SMOOTH,
            cardDensity = prefs[Keys.CARD_DENSITY]?.let { name ->
                CardDensity.entries.firstOrNull { it.name == name }
            } ?: CardDensity.COMFORTABLE,
            auroraEnabled = prefs[Keys.AURORA_ENABLED] ?: true,
            fluidMotionEnabled = prefs[Keys.FLUID_MOTION_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            defaultSnoozeMinutes = (prefs[Keys.DEFAULT_SNOOZE_MINUTES] ?: 10).coerceIn(5, 60),
            dailyBudgetAmount = (prefs[Keys.DAILY_BUDGET_AMOUNT] ?: 1000.0).coerceAtLeast(0.0),
            monthlyBudgetAmount = (prefs[Keys.MONTHLY_BUDGET_AMOUNT] ?: 0.0).coerceAtLeast(0.0),
            currencySymbol = prefs[Keys.CURRENCY_SYMBOL]?.takeIf { it.isNotBlank() } ?: "₹",
            pinDailyBudgetLive = prefs[Keys.PIN_DAILY_BUDGET_LIVE] ?: true,
            autoTrackTransactionMessages = prefs[Keys.AUTO_TRACK_TRANSACTION_MESSAGES] ?: true,
            capsuleRightStyle = prefs[Keys.CAPSULE_RIGHT_STYLE]?.let { name ->
                CapsuleRightStyle.entries.firstOrNull { it.name == name }
            } ?: CapsuleRightStyle.METRIC,
            backdropStyle = prefs[Keys.BACKDROP_STYLE]?.let { name ->
                AppBackdropStyle.entries.firstOrNull { it.name == name }
            } ?: AppBackdropStyle.AURORA,
            customBackdropPath = prefs[Keys.CUSTOM_BACKDROP_PATH] ?: "",
            customBackdropVersion = prefs[Keys.CUSTOM_BACKDROP_VERSION] ?: 0L,
            categoryBudgets = parseCategoryBudgets(prefs[Keys.CATEGORY_BUDGETS_RAW].orEmpty())
        )
    }

    suspend fun getSettingsOnce(): LivePinSettings = settingsFlow.first()

    suspend fun setSwipeGuardEnabled(enabled: Boolean) {
        context.livePinDataStore.edit { it[Keys.SWIPE_GUARD_ENABLED] = enabled }
    }

    suspend fun setFloatingIslandOverlayEnabled(enabled: Boolean) {
        context.livePinDataStore.edit { it[Keys.FLOATING_ISLAND_OVERLAY_ENABLED] = enabled }
    }

    suspend fun setKeepPinnedWhenEmpty(enabled: Boolean) {
        context.livePinDataStore.edit { it[Keys.KEEP_PINNED_WHEN_EMPTY] = enabled }
    }

    suspend fun setPinEachTaskSeparately(enabled: Boolean) {
        context.livePinDataStore.edit { it[Keys.PIN_EACH_SEPARATELY] = enabled }
    }

    suspend fun setShowChronometerInPill(enabled: Boolean) {
        context.livePinDataStore.edit { it[Keys.SHOW_CHRONOMETER_IN_PILL] = enabled }
    }

    suspend fun setVibrateOnTrigger(enabled: Boolean) {
        context.livePinDataStore.edit { it[Keys.VIBRATE_ON_TRIGGER] = enabled }
    }

    suspend fun setActiveFocusTaskId(taskId: Long) {
        context.livePinDataStore.edit { it[Keys.ACTIVE_FOCUS_TASK_ID] = taskId }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.livePinDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentPreset(preset: AccentPreset) {
        context.livePinDataStore.edit { it[Keys.ACCENT_PRESET] = preset.name }
    }

    suspend fun setGlossIntensity(intensity: GlossIntensity) {
        context.livePinDataStore.edit { it[Keys.GLOSS_INTENSITY] = intensity.name }
    }

    suspend fun setCardTranslucency(translucency: Float) {
        context.livePinDataStore.edit {
            it[Keys.CARD_TRANSLUCENCY] = translucency.coerceIn(0f, 0.85f)
        }
    }

    suspend fun setCardRoundness(roundness: CardRoundness) {
        context.livePinDataStore.edit { it[Keys.CARD_ROUNDNESS] = roundness.name }
    }

    suspend fun setCardDensity(density: CardDensity) {
        context.livePinDataStore.edit { it[Keys.CARD_DENSITY] = density.name }
    }

    suspend fun setAuroraEnabled(enabled: Boolean) {
        context.livePinDataStore.edit { it[Keys.AURORA_ENABLED] = enabled }
    }

    suspend fun setFluidMotionEnabled(enabled: Boolean) {
        context.livePinDataStore.edit { it[Keys.FLUID_MOTION_ENABLED] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.livePinDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setDefaultSnoozeMinutes(minutes: Int) {
        context.livePinDataStore.edit { it[Keys.DEFAULT_SNOOZE_MINUTES] = minutes.coerceIn(5, 60) }
    }

    suspend fun setDailyBudgetAmount(amount: Double) {
        context.livePinDataStore.edit { it[Keys.DAILY_BUDGET_AMOUNT] = amount.coerceAtLeast(0.0) }
    }

    suspend fun setMonthlyBudgetAmount(amount: Double) {
        context.livePinDataStore.edit { it[Keys.MONTHLY_BUDGET_AMOUNT] = amount.coerceAtLeast(0.0) }
    }

    suspend fun setCurrencySymbol(symbol: String) {
        val clean = symbol.trim().ifEmpty { "₹" }
        context.livePinDataStore.edit { it[Keys.CURRENCY_SYMBOL] = clean }
    }

    suspend fun setPinDailyBudgetLive(enabled: Boolean) {
        context.livePinDataStore.edit { it[Keys.PIN_DAILY_BUDGET_LIVE] = enabled }
    }

    suspend fun setAutoTrackTransactionMessages(enabled: Boolean) {
        context.livePinDataStore.edit { it[Keys.AUTO_TRACK_TRANSACTION_MESSAGES] = enabled }
    }

    suspend fun setCapsuleRightStyle(style: CapsuleRightStyle) {
        context.livePinDataStore.edit { it[Keys.CAPSULE_RIGHT_STYLE] = style.name }
    }

    suspend fun setBackdropStyle(style: AppBackdropStyle) {
        context.livePinDataStore.edit { it[Keys.BACKDROP_STYLE] = style.name }
    }

    suspend fun setCustomBackdropPhoto(filePath: String, version: Long) {
        context.livePinDataStore.edit {
            it[Keys.CUSTOM_BACKDROP_PATH] = filePath
            it[Keys.CUSTOM_BACKDROP_VERSION] = version
            it[Keys.BACKDROP_STYLE] = AppBackdropStyle.CUSTOM_PHOTO.name
        }
    }

    suspend fun setCategoryBudget(category: ExpenseCategory, amount: Double) {
        context.livePinDataStore.edit { prefs ->
            val current = parseCategoryBudgets(prefs[Keys.CATEGORY_BUDGETS_RAW].orEmpty()).toMutableMap()
            if (amount <= 0.0) {
                current.remove(category)
            } else {
                current[category] = amount
            }
            prefs[Keys.CATEGORY_BUDGETS_RAW] = serializeCategoryBudgets(current)
        }
    }

    suspend fun setCategoryBudgets(budgets: Map<ExpenseCategory, Double>) {
        context.livePinDataStore.edit { prefs ->
            val cleaned = budgets.filterValues { it > 0.0 }
            prefs[Keys.CATEGORY_BUDGETS_RAW] = serializeCategoryBudgets(cleaned)
        }
    }

    private fun parseCategoryBudgets(raw: String): Map<ExpenseCategory, Double> {
        if (raw.isBlank()) return emptyMap()
        val result = linkedMapOf<ExpenseCategory, Double>()
        raw.split(';').forEach { token ->
            val parts = token.split('=')
            if (parts.size == 2) {
                val cat = ExpenseCategory.entries.firstOrNull { it.name == parts[0].trim() }
                val value = parts[1].trim().toDoubleOrNull()
                if (cat != null && value != null && value > 0.0) {
                    result[cat] = value
                }
            }
        }
        return result
    }

    private fun serializeCategoryBudgets(map: Map<ExpenseCategory, Double>): String =
        map.entries.joinToString(";") { (cat, value) -> "${cat.name}=$value" }
}
