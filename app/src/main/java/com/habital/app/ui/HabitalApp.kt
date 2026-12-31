package com.habital.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.habital.app.BuildConfig
import com.habital.app.HabitalApplication
import com.habital.app.data.preferences.UserPreferencesData
import com.habital.app.domain.agent.AgentBridgeSchema
import com.habital.app.domain.analytics.AnalyticsEngine
import com.habital.app.domain.model.SrhiInstrument
import com.habital.app.domain.scheduling.ScheduleEvaluator
import com.habital.app.ui.analytics.AnalyticsScreen
import com.habital.app.ui.analytics.AnalyticsViewModel
import com.habital.app.ui.audio.AmbientMixerSheet
import com.habital.app.ui.campaign.BossCard
import com.habital.app.ui.campaign.CampaignScreen
import com.habital.app.ui.campaign.CampaignViewModel
import com.habital.app.ui.habitdetail.HabitDetailScreen
import com.habital.app.ui.habitdetail.HabitDetailUiState
import com.habital.app.ui.habitdetail.HabitEditorSheet
import com.habital.app.ui.hero.HeroScreen
import com.habital.app.ui.hero.HeroViewModel
import com.habital.app.ui.onboarding.OnboardingScreen
import com.habital.app.ui.settings.SettingsBackupScreen
import com.habital.app.ui.settings.SettingsUiState
import com.habital.app.ui.srhi.SrhiCheckInSheet
import com.habital.app.ui.theme.HabitalThemeTokens
import com.habital.app.ui.today.TodayScreen
import com.habital.app.ui.today.TodayViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

private enum class HabitalTab(
    val label: String,
    val icon: ImageVector,
) {
    TODAY("Today", Icons.Rounded.CheckCircle),
    CAMPAIGN("Campaign", Icons.Rounded.Shield),
    HERO("Hero", Icons.Rounded.Person),
    ANALYTICS("Analytics", Icons.Rounded.BarChart),
}

private sealed interface OverlayRoute {
    data object Settings : OverlayRoute
    data class HabitDetail(val habitId: String) : OverlayRoute
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitalApp(
    app: HabitalApplication,
) {
    val repository = app.habitRepository
    val prefs by app.userPreferences.preferences.collectAsState(initial = UserPreferencesData())
    val allHabits by repository.habits.collectAsState(initial = emptyList())
    val allRules by repository.scheduleRules.collectAsState(initial = emptyList())
    val allEvents by repository.completionEvents.collectAsState(initial = emptyList())
    val allPauses by repository.pausePeriods.collectAsState(initial = emptyList())
    val allSrhi by repository.srhiResponses.collectAsState(initial = emptyList())
    val allTasks by repository.tasks.collectAsState(initial = emptyList())
    val allSubTasks by repository.subTasks.collectAsState(initial = emptyList())

    val todayViewModel: TodayViewModel = viewModel(factory = TodayViewModel.factory(repository))
    val campaignViewModel: CampaignViewModel = viewModel(factory = CampaignViewModel.factory(repository))
    val heroViewModel: HeroViewModel = viewModel(factory = HeroViewModel.factory(repository))
    val analyticsViewModel: AnalyticsViewModel = viewModel(factory = AnalyticsViewModel.Factory(repository))

    val todayState by todayViewModel.uiState.collectAsState()
    val campaignState by campaignViewModel.uiState.collectAsState()
    val heroState by heroViewModel.uiState.collectAsState()
    val analyticsState by analyticsViewModel.uiState.collectAsState()

    var currentTab by remember { mutableStateOf(HabitalTab.TODAY) }
    var overlayRoute by remember { mutableStateOf<OverlayRoute?>(null) }
    var selectedExpandedHabitId by remember { mutableStateOf<String?>(null) }

    var showCreateHabitSheet by remember { mutableStateOf(false) }
    var editingHabitId by remember { mutableStateOf<String?>(null) }
    var activeSrhiTarget by remember { mutableStateOf<Pair<String, SrhiInstrument>?>(null) }
    var showOnboardingOverlay by remember { mutableStateOf(false) }
    var showAmbientSheet by remember { mutableStateOf(false) }
    var onboardingLoaded by remember { mutableStateOf(false) }

    val ambientMix = prefs.toAmbientMixState()
    LaunchedEffect(ambientMix) {
        app.ambientAudioEngine.updateState(ambientMix)
    }

    LaunchedEffect(prefs, allHabits) {
        if (!onboardingLoaded && prefs.activeCampaignId != null) {
            onboardingLoaded = true
        }
    }

    val shouldShowAutoOnboarding = !prefs.onboardingCompleted && allHabits.isEmpty() && onboardingLoaded

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(todayViewModel) {
        todayViewModel.feedback.collectLatest { event ->
            val result = snackbarHostState.showSnackbar(
                message = event.text,
                actionLabel = if (event.undoHabitId != null) "Undo" else null,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed && event.undoHabitId != null) {
                todayViewModel.undoHabit(event.undoHabitId)
            }
        }
    }

    BackHandler(
        enabled = showAmbientSheet || showOnboardingOverlay || overlayRoute != null || selectedExpandedHabitId != null || currentTab != HabitalTab.TODAY,
    ) {
        when {
            showAmbientSheet -> showAmbientSheet = false
            showOnboardingOverlay -> showOnboardingOverlay = false
            overlayRoute != null -> overlayRoute = null
            selectedExpandedHabitId != null -> selectedExpandedHabitId = null
            currentTab != HabitalTab.TODAY -> currentTab = HabitalTab.TODAY
        }
    }

    if (showOnboardingOverlay || shouldShowAutoOnboarding) {
        val activeCampaignDef = repository.campaignDefinitions.firstOrNull {
            it.campaignId == campaignState.campaignId
        } ?: repository.campaignDefinitions.firstOrNull()
        OnboardingScreen(
            campaignTitle = activeCampaignDef?.title ?: "Habital Expedition",
            worldIntro = activeCampaignDef?.worldIntro.orEmpty(),
            whyWeJourney = activeCampaignDef?.whyWeJourney.orEmpty(),
            enemyProfile = activeCampaignDef?.boss?.enemyProfile.orEmpty(),
            initialAvatarName = prefs.avatarName,
            initialAvatarClass = prefs.avatarClass,
            onFinish = { name, avatarClass ->
                showOnboardingOverlay = false
                scope.launch {
                    app.userPreferences.setAvatarName(name)
                    app.userPreferences.setAvatarClass(avatarClass)
                    app.userPreferences.setOnboardingCompleted(true)
                }
            },
            onAddFirstHabit = { name, avatarClass ->
                showOnboardingOverlay = false
                scope.launch {
                    app.userPreferences.setAvatarName(name)
                    app.userPreferences.setAvatarClass(avatarClass)
                    app.userPreferences.setOnboardingCompleted(true)
                    currentTab = HabitalTab.TODAY
                    showCreateHabitSheet = true
                }
            },
            onSkip = if (showOnboardingOverlay) {
                { showOnboardingOverlay = false }
            } else {
                {
                    showOnboardingOverlay = false
                    scope.launch {
                        app.userPreferences.setOnboardingCompleted(true)
                    }
                }
            },
        )
        return
    }

    when (val route = overlayRoute) {
        is OverlayRoute.Settings -> {
            val today = ScheduleEvaluator.logicalDate(Instant.now(), ZoneId.systemDefault())
            val isGlobalPaused = allPauses.any { pause ->
                pause.habitId == null &&
                    !today.isBefore(pause.startDate) &&
                    (pause.endDate == null || !today.isAfter(pause.endDate))
            }
            SettingsBackupScreen(
                state = SettingsUiState(
                    themeMode = prefs.themeMode,
                    notificationsEnabled = prefs.notificationsEnabled,
                    digestHour = prefs.digestHour,
                    digestMinute = prefs.digestMinute,
                    isGlobalPaused = isGlobalPaused,
                    ambientMix = ambientMix,
                ),
                onBack = { overlayRoute = null },
                onThemeModeChange = { mode ->
                    scope.launch { app.userPreferences.setThemeMode(mode) }
                },
                onNotificationsToggle = { enabled ->
                    scope.launch {
                        app.userPreferences.setNotificationsEnabled(enabled)
                        if (enabled) {
                            app.reminderScheduler.scheduleDailyDigest(prefs.digestHour, prefs.digestMinute)
                        } else {
                            app.reminderScheduler.cancelDailyDigest()
                        }
                    }
                },
                onDigestTimeChange = { hour, minute ->
                    scope.launch {
                        app.userPreferences.setDigestTime(hour, minute)
                        if (prefs.notificationsEnabled) {
                            app.reminderScheduler.scheduleDailyDigest(hour, minute)
                        }
                    }
                },
                onGlobalPauseToggle = { enabled ->
                    scope.launch { repository.setGlobalPause(enabled) }
                },
                onExportBackupJson = {
                    repository.exportBackupJson(appVersion = BuildConfig.VERSION_NAME)
                },
                onValidateImportJson = { raw ->
                    repository.validateImportJson(raw)
                },
                onApplyImport = { payload ->
                    repository.applyValidatedImport(payload)
                },
                onApplyMergeImport = { payload ->
                    repository.applyMergedImport(payload, appVersion = BuildConfig.VERSION_NAME)
                },
                onReplayOnboarding = {
                    showOnboardingOverlay = true
                },
                onAmbientMixChange = { nextMix ->
                    scope.launch {
                        app.userPreferences.setAmbientMix(nextMix)
                        app.ambientAudioEngine.updateState(nextMix)
                    }
                },
                onResetProgress = {
                    repository.resetProgressAndStreaks()
                },
                onDeleteAllData = {
                    app.ambientAudioEngine.stop()
                    repository.deleteAllLocalData()
                    overlayRoute = null
                    currentTab = HabitalTab.TODAY
                },
                onSendTestNotification = {
                    app.reminderScheduler.sendTestNotificationNow()
                },
                agentSnapshotJson = AgentBridgeSchema.formatSnapshotPrompt(
                    today = today,
                    habits = allHabits,
                    tasks = allTasks,
                ),
                onApplyAgentBatch = { batch ->
                    repository.applyAgentCommandBatch(batch)
                },
            )
        }

        is OverlayRoute.HabitDetail -> {
            val habit = allHabits.firstOrNull { it.id == route.habitId }
            if (habit == null) {
                overlayRoute = null
            } else {
                val today = ScheduleEvaluator.logicalDate(Instant.now(), ZoneId.systemDefault())
                val habitRules = allRules.filter { it.habitId == habit.id }
                val activeRule = ScheduleEvaluator.activeRuleOn(today, habitRules)
                val habitEvents = allEvents.filter { it.habitId == habit.id }
                val completionDates = habitEvents.map { it.logicalDate }.toSet()
                val miniHeatmap = AnalyticsEngine.buildHeatmap(
                    endDate = today,
                    weeks = 16,
                    habits = listOf(habit),
                    rulesByHabit = mapOf(habit.id to habitRules),
                    completionsByHabit = mapOf(habit.id to completionDates),
                    pauses = allPauses,
                )
                val srhiHistory = allSrhi
                    .filter { it.habitId == habit.id }
                    .sortedBy { it.logicalDate }
                val linkedTasks = allTasks.filter { it.linkedHabitId == habit.id }
                val subTasksByTask = allSubTasks.groupBy { it.taskId }

                HabitDetailScreen(
                    state = HabitDetailUiState(
                        habit = habit,
                        activeRule = activeRule,
                        miniHeatmapCells = miniHeatmap,
                        srhiHistory = srhiHistory,
                        completedCount = habitEvents.size,
                        totalDamage = habitEvents.sumOf { it.damageDealt },
                        linkedTasks = linkedTasks,
                        subTasksByTask = subTasksByTask,
                    ),
                    onBack = { overlayRoute = null },
                    onEditSchedule = { editingHabitId = habit.id },
                    onLaunchFullSrhi = {
                        activeSrhiTarget = habit.id to SrhiInstrument.SRHI_12
                    },
                    onArchive = {
                        scope.launch {
                            repository.archiveHabit(habit.id, archived = true)
                            overlayRoute = null
                        }
                    },
                    onAddLinkedTask = { title, dueDate ->
                        scope.launch {
                            repository.createTask(
                                title = title,
                                notes = "",
                                linkedHabitId = habit.id,
                                dueDate = dueDate,
                            )
                        }
                    },
                    onToggleTaskCompleted = { taskId ->
                        scope.launch { repository.toggleTaskCompleted(taskId) }
                    },
                    onDeleteTask = { taskId ->
                        scope.launch { repository.deleteTask(taskId) }
                    },
                    onAddSubTask = { taskId, title ->
                        scope.launch { repository.addSubTask(taskId, title) }
                    },
                    onToggleSubTaskCompleted = { subTaskId ->
                        scope.launch { repository.toggleSubTaskCompleted(subTaskId) }
                    },
                )
            }
        }

        null -> {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isCompact = maxWidth < 600.dp
                val isMedium = maxWidth >= 600.dp && maxWidth < 840.dp
                val isExpanded = maxWidth >= 840.dp

                val mainContent: @Composable () -> Unit = {
                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        topBar = {
                            TopAppBar(
                                title = {
                                    Text(
                                        text = currentTab.label,
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                },
                                actions = {
                                    IconButton(onClick = { showAmbientSheet = true }) {
                                        Icon(
                                            imageVector = if (ambientMix.enabled && ambientMix.hasActiveAudio) {
                                                Icons.Rounded.VolumeUp
                                            } else {
                                                Icons.Rounded.MusicNote
                                            },
                                            contentDescription = "Ambient audio",
                                            tint = if (ambientMix.enabled && ambientMix.hasActiveAudio) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                    IconButton(onClick = { overlayRoute = OverlayRoute.Settings }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Settings,
                                            contentDescription = "Settings",
                                        )
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.background,
                                ),
                            )
                        },
                        bottomBar = {
                            if (isCompact) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                ) {
                                    HabitalTab.entries.forEach { tab ->
                                        NavigationBarItem(
                                            selected = currentTab == tab,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = tab.icon,
                                                    contentDescription = tab.label,
                                                )
                                            },
                                            label = { Text(tab.label) },
                                        )
                                    }
                                }
                            }
                        },
                        floatingActionButton = {
                            if (currentTab == HabitalTab.TODAY) {
                                FloatingActionButton(
                                    onClick = { showCreateHabitSheet = true },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Add habit",
                                    )
                                }
                            }
                        },
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            AnimatedContent(
                                targetState = currentTab,
                                transitionSpec = {
                                    val direction = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                                    (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { width -> direction * width / 12 }) togetherWith
                                        (fadeOut(tween(160)) + slideOutHorizontally(tween(160)) { width -> -direction * width / 12 })
                                },
                                label = "tabTransition",
                            ) { activeTab ->
                                when (activeTab) {
                                    HabitalTab.TODAY -> {
                                        val expandedRightPane: (@Composable () -> Unit)? = if (isExpanded) {
                                            {
                                                val detailHabit = selectedExpandedHabitId?.let { id ->
                                                    allHabits.firstOrNull { it.id == id }
                                                }
                                                if (detailHabit != null) {
                                                    val today = ScheduleEvaluator.logicalDate(Instant.now(), ZoneId.systemDefault())
                                                    val habitRules = allRules.filter { it.habitId == detailHabit.id }
                                                    val activeRule = ScheduleEvaluator.activeRuleOn(today, habitRules)
                                                    val habitEvents = allEvents.filter { it.habitId == detailHabit.id }
                                                    val completionDates = habitEvents.map { it.logicalDate }.toSet()
                                                    val miniHeatmap = AnalyticsEngine.buildHeatmap(
                                                        endDate = today,
                                                        weeks = 16,
                                                        habits = listOf(detailHabit),
                                                        rulesByHabit = mapOf(detailHabit.id to habitRules),
                                                        completionsByHabit = mapOf(detailHabit.id to completionDates),
                                                        pauses = allPauses,
                                                    )
                                                    val srhiHistory = allSrhi
                                                        .filter { it.habitId == detailHabit.id }
                                                        .sortedBy { it.logicalDate }
                                                    val linkedTasks = allTasks.filter { it.linkedHabitId == detailHabit.id }
                                                    val subTasksByTask = allSubTasks.groupBy { it.taskId }

                                                    HabitDetailScreen(
                                                        state = HabitDetailUiState(
                                                            habit = detailHabit,
                                                            activeRule = activeRule,
                                                            miniHeatmapCells = miniHeatmap,
                                                            srhiHistory = srhiHistory,
                                                            completedCount = habitEvents.size,
                                                            totalDamage = habitEvents.sumOf { it.damageDealt },
                                                            linkedTasks = linkedTasks,
                                                            subTasksByTask = subTasksByTask,
                                                        ),
                                                        onBack = { selectedExpandedHabitId = null },
                                                        onEditSchedule = { editingHabitId = detailHabit.id },
                                                        onLaunchFullSrhi = {
                                                            activeSrhiTarget = detailHabit.id to SrhiInstrument.SRHI_12
                                                        },
                                                        onArchive = {
                                                            scope.launch {
                                                                repository.archiveHabit(detailHabit.id, archived = true)
                                                                selectedExpandedHabitId = null
                                                            }
                                                        },
                                                        onAddLinkedTask = { title, dueDate ->
                                                            scope.launch {
                                                                repository.createTask(
                                                                    title = title,
                                                                    notes = "",
                                                                    linkedHabitId = detailHabit.id,
                                                                    dueDate = dueDate,
                                                                )
                                                            }
                                                        },
                                                        onToggleTaskCompleted = { taskId ->
                                                            scope.launch { repository.toggleTaskCompleted(taskId) }
                                                        },
                                                        onDeleteTask = { taskId ->
                                                            scope.launch { repository.deleteTask(taskId) }
                                                        },
                                                        onAddSubTask = { taskId, title ->
                                                            scope.launch { repository.addSubTask(taskId, title) }
                                                        },
                                                        onToggleSubTaskCompleted = { subTaskId ->
                                                            scope.launch { repository.toggleSubTaskCompleted(subTaskId) }
                                                        },
                                                    )
                                                } else {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .verticalScroll(rememberScrollState()),
                                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                                    ) {
                                                        BossCard(uiState = campaignState)
                                                        OutlinedButton(
                                                            onClick = { currentTab = HabitalTab.CAMPAIGN },
                                                            modifier = Modifier.fillMaxWidth(),
                                                        ) {
                                                            Text("Open full campaign")
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            null
                                        }

                                        TodayScreen(
                                            uiState = todayState,
                                            onToggleHabit = { habit -> todayViewModel.toggleHabit(habit) },
                                            onCompleteNumericHabit = { habit, value ->
                                                todayViewModel.completeNumericHabit(habit, value)
                                            },
                                            onLogBadHabit = { habit, isRelapse ->
                                                todayViewModel.logBadHabit(habit, isRelapse)
                                            },
                                            onCompleteEarly = { habit ->
                                                todayViewModel.completeEarly(habit)
                                            },
                                            onEditHabit = { habitId ->
                                                editingHabitId = habitId
                                            },
                                            onDeleteHabit = { habitId ->
                                                scope.launch {
                                                    repository.deleteHabit(habitId)
                                                    if (selectedExpandedHabitId == habitId) {
                                                        selectedExpandedHabitId = null
                                                    }
                                                    snackbarHostState.showSnackbar("Habit deleted. Boss HP updated.")
                                                }
                                            },
                                            onCreateTask = { title ->
                                                todayViewModel.createStandaloneTask(title, dueDate = null)
                                            },
                                            onToggleTask = { taskId ->
                                                todayViewModel.toggleTask(taskId)
                                            },
                                            onAddSubTask = { taskId, title ->
                                                todayViewModel.addSubTask(taskId, title)
                                            },
                                            onToggleSubTask = { subTaskId ->
                                                todayViewModel.toggleSubTask(subTaskId)
                                            },
                                            onDeleteTask = { taskId ->
                                                todayViewModel.deleteTask(taskId)
                                            },
                                            onOpenHabitDetail = { habitId ->
                                                if (isExpanded) {
                                                    selectedExpandedHabitId = habitId
                                                } else {
                                                    overlayRoute = OverlayRoute.HabitDetail(habitId)
                                                }
                                            },
                                            onOpenCampaign = { currentTab = HabitalTab.CAMPAIGN },
                                            onAddHabit = { showCreateHabitSheet = true },
                                            rightPane = expandedRightPane,
                                        )
                                    }

                                    HabitalTab.CAMPAIGN -> CampaignScreen(
                                        uiState = campaignState,
                                        onOpenMasteryCheck = { habitId ->
                                            activeSrhiTarget = habitId to SrhiInstrument.SRBAI_4
                                        },
                                    )

                                    HabitalTab.HERO -> HeroScreen(
                                        uiState = heroState,
                                        onSelectSetFilter = { set -> heroViewModel.selectSetFilter(set) },
                                        onEquipGear = { gear -> heroViewModel.equipGear(gear) },
                                    )

                                    HabitalTab.ANALYTICS -> AnalyticsScreen(
                                        state = analyticsState,
                                        onSelectHabit = { habitId -> analyticsViewModel.selectHabit(habitId) },
                                        modifier = if (isMedium) Modifier.widthIn(max = 760.dp) else Modifier,
                                    )
                                }
                            }
                        }
                    }
                }

                if (isCompact) {
                    mainContent()
                } else {
                    Row(modifier = Modifier.fillMaxSize()) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            Spacer(modifier = Modifier.weight(1f))
                            HabitalTab.entries.forEach { tab ->
                                NavigationRailItem(
                                    selected = currentTab == tab,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = { Text(tab.label) },
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        VerticalDivider(
                            modifier = Modifier.fillMaxHeight(),
                            color = HabitalThemeTokens.colors.border,
                        )
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            mainContent()
                        }
                    }
                }
            }
        }
    }

    // Create new habit bottom sheet
    if (showCreateHabitSheet) {
        HabitEditorSheet(
            onDismiss = { showCreateHabitSheet = false },
            onSave = { input ->
                showCreateHabitSheet = false
                scope.launch {
                    val created = repository.createHabit(
                        title = input.title,
                        description = input.description,
                        categoryColorHex = input.categoryColorHex,
                        iconKey = input.iconKey,
                        scheduleType = input.scheduleType,
                        intervalDays = input.intervalDays,
                        intervalAnchorMode = input.intervalAnchorMode,
                        monthlyAnchorDay = input.monthlyAnchorDay,
                        quotaTarget = input.quotaTarget,
                        quotaWindowMode = input.quotaWindowMode,
                        reminderHour = input.reminderHour,
                        reminderMinute = input.reminderMinute,
                        habitKind = input.habitKind,
                        category = input.category,
                        targetValue = input.targetValue,
                        unitLabel = input.unitLabel,
                        badHabitMaxDamage = input.badHabitMaxDamage,
                    )
                    if (input.reminderHour != null && input.reminderMinute != null && prefs.notificationsEnabled) {
                        app.reminderScheduler.scheduleHabitReminder(
                            habitId = created.id,
                            habitTitle = created.title,
                            hour = input.reminderHour,
                            minute = input.reminderMinute,
                        )
                    }
                }
            },
        )
    }

    // Edit existing habit & schedule bottom sheet
    val editId = editingHabitId
    if (editId != null) {
        val existingHabit = allHabits.firstOrNull { it.id == editId }
        val today = ScheduleEvaluator.logicalDate(Instant.now(), ZoneId.systemDefault())
        val existingRule = ScheduleEvaluator.activeRuleOn(
            today,
            allRules.filter { it.habitId == editId },
        )
        if (existingHabit == null) {
            editingHabitId = null
        } else {
            HabitEditorSheet(
                existingHabit = existingHabit,
                existingRule = existingRule,
                onDismiss = { editingHabitId = null },
                onSave = { input ->
                    editingHabitId = null
                    scope.launch {
                        repository.updateHabitMetadata(
                            habitId = existingHabit.id,
                            title = input.title,
                            description = input.description,
                            categoryColorHex = input.categoryColorHex,
                            iconKey = input.iconKey,
                            reminderHour = input.reminderHour,
                            reminderMinute = input.reminderMinute,
                            habitKind = input.habitKind,
                            category = input.category,
                            targetValue = input.targetValue,
                            unitLabel = input.unitLabel,
                            badHabitMaxDamage = input.badHabitMaxDamage,
                        )
                        repository.updateScheduleRule(
                            habitId = existingHabit.id,
                            scheduleType = input.scheduleType,
                            intervalDays = input.intervalDays,
                            intervalAnchorMode = input.intervalAnchorMode,
                            monthlyAnchorDay = input.monthlyAnchorDay,
                            quotaTarget = input.quotaTarget,
                            quotaWindowMode = input.quotaWindowMode,
                        )
                        if (input.reminderHour != null && input.reminderMinute != null && prefs.notificationsEnabled) {
                            app.reminderScheduler.scheduleHabitReminder(
                                habitId = existingHabit.id,
                                habitTitle = input.title,
                                hour = input.reminderHour,
                                minute = input.reminderMinute,
                            )
                        } else {
                            app.reminderScheduler.cancelHabitReminder(existingHabit.id)
                        }
                    }
                },
            )
        }
    }

    // Ambient soundscape mixer bottom sheet
    if (showAmbientSheet) {
        AmbientMixerSheet(
            state = ambientMix,
            onDismiss = { showAmbientSheet = false },
            onStateChange = { nextMix ->
                scope.launch {
                    app.userPreferences.setAmbientMix(nextMix)
                    app.ambientAudioEngine.updateState(nextMix)
                }
            },
        )
    }

    // SRBAI / SRHI check-in modal sheet
    val srhiTarget = activeSrhiTarget
    if (srhiTarget != null) {
        val (habitId, instrument) = srhiTarget
        val habitTitle = allHabits.firstOrNull { it.id == habitId }?.title ?: "Habit"
        SrhiCheckInSheet(
            habitTitle = habitTitle,
            instrument = instrument,
            onDismiss = { activeSrhiTarget = null },
            onSave = { scores, _ ->
                activeSrhiTarget = null
                scope.launch {
                    repository.saveSrhiResponse(
                        habitId = habitId,
                        instrument = instrument,
                        itemScores = scores,
                    )
                    snackbarHostState.showSnackbar("Saved check-in for $habitTitle.")
                }
            },
        )
    }
}
