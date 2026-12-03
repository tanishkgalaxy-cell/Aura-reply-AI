package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ContactRule
import com.example.model.PersonaPresets
import com.example.ui.AuraUiState
import com.example.ui.components.AuraCard
import com.example.ui.components.AuraSectionHeader
import com.example.ui.components.ContactMonogramAvatar
import com.example.ui.theme.LocalAuraColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiBrainScreen(
    uiState: AuraUiState,
    onSavePersona: (String) -> Unit,
    onSaveContactRule: (existingId: String?, name: String, instructions: String) -> Unit,
    onDeleteContactRule: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var personaDraft by rememberSaveable { mutableStateOf(uiState.settings.basePersonaPrompt) }
    var showSavedBadge by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.settings.basePersonaPrompt) {
        if (personaDraft != uiState.settings.basePersonaPrompt) {
            personaDraft = uiState.settings.basePersonaPrompt
        }
    }

    LaunchedEffect(showSavedBadge) {
        if (showSavedBadge) {
            delay(1800)
            showSavedBadge = false
        }
    }

    var sheetVisible by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<ContactRule?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "base_persona_card") {
            AuraCard {
                AuraSectionHeader(
                    title = stringResource(R.string.section_base_persona),
                    subtitle = stringResource(R.string.section_base_persona_desc),
                    trailing = {
                        AnimatedVisibility(
                            visible = showSavedBadge,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            val aura = LocalAuraColors.current
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = aura.activeGreenContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = aura.activeGreen,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.persona_saved_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = aura.onActiveGreenContainer
                                    )
                                }
                            }
                        }
                    }
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.persona_presets_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PersonaPresets.all.forEach { preset ->
                        val isSelected = personaDraft.trim() == preset.prompt.trim()
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                personaDraft = preset.prompt
                                onSavePersona(preset.prompt)
                                showSavedBadge = true
                            },
                            label = {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            leadingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            modifier = Modifier.testTag("preset_chip_${preset.id}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = personaDraft,
                    onValueChange = { personaDraft = it },
                    label = { Text(stringResource(R.string.persona_prompt_label)) },
                    placeholder = { Text(stringResource(R.string.persona_prompt_placeholder)) },
                    minLines = 4,
                    maxLines = 7,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("base_persona_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                val hasUnsavedChanges =
                    personaDraft.trim() != uiState.settings.basePersonaPrompt.trim() &&
                        personaDraft.isNotBlank()

                Button(
                    onClick = {
                        onSavePersona(personaDraft)
                        showSavedBadge = true
                    },
                    enabled = personaDraft.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_persona_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Psychology,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (hasUnsavedChanges) {
                            stringResource(R.string.save_persona_cta)
                        } else {
                            stringResource(R.string.save_persona_cta)
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        item(key = "contact_rules_header") {
            AuraSectionHeader(
                title = stringResource(R.string.section_contact_rules),
                subtitle = stringResource(R.string.section_contact_rules_desc),
                trailing = {
                    FilledTonalButton(
                        onClick = {
                            editingRule = null
                            sheetVisible = true
                        },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_rule_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.add_rule_cta),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            )
        }

        if (uiState.contactRules.isEmpty()) {
            item(key = "empty_rules") {
                AuraCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonSearch,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = stringResource(R.string.empty_rules_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.empty_rules_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(
                items = uiState.contactRules,
                key = { it.id }
            ) { rule ->
                ContactRuleCard(
                    rule = rule,
                    onEdit = {
                        editingRule = rule
                        sheetVisible = true
                    },
                    onDelete = { onDeleteContactRule(rule.id) }
                )
            }
        }

        item(key = "brain_bottom_spacer") {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (sheetVisible) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { sheetVisible = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            ContactRuleEditorSheetContent(
                initialRule = editingRule,
                onDismiss = { sheetVisible = false },
                onSave = { name, instructions ->
                    onSaveContactRule(editingRule?.id, name, instructions)
                    sheetVisible = false
                }
            )
        }
    }
}

@Composable
private fun ContactRuleCard(
    rule: ContactRule,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    AuraCard(
        modifier = Modifier.testTag("contact_rule_card_${rule.id}"),
        contentPadding = 16.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ContactMonogramAvatar(name = rule.contactName)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = rule.contactName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = rule.instructions,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_rule_${rule.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.cd_edit_rule),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_rule_${rule.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_rule),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactRuleEditorSheetContent(
    initialRule: ContactRule?,
    onDismiss: () -> Unit,
    onSave: (name: String, instructions: String) -> Unit
) {
    var contactName by remember(initialRule) { mutableStateOf(initialRule?.contactName.orEmpty()) }
    var instructions by remember(initialRule) { mutableStateOf(initialRule?.instructions.orEmpty()) }
    var validationError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 22.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = stringResource(
                if (initialRule == null) R.string.new_rule_title else R.string.edit_rule_title
            ),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        OutlinedTextField(
            value = contactName,
            onValueChange = {
                contactName = it
                validationError = false
            },
            label = { Text(stringResource(R.string.contact_name_label)) },
            placeholder = { Text(stringResource(R.string.contact_name_hint)) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("rule_contact_name_input")
        )

        OutlinedTextField(
            value = instructions,
            onValueChange = {
                instructions = it
                validationError = false
            },
            label = { Text(stringResource(R.string.contact_instructions_label)) },
            placeholder = { Text(stringResource(R.string.contact_instructions_hint)) },
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("rule_instructions_input")
        )

        if (validationError) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
            ) {
                Text(
                    text = stringResource(R.string.rule_validation_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("rule_cancel_button")
            ) {
                Text(stringResource(R.string.cancel_cta))
            }

            Button(
                onClick = {
                    if (contactName.isBlank() || instructions.isBlank()) {
                        validationError = true
                    } else {
                        onSave(contactName, instructions)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("rule_save_button")
            ) {
                Text(stringResource(R.string.save_rule_cta))
            }
        }
    }
}
