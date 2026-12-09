package com.example.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

data class OfflineBackupSnapshot(
    val version: Int = 2,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val tasks: List<TaskWithSubTasks>,
    val expenses: List<ExpenseEntryEntity>,
    val personDues: List<PersonDueEntity>,
    val merchantRules: List<MerchantRuleEntity>,
    val dailyBudgetAmount: Double,
    val monthlyBudgetAmount: Double,
    val currencySymbol: String,
    val categoryBudgets: Map<ExpenseCategory, Double>
)

data class BackupOperationResult(
    val success: Boolean,
    val summary: String
)

/**
 * 100% offline, zero-permission backup/restore & spreadsheet exporter.
 * Serializes LivePin tasks, subtasks, expenses, people dues, smart merchant rules,
 * and budget caps to standard JSON, and exports expenses to RFC-4180 CSV for Excel / Sheets.
 */
object OfflineBackupManager {

    fun encodeSnapshotToJson(snapshot: OfflineBackupSnapshot): String {
        val root = JSONObject().apply {
            put("app", "LivePin")
            put("schemaVersion", snapshot.version)
            put("exportedAtMillis", snapshot.exportedAtMillis)
            put(
                "settings",
                JSONObject().apply {
                    put("dailyBudgetAmount", snapshot.dailyBudgetAmount)
                    put("monthlyBudgetAmount", snapshot.monthlyBudgetAmount)
                    put("currencySymbol", snapshot.currencySymbol)
                    val catObj = JSONObject()
                    snapshot.categoryBudgets.forEach { (cat, cap) ->
                        if (cap > 0.0) catObj.put(cat.name, cap)
                    }
                    put("categoryBudgets", catObj)
                }
            )
            val tasksArr = JSONArray()
            snapshot.tasks.forEach { item ->
                val t = item.task
                val subArr = JSONArray()
                item.orderedSubTasks.forEach { st ->
                    subArr.put(
                        JSONObject().apply {
                            put("title", st.title)
                            put("isDone", st.isDone)
                            put("position", st.position)
                        }
                    )
                }
                tasksArr.put(
                    JSONObject().apply {
                        put("title", t.title)
                        put("notes", t.notes)
                        put("category", t.category.name)
                        put("priority", t.priority.name)
                        if (t.dueAtMillis != null) put("dueAtMillis", t.dueAtMillis)
                        put("isLivePinned", t.isLivePinned)
                        put("isCompleted", t.isCompleted)
                        if (t.completedAtMillis != null) put("completedAtMillis", t.completedAtMillis)
                        put("createdAtMillis", t.createdAtMillis)
                        put("timerStartMillis", t.timerStartMillis)
                        put("sourceApp", t.sourceApp)
                        put("recurrence", t.recurrence.name)
                        put("subTasks", subArr)
                    }
                )
            }
            put("tasks", tasksArr)

            val expensesArr = JSONArray()
            snapshot.expenses.forEach { e ->
                expensesArr.put(
                    JSONObject().apply {
                        put("title", e.title)
                        put("amount", e.amount)
                        put("category", e.category.name)
                        put("note", e.note)
                        put("dayKey", e.dayKey)
                        put("createdAtMillis", e.createdAtMillis)
                        put("paidTo", e.paidTo)
                    }
                )
            }
            put("expenses", expensesArr)

            val duesArr = JSONArray()
            snapshot.personDues.forEach { d ->
                duesArr.put(
                    JSONObject().apply {
                        put("personName", d.personName)
                        put("totalAmount", d.totalAmount)
                        put("receivedAmount", d.receivedAmount)
                        put("note", d.note)
                        put("createdAtMillis", d.createdAtMillis)
                        put("updatedAtMillis", d.updatedAtMillis)
                    }
                )
            }
            put("personDues", duesArr)

            val rulesArr = JSONArray()
            snapshot.merchantRules.forEach { r ->
                rulesArr.put(
                    JSONObject().apply {
                        put("merchantKey", r.merchantKey)
                        put("displayName", r.displayName)
                        put("category", r.category.name)
                        put("updatedAtMillis", r.updatedAtMillis)
                    }
                )
            }
            put("merchantRules", rulesArr)
        }
        return root.toString(2)
    }

    fun decodeSnapshotFromJson(rawJson: String): OfflineBackupSnapshot {
        val root = JSONObject(rawJson)
        val settingsObj = root.optJSONObject("settings")
        val dailyBudget = settingsObj?.optDouble("dailyBudgetAmount", 1000.0) ?: 1000.0
        val monthlyBudget = settingsObj?.optDouble("monthlyBudgetAmount", 0.0) ?: 0.0
        val currency = settingsObj?.optString("currencySymbol", "₹")?.ifBlank { "₹" } ?: "₹"
        val catBudgets = linkedMapOf<ExpenseCategory, Double>()
        settingsObj?.optJSONObject("categoryBudgets")?.let { catObj ->
            val keys = catObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val cat = ExpenseCategory.entries.firstOrNull { it.name == key }
                val cap = catObj.optDouble(key, 0.0)
                if (cat != null && cap > 0.0) {
                    catBudgets[cat] = cap
                }
            }
        }

        val tasks = mutableListOf<TaskWithSubTasks>()
        val tasksArr = root.optJSONArray("tasks")
        if (tasksArr != null) {
            for (i in 0 until tasksArr.length()) {
                val obj = tasksArr.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").trim()
                if (title.isEmpty()) continue
                val task = ReminderTaskEntity(
                    title = title,
                    notes = obj.optString("notes", ""),
                    category = TaskCategory.entries.firstOrNull { it.name == obj.optString("category") }
                        ?: TaskCategory.PERSONAL,
                    priority = TaskPriority.entries.firstOrNull { it.name == obj.optString("priority") }
                        ?: TaskPriority.MEDIUM,
                    dueAtMillis = if (obj.has("dueAtMillis") && !obj.isNull("dueAtMillis")) {
                        obj.optLong("dueAtMillis")
                    } else null,
                    isLivePinned = obj.optBoolean("isLivePinned", true),
                    isCompleted = obj.optBoolean("isCompleted", false),
                    completedAtMillis = if (obj.has("completedAtMillis") && !obj.isNull("completedAtMillis")) {
                        obj.optLong("completedAtMillis")
                    } else null,
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                    timerStartMillis = obj.optLong("timerStartMillis", System.currentTimeMillis()),
                    sourceApp = obj.optString("sourceApp", ""),
                    recurrence = TaskRecurrence.entries.firstOrNull { it.name == obj.optString("recurrence") }
                        ?: TaskRecurrence.NONE
                )
                val subs = mutableListOf<SubTaskEntity>()
                val subArr = obj.optJSONArray("subTasks")
                if (subArr != null) {
                    for (j in 0 until subArr.length()) {
                        val stObj = subArr.optJSONObject(j) ?: continue
                        val stTitle = stObj.optString("title", "").trim()
                        if (stTitle.isNotEmpty()) {
                            subs += SubTaskEntity(
                                taskId = 0L,
                                title = stTitle,
                                isDone = stObj.optBoolean("isDone", false),
                                position = stObj.optInt("position", j)
                            )
                        }
                    }
                }
                tasks += TaskWithSubTasks(task = task, subTasks = subs)
            }
        }

        val expenses = mutableListOf<ExpenseEntryEntity>()
        val expArr = root.optJSONArray("expenses")
        if (expArr != null) {
            for (i in 0 until expArr.length()) {
                val obj = expArr.optJSONObject(i) ?: continue
                val amount = obj.optDouble("amount", 0.0)
                if (amount <= 0.0) continue
                expenses += ExpenseEntryEntity(
                    title = obj.optString("title", "Expense").trim().ifEmpty { "Expense" },
                    amount = amount,
                    category = ExpenseCategory.entries.firstOrNull { it.name == obj.optString("category") }
                        ?: ExpenseCategory.OTHER,
                    note = obj.optString("note", ""),
                    dayKey = obj.optString("dayKey", todayDayKey()),
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                    paidTo = obj.optString("paidTo", "")
                )
            }
        }

        val dues = mutableListOf<PersonDueEntity>()
        val duesArr = root.optJSONArray("personDues")
        if (duesArr != null) {
            for (i in 0 until duesArr.length()) {
                val obj = duesArr.optJSONObject(i) ?: continue
                val name = obj.optString("personName", "").trim()
                val total = obj.optDouble("totalAmount", 0.0)
                if (name.isEmpty() || total <= 0.0) continue
                dues += PersonDueEntity(
                    personName = name,
                    totalAmount = total,
                    receivedAmount = obj.optDouble("receivedAmount", 0.0).coerceIn(0.0, total),
                    note = obj.optString("note", ""),
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                    updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis())
                )
            }
        }

        val rules = mutableListOf<MerchantRuleEntity>()
        val rulesArr = root.optJSONArray("merchantRules")
        if (rulesArr != null) {
            for (i in 0 until rulesArr.length()) {
                val obj = rulesArr.optJSONObject(i) ?: continue
                val key = obj.optString("merchantKey", "").trim()
                val display = obj.optString("displayName", "").trim()
                if (key.isEmpty() || display.isEmpty()) continue
                rules += MerchantRuleEntity(
                    merchantKey = key,
                    displayName = display,
                    category = ExpenseCategory.entries.firstOrNull { it.name == obj.optString("category") }
                        ?: ExpenseCategory.OTHER,
                    updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis())
                )
            }
        }

        return OfflineBackupSnapshot(
            version = root.optInt("schemaVersion", 2),
            exportedAtMillis = root.optLong("exportedAtMillis", System.currentTimeMillis()),
            tasks = tasks,
            expenses = expenses,
            personDues = dues,
            merchantRules = rules,
            dailyBudgetAmount = dailyBudget,
            monthlyBudgetAmount = monthlyBudget,
            currencySymbol = currency,
            categoryBudgets = catBudgets
        )
    }

    fun encodeExpensesToCsv(expenses: List<ExpenseEntryEntity>, currencySymbol: String): String {
        val sb = StringBuilder()
        sb.appendLine("Date,Paid To,Title,Category,Amount ($currencySymbol),Notes")
        expenses.sortedWith(
            compareByDescending<ExpenseEntryEntity> { it.dayKey }
                .thenByDescending { it.createdAtMillis }
        ).forEach { e ->
            sb.append(csvEscape(e.dayKey)).append(',')
                .append(csvEscape(e.effectivePaidTo)).append(',')
                .append(csvEscape(e.title)).append(',')
                .append(csvEscape(e.category.label)).append(',')
                .append(String.format(java.util.Locale.US, "%.2f", e.amount)).append(',')
                .appendLine(csvEscape(e.note))
        }
        return sb.toString()
    }

    fun csvEscape(value: String): String {
        val clean = value.replace("\r", " ").replace("\n", " ")
        return if (clean.contains(',') || clean.contains('"')) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }

    fun writeTextToUri(context: Context, uri: Uri, content: String): Boolean {
        return runCatching {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                it.write(content)
            } ?: return false
            true
        }.getOrDefault(false)
    }

    fun readTextFromUri(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            }
        }.getOrNull()
    }
}
