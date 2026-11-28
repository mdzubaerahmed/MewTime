package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.auth.signOutUser
import com.example.data.MewTimeData
import com.example.data.UiState
import com.example.ui.components.ActiveSheet
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.MewModalSheetHost
import com.example.ui.components.MewPrimaryButton
import com.example.ui.components.MewToastBanner
import com.example.ui.components.MewTopHeader
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.DailyLogScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SemesterPlanScreen
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.LocalMewPalette
import com.example.ui.theme.MewMode
import com.example.ui.theme.MewTimeTheme
import com.example.util.ConfettiOverlay
import com.example.util.PawBurst
import com.example.util.PawTrailOverlay
import com.example.util.ReminderScheduler
import com.example.util.playMeowSound
import com.example.util.saveAndShareBackupJson
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val ROUTE_HOME = "home"
const val ROUTE_LESSONS = "lessons"
const val ROUTE_SEMESTER = "semester"
const val ROUTE_CALENDAR = "calendar"

@Composable
fun MewTimeApp(
    viewModel: MewTimeViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val calendarMonth by viewModel.calendarMonth.collectAsStateWithLifecycle()
    val shareMode by viewModel.shareMode.collectAsStateWithLifecycle()
    val confettiCount by viewModel.confettiCount.collectAsStateWithLifecycle()
    val meowCount by viewModel.meowCount.collectAsStateWithLifecycle()

    val currentData = (uiState as? UiState.Success)?.data ?: MewTimeData()
    val activeMode = MewMode.fromKey(currentData.profile.mewMode)

    var toastMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        viewModel.toastMessages.collect { msg ->
            toastMessage = msg
        }
    }
    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2800)
            toastMessage = null
        }
    }

    LaunchedEffect(meowCount) {
        if (meowCount > 0) {
            playMeowSound(currentData.profile.soundEnabled)
        }
    }

    // Request POST_NOTIFICATIONS once on Android 13+ for class reminders
    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        ReminderScheduler.ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // 30s class reminder check loop while app is open
    LaunchedEffect(currentData.routines, currentData.profile.remindMinutes, currentData.profile.soundEnabled) {
        while (true) {
            val alert = ReminderScheduler.checkDueReminder(
                context = context,
                routines = currentData.routines,
                remindMinutes = currentData.profile.remindMinutes,
            )
            if (alert != null) {
                viewModel.emitToast("🔔 $alert")
                viewModel.triggerMeow()
            }
            delay(30_000L)
        }
    }

    // Backup JSON restore picker
    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { jsonText ->
                viewModel.restoreBackupJson(jsonText)
            } ?: viewModel.emitToast("Could not read backup file")
        }
    }

    MewTimeTheme(mewMode = activeMode) {
        val palette = LocalMewPalette.current
        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_HOME

        val drawerState = rememberDrawerState(DrawerValue.Closed)
        var activeSheet by remember { mutableStateOf<ActiveSheet?>(null) }
        var showEraseConfirm by remember { mutableStateOf(false) }

        val pawBursts = remember { mutableStateListOf<PawBurst>() }
        var nextPawId by remember { mutableLongStateOf(1L) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val down = event.changes.firstOrNull { it.changedToDown() }
                            if (down != null) {
                                val id = nextPawId++
                                pawBursts.add(PawBurst(id, down.position.x, down.position.y))
                                scope.launch {
                                    delay(850)
                                    pawBursts.removeAll { it.id == id }
                                }
                            }
                        }
                    }
                },
        ) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    MewNavigationDrawerContent(
                        profileName = currentData.profile.name,
                        institute = currentData.profile.institute,
                        onEditProfile = {
                            scope.launch { drawerState.close() }
                            activeSheet = ActiveSheet.EditProfile
                        },
                        onOpenSettings = {
                            scope.launch { drawerState.close() }
                            activeSheet = ActiveSheet.Settings
                        },
                        onDownloadBackup = {
                            scope.launch { drawerState.close() }
                            val json = viewModel.buildBackupJson(currentData)
                            saveAndShareBackupJson(context, json, emailMode = false)
                        },
                        onEmailBackup = {
                            scope.launch { drawerState.close() }
                            val json = viewModel.buildBackupJson(currentData)
                            saveAndShareBackupJson(context, json, emailMode = true)
                        },
                        onRestoreBackup = {
                            scope.launch { drawerState.close() }
                            restoreBackupLauncher.launch(arrayOf("application/json", "*/*"))
                        },
                        onEraseAll = {
                            scope.launch { drawerState.close() }
                            showEraseConfirm = true
                        },
                        onSignOut = {
                            scope.launch { drawerState.close() }
                            signOutUser(credentialManager, scope)
                        },
                    )
                },
            ) {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    floatingActionButton = {
                        if (currentRoute == ROUTE_HOME || currentRoute == ROUTE_LESSONS || currentRoute == ROUTE_CALENDAR) {
                            FloatingActionButton(
                                onClick = {
                                    activeSheet = when (currentRoute) {
                                        ROUTE_LESSONS -> ActiveSheet.AddLesson
                                        ROUTE_CALENDAR -> ActiveSheet.AddEvent(selectedDate)
                                        else -> ActiveSheet.AddRoutine
                                    }
                                },
                                shape = CircleShape,
                                containerColor = palette.accent,
                                contentColor = Color.White,
                                modifier = Modifier
                                    .size(60.dp)
                                    .shadow(12.dp, CircleShape, ambientColor = palette.glow)
                                    .testTag("main_fab"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.cd_add_item),
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(palette.card, palette.bg),
                                )
                            ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .padding(horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 580.dp)
                                    .fillMaxHeight(),
                            ) {
                                MewTopHeader(
                                    onMenuClick = { scope.launch { drawerState.open() } },
                                    onSettingsClick = { activeSheet = ActiveSheet.Settings },
                                    onCatPoke = { viewModel.triggerMeow() },
                                )

                                when (val state = uiState) {
                                    UiState.Loading -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            CircularProgressIndicator(color = palette.accent2)
                                        }
                                    }

                                    is UiState.Error -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                Text(
                                                    text = state.message,
                                                    color = DangerCoral,
                                                    textAlign = TextAlign.Center,
                                                )
                                                MewPrimaryButton(
                                                    text = "Sign Out",
                                                    onClick = { signOutUser(credentialManager, scope) },
                                                )
                                            }
                                        }
                                    }

                                    is UiState.Success -> {
                                        NavHost(
                                            navController = navController,
                                            startDestination = ROUTE_HOME,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f),
                                        ) {
                                            composable(ROUTE_HOME) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .verticalScroll(rememberScrollState())
                                                        .padding(bottom = 96.dp),
                                                ) {
                                                    HomeScreen(
                                                        data = state.data,
                                                        onModeSelect = { viewModel.setMewMode(it) },
                                                        onDeleteRoutine = { viewModel.deleteRoutine(it) },
                                                        onOpenCalendar = { navController.navigate(ROUTE_CALENDAR) },
                                                        onOpenSemester = { navController.navigate(ROUTE_SEMESTER) },
                                                        onOpenLessons = { navController.navigate(ROUTE_LESSONS) },
                                                        onShareToday = {
                                                            viewModel.prepareShareToday()
                                                            navController.navigate(ROUTE_CALENDAR)
                                                        },
                                                    )
                                                }
                                            }

                                            composable(ROUTE_LESSONS) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .verticalScroll(rememberScrollState())
                                                        .padding(bottom = 96.dp),
                                                ) {
                                                    DailyLogScreen(
                                                        lessons = state.data.lessons,
                                                        onBack = { navController.popBackStack() },
                                                        onDeleteLesson = { viewModel.deleteLesson(it) },
                                                        onToast = { viewModel.emitToast(it) },
                                                    )
                                                }
                                            }

                                            composable(ROUTE_SEMESTER) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .verticalScroll(rememberScrollState())
                                                        .padding(bottom = 48.dp),
                                                ) {
                                                    SemesterPlanScreen(
                                                        profileName = state.data.profile.name,
                                                        semesters = state.data.semesters,
                                                        onBack = { navController.popBackStack() },
                                                        onAddSemesterClick = { activeSheet = ActiveSheet.AddSemester },
                                                        onAddCourseClick = { semId ->
                                                            activeSheet = ActiveSheet.AddCourse(semId)
                                                        },
                                                        onDeleteSemester = { viewModel.deleteSemester(it) },
                                                        onDeleteCourse = { semId, cId ->
                                                            viewModel.deleteCourse(semId, cId)
                                                        },
                                                        onToast = { viewModel.emitToast(it) },
                                                    )
                                                }
                                            }

                                            composable(ROUTE_CALENDAR) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .verticalScroll(rememberScrollState())
                                                        .padding(bottom = 96.dp),
                                                ) {
                                                    CalendarScreen(
                                                        data = state.data,
                                                        calendarMonth = calendarMonth,
                                                        selectedDate = selectedDate,
                                                        shareMode = shareMode,
                                                        onBack = { navController.popBackStack() },
                                                        onShiftMonth = { viewModel.shiftMonth(it) },
                                                        onSelectDate = { viewModel.selectDate(it) },
                                                        onSetShareMode = { viewModel.setShareMode(it) },
                                                        onAddEventClick = {
                                                            activeSheet = ActiveSheet.AddEvent(selectedDate)
                                                        },
                                                        onDeleteEvent = { viewModel.deleteEvent(it) },
                                                        onToast = { viewModel.emitToast(it) },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Toast Banner at top
            AnimatedVisibility(
                visible = toastMessage != null,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 8.dp),
            ) {
                MewToastBanner(message = toastMessage)
            }

            // Confetti & Paw Trail overlays
            ConfettiOverlay(triggerCount = confettiCount)
            PawTrailOverlay(bursts = pawBursts)
        }

        MewModalSheetHost(
            activeSheet = activeSheet,
            profile = currentData.profile,
            onDismiss = { activeSheet = null },
            onAddRoutine = { s, d, st, en -> viewModel.addRoutine(s, d, st, en) },
            onAddLesson = { dt, sub, top, notes, links, names, paths ->
                viewModel.addLesson(dt, sub, top, notes, links, names, paths)
            },
            onAddSemester = { viewModel.addSemester(it) },
            onAddCourse = { semId, name, exam, syl, link ->
                viewModel.addCourse(semId, name, exam, syl, link)
            },
            onAddEvent = { dt, title -> viewModel.addEvent(dt, title) },
            onSaveProfile = { n, b, i, s, d -> viewModel.saveProfile(n, b, i, s, d) },
            onSaveSettings = { rem, snd -> viewModel.saveSettings(rem, snd) },
            onToast = { viewModel.emitToast(it) },
        )

        if (showEraseConfirm) {
            ConfirmDangerDialog(
                title = "Erase All Data",
                body = "Erase all MewTime routines, lessons, semesters, and events? This cannot be undone.",
                confirmLabel = "Erase Everything",
                onDismiss = { showEraseConfirm = false },
                onConfirm = { viewModel.eraseAllData() },
            )
        }
    }
}

@Composable
private fun MewNavigationDrawerContent(
    profileName: String,
    institute: String,
    onEditProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onDownloadBackup: () -> Unit,
    onEmailBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onEraseAll: () -> Unit,
    onSignOut: () -> Unit,
) {
    val palette = LocalMewPalette.current
    val initial = profileName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "M"

    ModalDrawerSheet(
        drawerContainerColor = palette.panel,
        drawerContentColor = Color.White,
        modifier = Modifier.width(300.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .shadow(12.dp, CircleShape, ambientColor = palette.glow)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(palette.accent, palette.accent2))),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initial,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = profileName.ifBlank { "Mew User" },
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Text(
                text = institute.ifBlank { "Institute not set" },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(22.dp))

            DrawerMenuItem("👤 View / Edit Profile", onClick = onEditProfile)
            DrawerMenuItem("🔔 Reminder Settings", onClick = onOpenSettings)
            DrawerMenuItem("⬇️ Export / Save Backup", onClick = onDownloadBackup)
            DrawerMenuItem("✉️ Email Backup", onClick = onEmailBackup)
            DrawerMenuItem("⬆️ Restore Backup", onClick = onRestoreBackup)
            DrawerMenuItem("🗑️ Erase All Data", textColor = DangerCoral, onClick = onEraseAll)
            Spacer(modifier = Modifier.height(8.dp))
            DrawerMenuItem("🚪 Sign Out", textColor = palette.accent2, onClick = onSignOut)
        }
    }
}

@Composable
private fun DrawerMenuItem(
    label: String,
    textColor: Color = Color.White,
    onClick: () -> Unit,
) {
    val palette = LocalMewPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = palette.card,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = textColor,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
