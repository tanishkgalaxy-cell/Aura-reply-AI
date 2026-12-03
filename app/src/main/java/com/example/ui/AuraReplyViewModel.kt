package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AuraPrefsRepository
import com.example.model.ApiConnectionStatus
import com.example.model.AppSettings
import com.example.model.ContactRule
import com.example.model.LogFilter
import com.example.model.ReplyLogEntry
import com.example.model.SimulationResultState
import com.example.model.TargetApp
import com.example.network.GeminiRestClient
import com.example.network.GeminiResult
import com.example.service.NotificationPermissionHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class AuraUiState(
    val settings: AppSettings = AppSettings(),
    val contactRules: List<ContactRule> = emptyList(),
    val allLogs: List<ReplyLogEntry> = emptyList(),
    val filteredLogs: List<ReplyLogEntry> = emptyList(),
    val repliesSentToday: Int = 0,
    val isNotificationAccessGranted: Boolean = false,
    val apiConnectionStatus: ApiConnectionStatus = ApiConnectionStatus.Idle,
    val simulationResult: SimulationResultState = SimulationResultState.Idle,
    val searchQuery: String = "",
    val selectedLogFilter: LogFilter = LogFilter.ALL
)

class AuraReplyViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AuraPrefsRepository.getInstance(application)

    private val isPermissionGranted = MutableStateFlow(
        NotificationPermissionHelper.isNotificationAccessGranted(application)
    )
    private val apiStatus = MutableStateFlow<ApiConnectionStatus>(ApiConnectionStatus.Idle)
    private val simState = MutableStateFlow<SimulationResultState>(SimulationResultState.Idle)
    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(LogFilter.ALL)

    private val transientControls = combine(
        isPermissionGranted,
        apiStatus,
        simState,
        searchQuery,
        selectedFilter
    ) { granted, connection, sim, query, filter ->
        TransientUiHolder(granted, connection, sim, query, filter)
    }

    val uiState: StateFlow<AuraUiState> = combine(
        repository.settings,
        repository.contactRules,
        repository.replyLogs,
        transientControls
    ) { settings, rules, logs, transient ->
        val filtered = filterLogs(logs, transient.searchQuery, transient.selectedFilter)
        AuraUiState(
            settings = settings,
            contactRules = rules,
            allLogs = logs,
            filteredLogs = filtered,
            repliesSentToday = AuraPrefsRepository.countRepliesSentToday(logs),
            isNotificationAccessGranted = transient.permissionGranted,
            apiConnectionStatus = transient.apiStatus,
            simulationResult = transient.simulationResult,
            searchQuery = transient.searchQuery,
            selectedLogFilter = transient.selectedFilter
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AuraUiState(
            settings = repository.settings.value,
            contactRules = repository.contactRules.value,
            allLogs = repository.replyLogs.value,
            filteredLogs = repository.replyLogs.value,
            repliesSentToday = AuraPrefsRepository.countRepliesSentToday(repository.replyLogs.value),
            isNotificationAccessGranted = isPermissionGranted.value
        )
    )

    fun refreshNotificationPermission() {
        isPermissionGranted.value =
            NotificationPermissionHelper.isNotificationAccessGranted(getApplication())
    }

    fun setMasterEnabled(enabled: Boolean) {
        repository.setMasterEnabled(enabled)
    }

    fun setTargetAppEnabled(packageName: String, enabled: Boolean) {
        repository.setAppEnabled(packageName, enabled)
    }

    fun setIgnoreGroupChats(ignore: Boolean) {
        repository.setIgnoreGroupChats(ignore)
    }

    fun setReplyDelaySeconds(seconds: Int) {
        repository.setReplyDelaySeconds(seconds)
    }

    fun cycleThemeMode() {
        val next = repository.settings.value.themeMode.next()
        repository.setThemeMode(next)
    }

    fun saveBasePersonaPrompt(prompt: String) {
        repository.setBasePersonaPrompt(prompt)
    }

    fun saveContactRule(existingId: String?, contactName: String, instructions: String) {
        val cleanName = contactName.trim()
        val cleanInstructions = instructions.trim()
        if (cleanName.isEmpty() || cleanInstructions.isEmpty()) return

        val rule = ContactRule(
            id = existingId ?: UUID.randomUUID().toString(),
            contactName = cleanName,
            instructions = cleanInstructions,
            createdAtMillis = System.currentTimeMillis()
        )
        repository.upsertContactRule(rule)
    }

    fun deleteContactRule(ruleId: String) {
        repository.deleteContactRule(ruleId)
    }

    fun saveApiConfig(apiKey: String, modelName: String) {
        repository.saveApiConfig(apiKey, modelName)
        if (apiStatus.value is ApiConnectionStatus.Error) {
            apiStatus.value = ApiConnectionStatus.Idle
        }
    }

    fun testApiConnection(apiKey: String, modelName: String) {
        val cleanKey = apiKey.trim()
        val cleanModel = modelName.trim().ifEmpty { AppSettings.DEFAULT_MODEL_NAME }
        repository.saveApiConfig(cleanKey, cleanModel)

        viewModelScope.launch {
            apiStatus.value = ApiConnectionStatus.Testing
            when (val result = GeminiRestClient.testConnection(cleanKey, cleanModel)) {
                is GeminiResult.Success -> {
                    apiStatus.value = ApiConnectionStatus.Connected(
                        latencyMs = result.latencyMs,
                        samplePreview = result.text
                    )
                }

                is GeminiResult.Failure -> {
                    apiStatus.value = ApiConnectionStatus.Error(result.errorMessage)
                }
            }
        }
    }

    fun runReplySimulation(
        app: TargetApp,
        senderName: String,
        incomingMessage: String,
        saveToLog: Boolean
    ) {
        val cleanSender = senderName.trim()
        val cleanMessage = incomingMessage.trim()
        if (cleanSender.isEmpty() || cleanMessage.isEmpty()) {
            simState.value = SimulationResultState.Error(
                "Enter both a sender name and an incoming message to simulate."
            )
            return
        }

        val currentSettings = repository.getCurrentSettings()
        if (currentSettings.apiKey.isBlank()) {
            simState.value = SimulationResultState.Error(
                "Save your Gemini API key above before running the reply simulator."
            )
            return
        }

        val rules = repository.getCurrentContactRules()
        val matchedRule = AuraPrefsRepository.findMatchingContactRule(cleanSender, rules)
        val compositePrompt = AuraPrefsRepository.buildCompositeSystemPrompt(
            basePersona = currentSettings.basePersonaPrompt,
            matchedRule = matchedRule
        )

        viewModelScope.launch {
            simState.value = SimulationResultState.Running
            when (
                val result = GeminiRestClient.generateReply(
                    apiKey = currentSettings.apiKey,
                    modelName = currentSettings.modelName,
                    systemPrompt = compositePrompt,
                    senderName = cleanSender,
                    incomingMessage = cleanMessage,
                    appName = app.displayName
                )
            ) {
                is GeminiResult.Success -> {
                    if (saveToLog) {
                        repository.appendReplyLog(
                            ReplyLogEntry(
                                senderName = cleanSender,
                                appPackage = app.packageName,
                                appDisplayName = app.displayName,
                                incomingMessage = cleanMessage,
                                aiReply = result.text,
                                timestampMillis = System.currentTimeMillis(),
                                matchedRuleName = matchedRule?.contactName,
                                isSimulated = true
                            )
                        )
                    }
                    simState.value = SimulationResultState.Success(
                        replyText = result.text,
                        matchedRuleName = matchedRule?.contactName,
                        latencyMs = result.latencyMs,
                        savedToLog = saveToLog
                    )
                }

                is GeminiResult.Failure -> {
                    simState.value = SimulationResultState.Error(result.errorMessage)
                }
            }
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectLogFilter(filter: LogFilter) {
        selectedFilter.value = filter
    }

    fun clearAllLogs() {
        repository.clearReplyLogs()
    }

    private fun filterLogs(
        logs: List<ReplyLogEntry>,
        query: String,
        filter: LogFilter
    ): List<ReplyLogEntry> {
        val trimmedQuery = query.trim()
        return logs.filter { entry ->
            val matchesFilter = when (filter) {
                LogFilter.ALL -> true
                LogFilter.WHATSAPP -> entry.appPackage == TargetApp.WHATSAPP.packageName
                LogFilter.WHATSAPP_BUSINESS -> entry.appPackage == TargetApp.WHATSAPP_BUSINESS.packageName
                LogFilter.INSTAGRAM -> entry.appPackage == TargetApp.INSTAGRAM.packageName
                LogFilter.TELEGRAM -> entry.appPackage == TargetApp.TELEGRAM.packageName
                LogFilter.SIMULATED -> entry.isSimulated
            }
            val matchesQuery = trimmedQuery.isEmpty() ||
                entry.senderName.contains(trimmedQuery, ignoreCase = true) ||
                entry.incomingMessage.contains(trimmedQuery, ignoreCase = true) ||
                entry.aiReply.contains(trimmedQuery, ignoreCase = true) ||
                entry.appDisplayName.contains(trimmedQuery, ignoreCase = true)

            matchesFilter && matchesQuery
        }
    }

    private data class TransientUiHolder(
        val permissionGranted: Boolean,
        val apiStatus: ApiConnectionStatus,
        val simulationResult: SimulationResultState,
        val searchQuery: String,
        val selectedFilter: LogFilter
    )
}
