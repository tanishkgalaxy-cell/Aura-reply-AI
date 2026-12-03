package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ApiConnectionStatus
import com.example.model.LogFilter
import com.example.model.ReplyLogEntry
import com.example.model.TargetApp
import com.example.ui.AuraUiState
import com.example.ui.components.AuraCard
import com.example.ui.components.AuraSectionHeader
import com.example.ui.components.ReplySimulatorCard
import com.example.ui.components.formatLogTimestamp
import com.example.ui.components.targetAppAccentColor
import com.example.ui.theme.LocalAuraColors
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay

@Composable
fun LogsAndApiScreen(
    uiState: AuraUiState,
    onSaveApiConfig: (apiKey: String, modelName: String) -> Unit,
    onTestApiConnection: (apiKey: String, modelName: String) -> Unit,
    onRunSimulation: (TargetApp, String, String, Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectLogFilter: (LogFilter) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    var apiKeyInput by rememberSaveable { mutableStateOf(uiState.settings.apiKey) }
    var modelNameInput by rememberSaveable { mutableStateOf(uiState.settings.modelName) }
    var keyVisible by rememberSaveable { mutableStateOf(false) }
    var showSavedBanner by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.settings.apiKey, uiState.settings.modelName) {
        if (apiKeyInput.isEmpty() && uiState.settings.apiKey.isNotEmpty()) {
            apiKeyInput = uiState.settings.apiKey
        }
        if (modelNameInput.isEmpty() && uiState.settings.modelName.isNotEmpty()) {
            modelNameInput = uiState.settings.modelName
        }
    }

    LaunchedEffect(showSavedBanner) {
        if (showSavedBanner) {
            delay(2_000)
            showSavedBanner = false
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "gemini_api_setup") {
            GeminiApiSetupCard(
                apiKey = apiKeyInput,
                modelName = modelNameInput,
                keyVisible = keyVisible,
                showSavedBanner = showSavedBanner,
                connectionStatus = uiState.apiConnectionStatus,
                onApiKeyChange = { apiKeyInput = it },
                onModelNameChange = { modelNameInput = it },
                onToggleKeyVisibility = { keyVisible = !keyVisible },
                onSave = {
                    onSaveApiConfig(apiKeyInput, modelNameInput)
                    showSavedBanner = true
                },
                onTestConnection = {
                    onTestApiConnection(apiKeyInput, modelNameInput)
                }
            )
        }

        item(key = "reply_simulator") {
            ReplySimulatorCard(
                contactRules = uiState.contactRules,
                simulationResult = uiState.simulationResult,
                onRunSimulation = onRunSimulation
            )
        }

        item(key = "logs_header_and_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AuraSectionHeader(
                    title = stringResource(R.string.section_recent_logs),
                    subtitle = "${uiState.allLogs.size} of 30 recent replies stored locally",
                    trailing = {
                        if (uiState.allLogs.isNotEmpty()) {
                            TextButton(
                                onClick = { showClearDialog = true },
                                modifier = Modifier.testTag("clear_logs_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.clear_logs_cta),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                )

                // Search field + App Filter Chips
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(stringResource(R.string.search_logs_hint)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.testTag("clear_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_search)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("logs_search_input")
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(LogFilter.entries, key = { it.name }) { filter ->
                        FilterChip(
                            selected = uiState.selectedLogFilter == filter,
                            onClick = { onSelectLogFilter(filter) },
                            label = {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            modifier = Modifier.testTag("log_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }
        }

        if (uiState.filteredLogs.isEmpty()) {
            item(key = "empty_logs_state") {
                val isFilteredEmpty = uiState.allLogs.isNotEmpty()
                AuraCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forum,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = stringResource(
                                if (isFilteredEmpty) R.string.empty_search_logs_title else R.string.empty_logs_title
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(
                                if (isFilteredEmpty) R.string.empty_search_logs_desc else R.string.empty_logs_desc
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(
                items = uiState.filteredLogs,
                key = { it.id }
            ) { entry ->
                ReplyLogChatCard(entry = entry)
            }
        }

        item(key = "logs_bottom_spacer") {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.clear_logs_dialog_title)) },
            text = { Text(stringResource(R.string.clear_logs_dialog_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearLogs()
                        showClearDialog = false
                    },
                    modifier = Modifier.testTag("confirm_clear_logs_button")
                ) {
                    Text(
                        text = stringResource(R.string.clear_logs_confirm),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.cancel_cta))
                }
            }
        )
    }
}

@Composable
private fun GeminiApiSetupCard(
    apiKey: String,
    modelName: String,
    keyVisible: Boolean,
    showSavedBanner: Boolean,
    connectionStatus: ApiConnectionStatus,
    onApiKeyChange: (String) -> Unit,
    onModelNameChange: (String) -> Unit,
    onToggleKeyVisibility: () -> Unit,
    onSave: () -> Unit,
    onTestConnection: () -> Unit
) {
    val aura = LocalAuraColors.current

    AuraCard {
        AuraSectionHeader(
            title = stringResource(R.string.section_gemini_setup),
            subtitle = stringResource(R.string.section_gemini_setup_desc)
        )

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = apiKey,
            onValueChange = onApiKeyChange,
            label = { Text(stringResource(R.string.api_key_label)) },
            placeholder = { Text(stringResource(R.string.api_key_hint)) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                IconButton(
                    onClick = onToggleKeyVisibility,
                    modifier = Modifier.testTag("toggle_api_key_visibility")
                ) {
                    Icon(
                        imageVector = if (keyVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = stringResource(R.string.cd_toggle_api_key_visibility)
                    )
                }
            },
            visualTransformation = if (keyVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("api_key_input")
        )

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = modelName,
            onValueChange = onModelNameChange,
            label = { Text(stringResource(R.string.model_name_label)) },
            placeholder = { Text(stringResource(R.string.model_name_hint)) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Memory,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            },
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("model_name_input")
        )

        Spacer(modifier = Modifier.height(14.dp))

        val isTesting = connectionStatus is ApiConnectionStatus.Testing

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilledTonalButton(
                onClick = onSave,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(0.42f)
                    .height(48.dp)
                    .testTag("save_api_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.save_api_cta),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Button(
                onClick = onTestConnection,
                enabled = !isTesting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(0.58f)
                    .height(48.dp)
                    .testTag("test_api_button")
            ) {
                if (isTesting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.testing_api_label))
                } else {
                    Icon(
                        imageVector = Icons.Rounded.NetworkCheck,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.test_api_cta),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        AnimatedVisibility(visible = showSavedBanner) {
            Text(
                text = stringResource(R.string.api_saved_hint),
                style = MaterialTheme.typography.labelMedium,
                color = aura.activeGreen,
                modifier = Modifier.padding(top = 10.dp)
            )
        }

        AnimatedContent(
            targetState = connectionStatus,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "api_status_badge"
        ) { status ->
            when (status) {
                is ApiConnectionStatus.Connected -> {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .testTag("api_status_connected"),
                        shape = RoundedCornerShape(14.dp),
                        color = aura.activeGreenContainer,
                        border = BorderStroke(1.dp, aura.activeGreen.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = aura.activeGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Connected (${status.latencyMs} ms)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = aura.onActiveGreenContainer
                                )
                                Text(
                                    text = status.samplePreview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = aura.onActiveGreenContainer.copy(alpha = 0.85f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                is ApiConnectionStatus.Error -> {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .testTag("api_status_error"),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = status.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                else -> Unit
            }
        }
    }
}

@Composable
private fun ReplyLogChatCard(entry: ReplyLogEntry) {
    val aura = LocalAuraColors.current
    val appAccent = targetAppAccentColor(entry.appPackage)

    AuraCard(
        modifier = Modifier.testTag("reply_log_card_${entry.id}"),
        contentPadding = 16.dp
    ) {
        // Header row: Sender + App badge + Time
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = entry.senderName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Surface(
                    shape = RoundedCornerShape(50),
                    color = appAccent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = entry.appDisplayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = appAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                if (entry.isSimulated) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = stringResource(R.string.log_simulated_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Text(
                text = formatLogTimestamp(entry.timestampMillis),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (!entry.matchedRuleName.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "Rule: ${entry.matchedRuleName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Incoming bubble (left aligned)
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterStart
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .background(
                        color = aura.incomingBubble,
                        shape = RoundedCornerShape(
                            topStart = 6.dp,
                            topEnd = 16.dp,
                            bottomEnd = 16.dp,
                            bottomStart = 16.dp
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.log_incoming_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = entry.incomingMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Outgoing AI Reply bubble (right aligned)
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterEnd
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .background(
                        color = aura.outgoingBubble,
                        shape = RoundedCornerShape(
                            topStart = 16.dp,
                            topEnd = 6.dp,
                            bottomEnd = 16.dp,
                            bottomStart = 16.dp
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.log_ai_reply_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = entry.aiReply,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
