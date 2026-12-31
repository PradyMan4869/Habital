package com.habital.app.ui.agent

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.habital.app.domain.agent.AgentAction
import com.habital.app.domain.agent.AgentBridgeSchema
import com.habital.app.domain.agent.AgentCommandBatch
import com.habital.app.domain.agent.AgentCommandType
import com.habital.app.domain.agent.AgentValidationResult
import com.habital.app.domain.model.ThemeMode
import com.habital.app.ui.theme.HabitalTheme
import com.habital.app.ui.theme.HabitalThemeTokens
import kotlinx.coroutines.launch

private enum class AgentBridgeTab(val label: String) {
    EXPORT("Export Snapshot"),
    IMPORT("Import Actions"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentBridgeSheet(
    snapshotJson: String,
    onDismiss: () -> Unit,
    onApplyBatch: suspend (AgentCommandBatch) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        AgentBridgeContent(
            snapshotJson = snapshotJson,
            onDismiss = onDismiss,
            onApplyBatch = onApplyBatch,
        )
    }
}

@Composable
internal fun AgentBridgeContent(
    snapshotJson: String,
    onDismiss: () -> Unit,
    onApplyBatch: suspend (AgentCommandBatch) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableStateOf(AgentBridgeTab.EXPORT) }
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var pastedText by remember { mutableStateOf("") }
    var validatedResult by remember { mutableStateOf<AgentValidationResult?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isErrorStatus by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = "AI Agent Bridge (Offline)",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "No built-in AI and no internet. Nothing runs until you review and confirm.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(12.dp))

        TabRow(
            selectedTabIndex = selectedTab.ordinal,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            AgentBridgeTab.entries.forEach { tab ->
                Tab(
                    selected = selectedTab == tab,
                    onClick = {
                        selectedTab = tab
                        statusMessage = null
                    },
                    text = { Text(tab.label) },
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (selectedTab) {
                AgentBridgeTab.EXPORT -> {
                    Text(
                        text = "Copy this snapshot and paste it into any external AI tool. It contains no account or device IDs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = snapshotJson.ifBlank { "No local data yet." },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 10,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    Button(
                        onClick = {
                            clipboard.setText(AnnotatedString(snapshotJson))
                            statusMessage = "Snapshot copied to clipboard."
                            isErrorStatus = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Copy Snapshot")
                    }
                }

                AgentBridgeTab.IMPORT -> {
                    Text(
                        text = "Paste a habital_agent_v1 JSON command batch. Review every action before applying.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = pastedText,
                        onValueChange = {
                            pastedText = it
                            validatedResult = null
                            statusMessage = null
                        },
                        label = { Text("Agent JSON batch") },
                        placeholder = { Text("""{"format":"habital_agent_v1","schemaVersion":1,"actions":[...]}""") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = {
                            val result = AgentBridgeSchema.parseAndValidate(pastedText)
                            validatedResult = result
                            when (result) {
                                is AgentValidationResult.Valid -> {
                                    statusMessage = null
                                    isErrorStatus = false
                                }
                                is AgentValidationResult.Invalid -> {
                                    statusMessage = result.reason
                                    isErrorStatus = true
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Validate & Preview")
                    }

                    val valid = validatedResult as? AgentValidationResult.Valid
                    if (valid != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = valid.summary,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))
                                valid.batch.actions.forEachIndexed { idx, action ->
                                    ActionPreviewRow(index = idx + 1, action = action)
                                }
                            }
                        }

                        Button(
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        onApplyBatch(valid.batch)
                                    }.onSuccess {
                                        statusMessage = "Applied ${valid.batch.actions.size} actions."
                                        isErrorStatus = false
                                        validatedResult = null
                                        pastedText = ""
                                    }.onFailure { err ->
                                        statusMessage = err.message ?: "Could not apply batch. No data changed."
                                        isErrorStatus = true
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Confirm & Apply (${valid.batch.actions.size})")
                        }
                    }
                }
            }

            statusMessage?.let { msg ->
                Surface(
                    color = if (isErrorStatus) {
                        HabitalThemeTokens.colors.bossContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isErrorStatus) {
                            HabitalThemeTokens.colors.onBossContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    }
}

@Composable
private fun ActionPreviewRow(
    index: Int,
    action: AgentAction,
) {
    val label = when (action.type) {
        AgentCommandType.CREATE_HABIT -> "Create habit"
        AgentCommandType.CREATE_TASK -> "Create task"
        AgentCommandType.ADD_SUBTASK -> "Add sub-task"
        AgentCommandType.COMPLETE_TASK -> "Complete task"
    }
    val detail = buildString {
        if (action.title.isNotBlank()) append(action.title)
        if (action.dueDate != null) append(" (due ${action.dueDate})")
        if (action.type == AgentCommandType.CREATE_HABIT) {
            append(" · ${action.category.label} · ${action.scheduleType.name}")
        }
        if (action.type == AgentCommandType.COMPLETE_TASK && action.taskId != null) {
            append("id: ${action.taskId}")
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "$index. $label",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        if (detail.isNotBlank()) {
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Preview(showBackground = true, name = "Agent Bridge Light")
@Composable
private fun AgentBridgeLightPreview() {
    HabitalTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            AgentBridgeContent(
                snapshotJson = "Habital Snapshot (2026-12-31)\nHabits: 2\nTasks: 1",
                onDismiss = {},
                onApplyBatch = {},
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}
