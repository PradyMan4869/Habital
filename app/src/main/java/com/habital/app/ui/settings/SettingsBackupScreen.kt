package com.habital.app.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.habital.app.data.audio.AmbientMixState
import com.habital.app.data.backup.BackupPayload
import com.habital.app.data.backup.BackupSummary
import com.habital.app.data.backup.BackupValidationResult
import com.habital.app.data.backup.MergeResult
import com.habital.app.domain.agent.AgentCommandBatch
import com.habital.app.domain.model.ThemeMode
import com.habital.app.ui.agent.AgentBridgeSheet
import com.habital.app.ui.audio.AmbientMixerSheet
import com.habital.app.ui.sync.QrSyncSheet
import com.habital.app.ui.theme.HabitalTheme
import com.habital.app.ui.theme.HabitalThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val notificationsEnabled: Boolean = false,
    val digestHour: Int = 20,
    val digestMinute: Int = 0,
    val isGlobalPaused: Boolean = false,
    val ambientMix: AmbientMixState = AmbientMixState(),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBackupScreen(
    state: SettingsUiState,
    onBack: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onNotificationsToggle: (Boolean) -> Unit,
    onDigestTimeChange: (hour: Int, minute: Int) -> Unit,
    onGlobalPauseToggle: (Boolean) -> Unit,
    onExportBackupJson: suspend () -> String,
    onValidateImportJson: (String) -> BackupValidationResult,
    onApplyImport: suspend (BackupPayload) -> Unit,
    onApplyMergeImport: (suspend (BackupPayload) -> MergeResult)? = null,
    onReplayOnboarding: () -> Unit = {},
    onAmbientMixChange: (AmbientMixState) -> Unit = {},
    onResetProgress: suspend () -> Unit = {},
    onDeleteAllData: suspend () -> Unit = {},
    onSendTestNotification: () -> Unit = {},
    agentSnapshotJson: String = "",
    onApplyAgentBatch: suspend (AgentCommandBatch) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isErrorStatus by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<BackupValidationResult.Valid?>(null) }
    var pendingImportFromQr by remember { mutableStateOf(false) }
    var showQrSyncSheet by remember { mutableStateOf(false) }
    var showAmbientSheet by remember { mutableStateOf(false) }
    var showResetProgressDialog by remember { mutableStateOf(false) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }
    var showAgentBridgeSheet by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onNotificationsToggle(true)
            statusMessage = "Reminders enabled."
            isErrorStatus = false
        } else {
            onNotificationsToggle(false)
            statusMessage = "Notification permission denied. Habital works without reminders."
            isErrorStatus = true
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = onExportBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open the selected file.")
                }
            }.onSuccess {
                statusMessage = "Backup saved."
                isErrorStatus = false
            }.onFailure { err ->
                statusMessage = err.message ?: "Backup export failed."
                isErrorStatus = true
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: error("Could not read the selected file.")
                }
            }.onSuccess { rawJson ->
                when (val result = onValidateImportJson(rawJson)) {
                    is BackupValidationResult.Valid -> {
                        pendingImport = result
                        statusMessage = null
                        isErrorStatus = false
                    }
                    is BackupValidationResult.Invalid -> {
                        statusMessage = result.reason
                        isErrorStatus = true
                    }
                }
            }.onFailure { err ->
                statusMessage = err.message ?: "Could not open backup file."
                isErrorStatus = true
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
            // Theme card
            SettingsSectionCard(title = "Theme") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThemeOptionChip(
                        label = "System",
                        selected = state.themeMode == ThemeMode.SYSTEM,
                        onClick = { onThemeModeChange(ThemeMode.SYSTEM) },
                        modifier = Modifier.weight(1f),
                    )
                    ThemeOptionChip(
                        label = "Light",
                        selected = state.themeMode == ThemeMode.LIGHT,
                        onClick = { onThemeModeChange(ThemeMode.LIGHT) },
                        modifier = Modifier.weight(1f),
                    )
                    ThemeOptionChip(
                        label = "Dark",
                        selected = state.themeMode == ThemeMode.DARK,
                        onClick = { onThemeModeChange(ThemeMode.DARK) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Local reminders card
            SettingsSectionCard(title = "Local reminders") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Daily expedition digest",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "One local reminder each day.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.notificationsEnabled,
                        onCheckedChange = { enabled ->
                            if (!enabled) {
                                onNotificationsToggle(false)
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS,
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    onNotificationsToggle(true)
                                } else {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            } else {
                                onNotificationsToggle(true)
                            }
                        },
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Digest time",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val nextHour = (state.digestHour + 23) % 24
                                onDigestTimeChange(nextHour, state.digestMinute)
                            },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Earlier hour")
                        }
                        Text(
                            text = String.format(Locale.US, "%02d:%02d", state.digestHour, state.digestMinute),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                        IconButton(
                            onClick = {
                                val nextHour = (state.digestHour + 1) % 24
                                onDigestTimeChange(nextHour, state.digestMinute)
                            },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Later hour")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Android Doze mode may shift reminder timing slightly. Habital uses battery-friendly background work instead of exact alarms.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        onSendTestNotification()
                        statusMessage = "Test notification requested."
                        isErrorStatus = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Send Test Notification")
                }
            }

            // Vacation / global pause mode card
            SettingsSectionCard(title = "Pause mode") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.PauseCircle,
                            contentDescription = null,
                            tint = if (state.isGlobalPaused) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Column {
                            Text(
                                text = "Pause all habits",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Paused days never add miss penalties.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = state.isGlobalPaused,
                        onCheckedChange = onGlobalPauseToggle,
                    )
                }
            }

            // Ambient Audio card
            SettingsSectionCard(title = "Ambient audio") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = if (state.ambientMix.enabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Column {
                            Text(
                                text = "Local soundscape",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Generated locally. Adds 0 KB of audio files.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = state.ambientMix.enabled,
                        onCheckedChange = { enabled ->
                            onAmbientMixChange(state.ambientMix.copy(enabled = enabled))
                        },
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showAmbientSheet = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Open Sound Mixer")
                }
            }

            // Traveler & Story card
            SettingsSectionCard(title = "Traveler and story") {
                Text(
                    text = "Update your traveler name or class, or replay the intro.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onReplayOnboarding,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Edit Avatar / Replay Intro")
                }
            }

            // Backup & restore card
            SettingsSectionCard(title = "Backup and restore") {
                Text(
                    text = "Export a JSON backup file or restore one from this phone. Existing data changes only after you confirm.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            val fileName = "habital-backup-${LocalDate.now()}.json"
                            exportLauncher.launch(fileName)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export")
                    }
                    OutlinedButton(
                        onClick = {
                            importLauncher.launch(arrayOf("application/json", "text/plain"))
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showQrSyncSheet = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sync with another device (QR)")
                }

                statusMessage?.let { message ->
                    Spacer(modifier = Modifier.height(10.dp))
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
                            text = message,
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

            // AI Agent Bridge (Offline) card
            SettingsSectionCard(title = "AI Agent Bridge (Offline)") {
                Text(
                    text = "No built-in AI and no internet. Copy a local snapshot or import validated commands after review.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showAgentBridgeSheet = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Default.SmartToy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open AI Agent Bridge")
                }
            }

            // Data & Reset card
            SettingsSectionCard(title = "Data and reset") {
                Text(
                    text = "These actions cannot be undone. Export a backup first if you want a copy.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showResetProgressDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = null,
                        tint = HabitalThemeTokens.colors.boss,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Reset Streaks & Progress",
                        color = HabitalThemeTokens.colors.boss,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showDeleteAllDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteForever,
                        contentDescription = null,
                        tint = HabitalThemeTokens.colors.boss,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Delete All Local Data",
                        color = HabitalThemeTokens.colors.boss,
                    )
                }
            }

            // Privacy card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp),
                    )
                    Column {
                        Text(
                            text = "Offline by design",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "No internet permission. Camera is optional for offline QR sync only.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showAgentBridgeSheet) {
        AgentBridgeSheet(
            snapshotJson = agentSnapshotJson,
            onDismiss = { showAgentBridgeSheet = false },
            onApplyBatch = onApplyAgentBatch,
        )
    }

    if (showAmbientSheet) {
        AmbientMixerSheet(
            state = state.ambientMix,
            onDismiss = { showAmbientSheet = false },
            onStateChange = onAmbientMixChange,
        )
    }

    if (showResetProgressDialog) {
        AlertDialog(
            onDismissRequest = { showResetProgressDialog = false },
            title = { Text("Reset streaks and progress?") },
            text = {
                Text("This keeps your habits and schedules. It clears check-ins, SRHI logs, and pause periods, and resets campaign damage to 0.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetProgressDialog = false
                        scope.launch {
                            runCatching { onResetProgress() }
                                .onSuccess {
                                    statusMessage = "Progress reset."
                                    isErrorStatus = false
                                }
                                .onFailure { err ->
                                    statusMessage = err.message ?: "Could not reset progress."
                                    isErrorStatus = true
                                }
                        }
                    },
                ) {
                    Text("Reset", color = HabitalThemeTokens.colors.boss)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetProgressDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            title = { Text("Delete all local data?") },
            text = {
                Text("This wipes all habits, check-ins, campaign progress, and settings. You will return to the welcome screen.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteAllDialog = false
                        scope.launch {
                            runCatching { onDeleteAllData() }
                                .onSuccess {
                                    statusMessage = "All local data deleted."
                                    isErrorStatus = false
                                }
                                .onFailure { err ->
                                    statusMessage = err.message ?: "Could not delete data."
                                    isErrorStatus = true
                                }
                        }
                    },
                ) {
                    Text("Delete all", color = HabitalThemeTokens.colors.boss)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showQrSyncSheet) {
        QrSyncSheet(
            onDismiss = { showQrSyncSheet = false },
            onExportBackupJson = onExportBackupJson,
            onValidateImportJson = onValidateImportJson,
            onValidBackupScanned = { valid ->
                showQrSyncSheet = false
                pendingImportFromQr = true
                pendingImport = valid
            },
        )
    }

    pendingImport?.let { valid ->
        ImportConfirmationDialog(
            summary = valid.summary,
            fromQrSync = pendingImportFromQr,
            canMerge = onApplyMergeImport != null,
            onDismiss = {
                pendingImport = null
                pendingImportFromQr = false
            },
            onConfirmMerge = {
                val payload = valid.payload
                pendingImport = null
                pendingImportFromQr = false
                scope.launch {
                    runCatching {
                        val merger = onApplyMergeImport
                        if (merger != null) {
                            val result = merger(payload)
                            statusMessage = buildString {
                                append("Synced. Added ${result.addedEventsCount} check-ins")
                                if (result.addedHabitsCount > 0) {
                                    append(", ${result.addedHabitsCount} habits")
                                }
                                if (result.upgradedEventsCount > 0) {
                                    append(". Upgraded ${result.upgradedEventsCount} penalties")
                                }
                                append(".")
                            }
                        } else {
                            onApplyImport(payload)
                            statusMessage = "Backup restored."
                        }
                        isErrorStatus = false
                    }.onFailure { err ->
                        statusMessage = err.message ?: "Sync failed. Existing data stayed safe."
                        isErrorStatus = true
                    }
                }
            },
            onConfirmReplace = {
                val payload = valid.payload
                pendingImport = null
                pendingImportFromQr = false
                scope.launch {
                    runCatching {
                        onApplyImport(payload)
                    }.onSuccess {
                        statusMessage = "Backup restored."
                        isErrorStatus = false
                    }.onFailure { err ->
                        statusMessage = err.message ?: "Restore failed. Existing data stayed safe."
                        isErrorStatus = true
                    }
                }
            },
        )
    }
}

@Composable
private fun ImportConfirmationDialog(
    summary: BackupSummary,
    fromQrSync: Boolean,
    canMerge: Boolean,
    onDismiss: () -> Unit,
    onConfirmMerge: () -> Unit,
    onConfirmReplace: () -> Unit,
) {
    val yearsText = if (summary.campaignYears.isEmpty()) {
        "None"
    } else {
        summary.campaignYears.sorted().joinToString(", ")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (fromQrSync) "Sync scanned data?" else "Import this backup?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (canMerge) {
                        "Smart Merge combines both devices, keeps the higher damage, and fixes false misses."
                    } else {
                        "This replaces all local data on this phone."
                    },
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text("Habits: ${summary.habitCount}", style = MaterialTheme.typography.bodyMedium)
                Text("Check-ins: ${summary.completionEventCount}", style = MaterialTheme.typography.bodyMedium)
                Text("SRHI responses: ${summary.srhiResponseCount}", style = MaterialTheme.typography.bodyMedium)
                Text("Campaign years: $yearsText", style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            Button(onClick = if (canMerge) onConfirmMerge else onConfirmReplace) {
                Text(if (canMerge) "Smart Merge" else "Replace")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (canMerge) {
                    TextButton(onClick = onConfirmReplace) {
                        Text("Replace All")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
    )
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, HabitalThemeTokens.colors.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ThemeOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        modifier = modifier,
    )
}

@Preview(showBackground = true, name = "Settings Light")
@Composable
private fun SettingsLightPreview() {
    HabitalTheme(themeMode = ThemeMode.LIGHT) {
        SettingsBackupScreen(
            state = SettingsUiState(notificationsEnabled = true),
            onBack = {},
            onThemeModeChange = {},
            onNotificationsToggle = {},
            onDigestTimeChange = { _, _ -> },
            onGlobalPauseToggle = {},
            onExportBackupJson = { "{}" },
            onValidateImportJson = { BackupValidationResult.Invalid("Sample") },
            onApplyImport = {},
        )
    }
}

@Preview(showBackground = true, name = "Settings Dark")
@Composable
private fun SettingsDarkPreview() {
    HabitalTheme(themeMode = ThemeMode.DARK) {
        SettingsBackupScreen(
            state = SettingsUiState(themeMode = ThemeMode.DARK, isGlobalPaused = true),
            onBack = {},
            onThemeModeChange = {},
            onNotificationsToggle = {},
            onDigestTimeChange = { _, _ -> },
            onGlobalPauseToggle = {},
            onExportBackupJson = { "{}" },
            onValidateImportJson = { BackupValidationResult.Invalid("Sample") },
            onApplyImport = {},
        )
    }
}
