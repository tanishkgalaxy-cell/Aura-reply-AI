package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AuraPrefsRepository
import com.example.model.ContactRule
import com.example.model.SimulationResultState
import com.example.model.TargetApp
import com.example.ui.theme.LocalAuraColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReplySimulatorCard(
    contactRules: List<ContactRule>,
    simulationResult: SimulationResultState,
    onRunSimulation: (TargetApp, String, String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var selectedAppName by rememberSaveable { mutableStateOf(TargetApp.WHATSAPP.name) }
    var senderName by rememberSaveable { mutableStateOf("Mom") }
    var incomingMessage by rememberSaveable { mutableStateOf("Kahan ho? Dinner ke liye kab aaoge?") }
    var saveToLog by rememberSaveable { mutableStateOf(true) }

    val selectedApp = remember(selectedAppName) {
        TargetApp.entries.firstOrNull { it.name == selectedAppName } ?: TargetApp.WHATSAPP
    }
    val matchedRule = remember(senderName, contactRules) {
        AuraPrefsRepository.findMatchingContactRule(senderName, contactRules)
    }
    val aura = LocalAuraColors.current

    AuraCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .testTag("simulator_expand_toggle"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Science,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .padding(9.dp)
                            .size(20.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.section_simulator),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.section_simulator_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TargetApp.entries.forEach { app ->
                        FilterChip(
                            selected = selectedApp == app,
                            onClick = { selectedAppName = app.name },
                            label = {
                                Text(
                                    text = app.shortLabel,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            modifier = Modifier.testTag("sim_app_${app.name.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = senderName,
                    onValueChange = { senderName = it },
                    label = { Text(stringResource(R.string.sim_sender_label)) },
                    placeholder = { Text(stringResource(R.string.sim_sender_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sim_sender_input")
                )

                // Live contact-rule match indicator
                val badgeAccent =
                    if (matchedRule != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeAccent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, badgeAccent.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = badgeAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (matchedRule != null) {
                                stringResource(R.string.sim_matched_rule_fmt, matchedRule.contactName)
                            } else {
                                stringResource(R.string.sim_base_persona_only)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeAccent
                        )
                    }
                }

                OutlinedTextField(
                    value = incomingMessage,
                    onValueChange = { incomingMessage = it },
                    label = { Text(stringResource(R.string.sim_message_label)) },
                    placeholder = { Text(stringResource(R.string.sim_message_hint)) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sim_message_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { saveToLog = !saveToLog },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = saveToLog,
                        onCheckedChange = { saveToLog = it },
                        modifier = Modifier.testTag("sim_save_log_checkbox")
                    )
                    Text(
                        text = stringResource(R.string.sim_log_toggle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val isRunning = simulationResult is SimulationResultState.Running
                Button(
                    onClick = {
                        onRunSimulation(selectedApp, senderName, incomingMessage, saveToLog)
                    },
                    enabled = !isRunning,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sim_run_button")
                ) {
                    if (isRunning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(stringResource(R.string.sim_running_label))
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.sim_run_cta),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                when (simulationResult) {
                    is SimulationResultState.Success -> {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sim_result_success"),
                            shape = RoundedCornerShape(16.dp),
                            color = aura.outgoingBubble,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.sim_preview_label),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${simulationResult.latencyMs} ms",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = simulationResult.replyText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    is SimulationResultState.Error -> {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sim_result_error"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = simulationResult.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    else -> Unit
                }
            }
        }
    }
}
