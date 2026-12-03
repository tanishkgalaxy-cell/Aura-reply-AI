package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.AppSettings
import com.example.model.ContactRule
import com.example.model.PersonaPresets
import com.example.model.ReplyLogEntry
import com.example.model.TargetApp
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

class AuraPrefsRepository private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _contactRules = MutableStateFlow(readContactRules())
    val contactRules: StateFlow<List<ContactRule>> = _contactRules.asStateFlow()

    private val _replyLogs = MutableStateFlow(readReplyLogs())
    val replyLogs: StateFlow<List<ReplyLogEntry>> = _replyLogs.asStateFlow()

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _settings.value = readSettings()
        _contactRules.value = readContactRules()
        _replyLogs.value = readReplyLogs()
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
    }

    fun getCurrentSettings(): AppSettings = readSettings()

    fun getCurrentContactRules(): List<ContactRule> = readContactRules()

    fun setMasterEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MASTER_ENABLED, enabled).apply()
        _settings.value = _settings.value.copy(isMasterEnabled = enabled)
    }

    fun setAppEnabled(packageName: String, enabled: Boolean) {
        val updated = _settings.value.enabledPackages.toMutableSet()
        if (enabled) updated.add(packageName) else updated.remove(packageName)
        prefs.edit().putStringSet(KEY_ENABLED_PACKAGES, updated).apply()
        _settings.value = _settings.value.copy(enabledPackages = updated)
    }

    fun setIgnoreGroupChats(ignore: Boolean) {
        prefs.edit().putBoolean(KEY_IGNORE_GROUPS, ignore).apply()
        _settings.value = _settings.value.copy(ignoreGroupChats = ignore)
    }

    fun setReplyDelaySeconds(seconds: Int) {
        val clamped = seconds.coerceIn(1, 10)
        prefs.edit().putInt(KEY_REPLY_DELAY, clamped).apply()
        _settings.value = _settings.value.copy(replyDelaySeconds = clamped)
    }

    fun setBasePersonaPrompt(prompt: String) {
        val trimmed = prompt.trim().ifEmpty { PersonaPresets.DEFAULT_PROMPT }
        prefs.edit().putString(KEY_BASE_PERSONA, trimmed).apply()
        _settings.value = _settings.value.copy(basePersonaPrompt = trimmed)
    }

    fun saveApiConfig(apiKey: String, modelName: String) {
        val cleanKey = apiKey.trim()
        val cleanModel = modelName.trim().ifEmpty { AppSettings.DEFAULT_MODEL_NAME }
        prefs.edit()
            .putString(KEY_API_KEY, cleanKey)
            .putString(KEY_MODEL_NAME, cleanModel)
            .apply()
        _settings.value = _settings.value.copy(apiKey = cleanKey, modelName = cleanModel)
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.storageKey).apply()
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    fun upsertContactRule(rule: ContactRule) {
        val current = readContactRules().toMutableList()
        val existingIndex = current.indexOfFirst { it.id == rule.id }
        if (existingIndex >= 0) {
            current[existingIndex] = rule
        } else {
            current.add(0, rule)
        }
        saveContactRules(current)
    }

    fun deleteContactRule(ruleId: String) {
        val updated = readContactRules().filterNot { it.id == ruleId }
        saveContactRules(updated)
    }

    fun appendReplyLog(entry: ReplyLogEntry) {
        synchronized(logLock) {
            val current = readReplyLogs().toMutableList()
            current.add(0, entry)
            val bounded = if (current.size > MAX_LOGS) current.take(MAX_LOGS) else current
            saveReplyLogs(bounded)
        }
    }

    fun clearReplyLogs() {
        synchronized(logLock) {
            saveReplyLogs(emptyList())
        }
    }

    private fun readSettings(): AppSettings {
        val defaultPackages = TargetApp.entries.map { it.packageName }.toSet()
        val storedPackages = prefs.getStringSet(KEY_ENABLED_PACKAGES, null)
        return AppSettings(
            isMasterEnabled = prefs.getBoolean(KEY_MASTER_ENABLED, false),
            enabledPackages = storedPackages?.toSet() ?: defaultPackages,
            ignoreGroupChats = prefs.getBoolean(KEY_IGNORE_GROUPS, true),
            replyDelaySeconds = prefs.getInt(KEY_REPLY_DELAY, 2).coerceIn(1, 10),
            basePersonaPrompt = prefs.getString(KEY_BASE_PERSONA, PersonaPresets.DEFAULT_PROMPT)
                ?.takeIf { it.isNotBlank() } ?: PersonaPresets.DEFAULT_PROMPT,
            apiKey = prefs.getString(KEY_API_KEY, "") ?: "",
            modelName = prefs.getString(KEY_MODEL_NAME, AppSettings.DEFAULT_MODEL_NAME)
                ?.takeIf { it.isNotBlank() } ?: AppSettings.DEFAULT_MODEL_NAME,
            themeMode = ThemeMode.fromStorageKey(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.storageKey))
        )
    }

    private fun readContactRules(): List<ContactRule> {
        val raw = prefs.getString(KEY_CONTACT_RULES_JSON, null) ?: return emptyList()
        return parseContactRulesJson(raw)
    }

    private fun saveContactRules(rules: List<ContactRule>) {
        val json = serializeContactRulesJson(rules)
        prefs.edit().putString(KEY_CONTACT_RULES_JSON, json).apply()
        _contactRules.value = rules
    }

    private fun readReplyLogs(): List<ReplyLogEntry> {
        val raw = prefs.getString(KEY_REPLY_LOGS_JSON, null) ?: return emptyList()
        return parseReplyLogsJson(raw)
    }

    private fun saveReplyLogs(logs: List<ReplyLogEntry>) {
        val json = serializeReplyLogsJson(logs)
        prefs.edit().putString(KEY_REPLY_LOGS_JSON, json).apply()
        _replyLogs.value = logs
    }

    companion object {
        private const val PREFS_NAME = "aurareply_ai_prefs"
        private const val KEY_MASTER_ENABLED = "master_enabled"
        private const val KEY_ENABLED_PACKAGES = "enabled_packages"
        private const val KEY_IGNORE_GROUPS = "ignore_group_chats"
        private const val KEY_REPLY_DELAY = "reply_delay_seconds"
        private const val KEY_BASE_PERSONA = "base_persona_prompt"
        private const val KEY_API_KEY = "gemini_api_key"
        private const val KEY_MODEL_NAME = "gemini_model_name"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_CONTACT_RULES_JSON = "contact_rules_json"
        private const val KEY_REPLY_LOGS_JSON = "reply_logs_json"
        const val MAX_LOGS = 30

        private val logLock = Any()

        @Volatile
        private var instance: AuraPrefsRepository? = null

        fun getInstance(context: Context): AuraPrefsRepository {
            return instance ?: synchronized(this) {
                instance ?: AuraPrefsRepository(context.applicationContext).also { instance = it }
            }
        }

        fun findMatchingContactRule(senderName: String, rules: List<ContactRule>): ContactRule? {
            val normalizedSender = senderName.trim()
            if (normalizedSender.isEmpty()) return null
            // Prefer exact match first, then longest case-insensitive partial match.
            rules.firstOrNull { it.contactName.trim().equals(normalizedSender, ignoreCase = true) }
                ?.let { return it }
            return rules
                .filter { rule ->
                    val name = rule.contactName.trim()
                    name.isNotEmpty() && (
                        normalizedSender.contains(name, ignoreCase = true) ||
                            name.contains(normalizedSender, ignoreCase = true)
                        )
                }
                .maxByOrNull { it.contactName.trim().length }
        }

        fun buildCompositeSystemPrompt(basePersona: String, matchedRule: ContactRule?): String {
            val cleanBase = basePersona.trim().ifEmpty { PersonaPresets.DEFAULT_PROMPT }
            val safetyNote =
                "Keep your response concise and ready to send directly as a single chat reply. Do not add quotation marks, prefixes, or explanations."
            return if (matchedRule != null) {
                buildString {
                    append(cleanBase)
                    append("\n\nSpecial instructions for ")
                    append(matchedRule.contactName.trim())
                    append(": ")
                    append(matchedRule.instructions.trim())
                    append("\n\n")
                    append(safetyNote)
                }
            } else {
                "$cleanBase\n\n$safetyNote"
            }
        }

        fun countRepliesSentToday(
            logs: List<ReplyLogEntry>,
            nowMillis: Long = System.currentTimeMillis()
        ): Int {
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val startOfDay = cal.timeInMillis
            return logs.count { it.timestampMillis >= startOfDay }
        }

        fun serializeContactRulesJson(rules: List<ContactRule>): String {
            val array = JSONArray()
            for (rule in rules) {
                val obj = JSONObject().apply {
                    put("id", rule.id)
                    put("contactName", rule.contactName)
                    put("instructions", rule.instructions)
                    put("createdAtMillis", rule.createdAtMillis)
                }
                array.put(obj)
            }
            return array.toString()
        }

        fun parseContactRulesJson(raw: String): List<ContactRule> {
            return runCatching {
                val array = JSONArray(raw)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val name = obj.optString("contactName", "").trim()
                        val instructions = obj.optString("instructions", "").trim()
                        if (name.isNotEmpty() && instructions.isNotEmpty()) {
                            add(
                                ContactRule(
                                    id = obj.optString("id", UUID.randomUUID().toString()),
                                    contactName = name,
                                    instructions = instructions,
                                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                                )
                            )
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }

        fun serializeReplyLogsJson(logs: List<ReplyLogEntry>): String {
            val array = JSONArray()
            for (log in logs.take(MAX_LOGS)) {
                val obj = JSONObject().apply {
                    put("id", log.id)
                    put("senderName", log.senderName)
                    put("appPackage", log.appPackage)
                    put("appDisplayName", log.appDisplayName)
                    put("incomingMessage", log.incomingMessage)
                    put("aiReply", log.aiReply)
                    put("timestampMillis", log.timestampMillis)
                    if (log.matchedRuleName != null) {
                        put("matchedRuleName", log.matchedRuleName)
                    }
                    put("isSimulated", log.isSimulated)
                }
                array.put(obj)
            }
            return array.toString()
        }

        fun parseReplyLogsJson(raw: String): List<ReplyLogEntry> {
            return runCatching {
                val array = JSONArray(raw)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val sender = obj.optString("senderName", "").trim()
                        val reply = obj.optString("aiReply", "").trim()
                        if (sender.isNotEmpty() && reply.isNotEmpty()) {
                            add(
                                ReplyLogEntry(
                                    id = obj.optString("id", UUID.randomUUID().toString()),
                                    senderName = sender,
                                    appPackage = obj.optString("appPackage", TargetApp.WHATSAPP.packageName),
                                    appDisplayName = obj.optString("appDisplayName", TargetApp.WHATSAPP.displayName),
                                    incomingMessage = obj.optString("incomingMessage", ""),
                                    aiReply = reply,
                                    timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis()),
                                    matchedRuleName = obj.optString("matchedRuleName", "").ifBlank { null },
                                    isSimulated = obj.optBoolean("isSimulated", false)
                                )
                            )
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
