package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.core.model.AppThemeMode
import com.example.data.cloud.FirestoreClientProvider
import com.example.data.cloud.FirestoreSettingsRepository
import com.example.data.cloud.FirestoreTaskRepository
import com.example.data.cloud.GoogleAuthHelper
import com.example.ui.components.OffHoursBottomBar
import com.example.ui.components.OffHoursNavRail
import com.example.ui.components.TaskEditorSheet
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.OffHoursAppTheme
import com.example.ui.theme.OffHoursTheme
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.MainViewModel
import com.example.voice.VoiceActionActivity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private var initialDeepLinkTab: MainTab? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        initialDeepLinkTab = resolveDeepLink(intent)

        setContent {
            var themeOverride by remember { mutableStateOf(AppThemeMode.SYSTEM) }
            OffHoursAppTheme(themeMode = themeOverride) {
                OffHoursRoot(
                    initialTab = initialDeepLinkTab,
                    onThemeResolved = { themeOverride = it }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        resolveDeepLink(intent)?.let { initialDeepLinkTab = it }
    }

    private fun resolveDeepLink(intent: Intent?): MainTab? {
        val data = intent?.data ?: return null
        if (data.scheme != "offhours") return null
        return when (data.host?.lowercase()) {
            "today", "summary" -> MainTab.Today
            "tasks" -> MainTab.Tasks
            "assistant" -> MainTab.Assistant
            "settings" -> MainTab.Settings
            "voice" -> {
                startActivity(Intent(this, VoiceActionActivity::class.java))
                MainTab.Today
            }
            else -> MainTab.Today
        }
    }
}

@Composable
private fun OffHoursRoot(
    initialTab: MainTab?,
    onThemeResolved: (AppThemeMode) -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val user = currentUser!!
        val uid = user.uid
        val context = LocalContext.current

        key(uid) {
            val vm: MainViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val db = FirestoreClientProvider.get(context)
                        MainViewModel(
                            appContext = context.applicationContext,
                            userId = uid,
                            taskRepository = FirestoreTaskRepository(context.applicationContext, db),
                            settingsRepository = FirestoreSettingsRepository(db)
                        )
                    }
                }
            )
            MainAppShell(
                viewModel = vm,
                userDisplayName = user.displayName.orEmpty(),
                userEmail = user.email.orEmpty(),
                initialTab = initialTab,
                onThemeResolved = onThemeResolved
            )
        }
    }
}

@Composable
private fun MainAppShell(
    viewModel: MainViewModel,
    userDisplayName: String,
    userEmail: String,
    initialTab: MainTab?,
    onThemeResolved: (AppThemeMode) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val extras = OffHoursTheme.colors

    LaunchedEffect(initialTab) {
        if (initialTab != null) {
            viewModel.selectTab(initialTab)
        }
    }

    LaunchedEffect(state.settings.themeMode) {
        onThemeResolved(state.settings.themeMode)
    }

    LaunchedEffect(state.statusSnackbar) {
        val msg = state.statusSnackbar ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeSnackbar()
    }

    val userInitial = remember(userDisplayName, userEmail) {
        (userDisplayName.ifBlank { userEmail }).firstOrNull()?.toString() ?: "U"
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (useNavRail) 12.dp else 80.dp)
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    OffHoursBottomBar(
                        activeTab = state.activeTab,
                        onSelectTab = viewModel::selectTab,
                        onQuickAdd = { viewModel.openNewTaskEditor() }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    OffHoursNavRail(
                        activeTab = state.activeTab,
                        onSelectTab = viewModel::selectTab,
                        onQuickAdd = { viewModel.openNewTaskEditor() },
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .statusBarsPadding()
                ) {
                    // Dismissible error banner
                    AnimatedVisibility(visible = state.errorBanner != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(extras.priorityHigh.copy(alpha = 0.14f))
                                .clickable { viewModel.dismissBanner() }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = state.errorBanner.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.priorityHigh,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Dismiss",
                                style = MaterialTheme.typography.labelMedium,
                                color = extras.priorityHigh
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (state.activeTab) {
                            MainTab.Today -> TodayScreen(
                                state = state,
                                userInitial = userInitial,
                                onSelectDate = viewModel::selectDate,
                                onRecalculate = { viewModel.recalculateSchedule(silent = false) },
                                onTaskClick = viewModel::openTaskEditor,
                                onToggleTaskDone = viewModel::toggleTaskDone,
                                onAvatarClick = { viewModel.selectTab(MainTab.Settings) }
                            )
                            MainTab.Tasks -> TasksScreen(
                                state = state,
                                onTaskClick = viewModel::openTaskEditor,
                                onToggleTaskDone = viewModel::toggleTaskDone,
                                onDeleteTask = viewModel::deleteTask
                            )
                            MainTab.Assistant -> AssistantScreen(
                                state = state,
                                onSendMessage = viewModel::sendAssistantMessage,
                                onApplyAction = viewModel::applyProposedAction,
                                onDismissAction = viewModel::dismissProposedAction
                            )
                            MainTab.Settings -> SettingsScreen(
                                state = state,
                                userDisplayName = userDisplayName,
                                userEmail = userEmail,
                                onUpdateSettings = { viewModel.updateSettings(it) },
                                onThemeChanged = viewModel::setThemeMode,
                                onClearCompleted = viewModel::clearCompleted,
                                onExportJson = viewModel::exportBackupJson,
                                onImportJson = viewModel::importBackupJson,
                                onTryPhrase = viewModel::launchAssistantPrompt,
                                onSignOut = {
                                    GoogleAuthHelper.signOut(
                                        context = context,
                                        scope = scope,
                                        onBeforeSignOut = { viewModel.cleanupBeforeSignOut() }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (state.showEditorSheet && state.editingTask != null) {
        TaskEditorSheet(
            initialTask = state.editingTask!!,
            settings = state.settings,
            onDismiss = viewModel::closeEditor,
            onSave = viewModel::saveTask,
            onDelete = { task ->
                viewModel.closeEditor()
                viewModel.deleteTask(task)
            }
        )
    }
}
