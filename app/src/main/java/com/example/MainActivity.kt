package com.example

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.EntryType
import com.example.reminder.ReminderScheduler
import com.example.ui.AppDestination
import com.example.ui.ChronicleViewModel
import com.example.ui.components.EntryComposerSheet
import com.example.ui.components.PinLockScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.ThemesScreen
import com.example.ui.screens.TimelineScreen
import com.example.ui.theme.ChronicleTheme
import com.example.ui.theme.ThemeTemplate
import com.example.ui.theme.toSpec
import com.example.util.AppIconOption
import com.example.util.BiometricHelper

private const val RELOCK_BACKGROUND_TIMEOUT_MS = 30_000L
private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
private val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

private enum class PinFlowMode {
    NONE,
    SETUP,
    CONFIRM,
    VERIFY_DISABLE
}

private fun resolveDisplayTemplate(
    selected: ThemeTemplate,
    followSystemTheme: Boolean,
    systemDark: Boolean
): ThemeTemplate = if (followSystemTheme) {
    val selectedIsDark = selected.toSpec().tokens.isDark
    when {
        systemDark && !selectedIsDark -> ThemeTemplate.MIDNIGHT
        !systemDark && selectedIsDark -> ThemeTemplate.COZY_PAPER
        else -> selected
    }
} else {
    selected
}

class MainActivity : FragmentActivity() {
    private var viewModelRef: ChronicleViewModel? = null
    private var backgroundedAtMs: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        runCatching {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
            )
        }
        super.onCreate(savedInstanceState)

        val appContainer = (application as ChronicleApp).container
        val bootPrefs = runCatching { appContainer.themePreferences.readBootPreferences() }
            .getOrDefault(com.example.data.preferences.AppPreferences())
        val initialSystemDark =
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val initialTemplate = resolveDisplayTemplate(
            selected = ThemeTemplate.fromId(bootPrefs.themeId),
            followSystemTheme = bootPrefs.followSystemTheme,
            systemDark = initialSystemDark
        )
        runCatching {
            window.setBackgroundDrawable(ColorDrawable(initialTemplate.toSpec().colorScheme.background.toArgb()))
        }

        val launchDateDay = runCatching {
            intent?.getLongExtra(ReminderScheduler.EXTRA_DATE_EPOCH_DAY, -1L) ?: -1L
        }.getOrDefault(-1L)
        val launchEntryId = runCatching {
            intent?.getLongExtra(ReminderScheduler.EXTRA_ENTRY_ID, -1L) ?: -1L
        }.getOrDefault(-1L)

        setContent {
            val viewModel: ChronicleViewModel = viewModel(
                factory = ChronicleViewModel.Factory(
                    repository = appContainer.entryRepository,
                    themePreferences = appContainer.themePreferences,
                    securityPreferences = appContainer.securityPreferences,
                    initialPreferences = bootPrefs
                )
            )
            viewModelRef = viewModel

            LaunchedEffect(launchDateDay, launchEntryId) {
                if (launchDateDay > 0L || launchEntryId > 0L) {
                    viewModel.handleNotificationLaunch(launchDateDay, launchEntryId)
                    intent?.removeExtra(ReminderScheduler.EXTRA_DATE_EPOCH_DAY)
                    intent?.removeExtra(ReminderScheduler.EXTRA_ENTRY_ID)
                }
            }

            val activeTemplate by viewModel.activeTemplate.collectAsStateWithLifecycle()
            val prefs by viewModel.appPreferences.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val resolvedTemplate = resolveDisplayTemplate(activeTemplate, prefs.followSystemTheme, systemDark)

            LaunchedEffect(resolvedTemplate) {
                runCatching {
                    window.setBackgroundDrawable(ColorDrawable(resolvedTemplate.toSpec().colorScheme.background.toArgb()))
                }
            }

            LaunchedEffect(prefs.hideScreenPreview) {
                runCatching {
                    if (prefs.hideScreenPreview) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
            }

            ChronicleTheme(template = resolvedTemplate) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ChronicleRootScreen(viewModel = viewModel)
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        backgroundedAtMs = System.currentTimeMillis()
        // Apply queued launcher-icon changes only after the user leaves Chronicle so the app
        // never shuts down abruptly mid-session while disabling the active activity-alias.
        if (!isChangingConfigurations) {
            runCatching {
                val themePrefs = (application as ChronicleApp).container.themePreferences
                val pendingId = themePrefs.readPendingAppIconId()
                if (!pendingId.isNullOrBlank()) {
                    val previousId = themePrefs.readBootPreferences().appIconId
                    val target = AppIconOption.fromId(pendingId)
                    themePrefs.commitPendingAppIconToBootCache(target.id)
                    val applied = AppIconOption.apply(applicationContext, target)
                    if (applied) {
                        viewModelRef?.commitPendingAppIcon(target.id)
                    } else {
                        themePrefs.commitPendingAppIconToBootCache(previousId)
                        viewModelRef?.cancelPendingAppIcon()
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching {
            viewModelRef?.refreshTodayIfNeeded()
            val last = backgroundedAtMs
            backgroundedAtMs = 0L
            if (last > 0L && (System.currentTimeMillis() - last) > RELOCK_BACKGROUND_TIMEOUT_MS) {
                viewModelRef?.lockNowIfEnabled()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        runCatching {
            val dateDay = intent.getLongExtra(ReminderScheduler.EXTRA_DATE_EPOCH_DAY, -1L)
            val entryId = intent.getLongExtra(ReminderScheduler.EXTRA_ENTRY_ID, -1L)
            if (dateDay > 0L || entryId > 0L) {
                viewModelRef?.handleNotificationLaunch(dateDay, entryId)
            }
        }
    }
}

/**
 * Root shell subscribes only to destination, composer-open, and security-gate state.
 * Applies display-cutout and system-bar insets across portrait and landscape.
 */
@Composable
private fun ChronicleRootScreen(viewModel: ChronicleViewModel) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val isSecurityLoaded by viewModel.isSecurityLoaded.collectAsStateWithLifecycle()
    val securityState by viewModel.securityState.collectAsStateWithLifecycle()
    val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
    val prefs by viewModel.appPreferences.collectAsStateWithLifecycle()
    val activeIconOption = remember(prefs.appIconId) { AppIconOption.fromId(prefs.appIconId) }
    val canUseBiometrics = remember(context) { BiometricHelper.canUseBiometrics(context) }

    val wrongPinMsg = stringResource(R.string.app_lock_wrong_pin)
    val mismatchPinMsg = stringResource(R.string.app_lock_mismatch_pin)
    val bioTitle = stringResource(R.string.biometric_prompt_title)
    val bioSubtitle = stringResource(R.string.biometric_prompt_subtitle)
    val bioUsePin = stringResource(R.string.biometric_use_pin)
    var unlockError by remember { mutableStateOf<String?>(null) }

    if (!isSecurityLoaded) {
        Box(modifier = Modifier.fillMaxSize())
        return
    }

    if (securityState.isPinEnabled && !isUnlocked) {
        val showBiometric = securityState.isBiometricEnabled && canUseBiometrics && activity != null
        val triggerBiometric: () -> Unit = {
            if (activity != null && securityState.lockoutUntilMillis <= System.currentTimeMillis()) {
                BiometricHelper.promptBiometric(
                    activity = activity,
                    title = bioTitle,
                    subtitle = bioSubtitle,
                    negativeButtonText = bioUsePin,
                    onSuccess = {
                        unlockError = null
                        viewModel.unlockWithBiometric()
                    },
                    onError = { err ->
                        if (!err.isNullOrBlank()) unlockError = err
                    }
                )
            }
        }
        LaunchedEffect(showBiometric, isUnlocked) {
            if (showBiometric && !isUnlocked && securityState.lockoutUntilMillis <= System.currentTimeMillis()) {
                triggerBiometric()
            }
        }
        PinLockScreen(
            title = stringResource(R.string.app_name),
            subtitle = stringResource(R.string.app_lock_enter_subtitle),
            errorMessage = unlockError,
            lockoutUntilMillis = securityState.lockoutUntilMillis,
            appIconOption = activeIconOption,
            showBiometricButton = showBiometric,
            onBiometricClick = if (showBiometric) triggerBiometric else null,
            onPinComplete = { pin ->
                viewModel.unlockWithPin(pin) { ok ->
                    unlockError = if (ok) null else wrongPinMsg
                }
            }
        )
        return
    }

    val destination by viewModel.currentDestination.collectAsStateWithLifecycle()
    val isComposerOpen by viewModel.isComposerOpen.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val stateHolder = rememberSaveableStateHolder()

    var showPinOptionsDialog by remember { mutableStateOf(false) }
    var pinFlowMode by remember { mutableStateOf(PinFlowMode.NONE) }
    var firstEnteredPin by remember { mutableStateOf("") }
    var setupError by remember { mutableStateOf<String?>(null) }

    val horizontalCutoutAndNavInsets = WindowInsets.displayCutout
        .union(WindowInsets.navigationBars)
        .only(WindowInsetsSides.Horizontal)

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessage.collect { notice ->
            val result = snackbarHostState.showSnackbar(
                message = notice.message,
                actionLabel = notice.actionLabel,
                duration = if (notice.isUndoDelete) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && notice.isUndoDelete) {
                viewModel.undoLastDelete()
            }
        }
    }

    BackHandler(enabled = destination != AppDestination.CALENDAR && !isComposerOpen && pinFlowMode == PinFlowMode.NONE) {
        viewModel.navigateTo(AppDestination.CALENDAR)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                            .windowInsetsPadding(
                                WindowInsets.displayCutout
                                    .union(WindowInsets.navigationBars)
                                    .only(WindowInsetsSides.Start)
                            ),
                        containerColor = MaterialTheme.colorScheme.background
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = dest == destination
                            val destLabel = stringResource(dest.labelRes())
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(dest) },
                                icon = { Icon(dest.icon(selected), contentDescription = null) },
                                label = { Text(destLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useRail) {
                            Column(modifier = Modifier.windowInsetsPadding(horizontalCutoutAndNavInsets)) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.background,
                                    tonalElevation = 0.dp,
                                    windowInsets = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
                                ) {
                                    AppDestination.entries.forEach { dest ->
                                        val selected = dest == destination
                                        val destLabel = stringResource(dest.labelRes())
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { viewModel.navigateTo(dest) },
                                            icon = { Icon(dest.icon(selected), contentDescription = null) },
                                            label = {
                                                Text(
                                                    text = destLabel,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            alwaysShowLabel = true,
                                            modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    },
                    floatingActionButton = {
                        AnimatedVisibility(
                            visible = destination == AppDestination.CALENDAR || destination == AppDestination.TIMELINE,
                            enter = fadeIn(tween(150, easing = EmphasizedDecelerate)) + scaleIn(
                                animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium),
                                initialScale = 0.82f
                            ),
                            exit = fadeOut(tween(110, easing = EmphasizedAccelerate)) + scaleOut(
                                animationSpec = tween(110, easing = EmphasizedAccelerate),
                                targetScale = 0.82f
                            )
                        ) {
                            FloatingActionButton(
                                onClick = { viewModel.openNewEntry(EntryType.NOTE) },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                elevation = FloatingActionButtonDefaults.elevation(
                                    defaultElevation = 2.dp,
                                    pressedElevation = 4.dp
                                ),
                                shape = CircleShape,
                                modifier = Modifier
                                    .then(
                                        if (useRail) {
                                            Modifier
                                                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                                                .windowInsetsPadding(
                                                    WindowInsets.displayCutout
                                                        .union(WindowInsets.navigationBars)
                                                        .only(WindowInsetsSides.End)
                                                )
                                        } else {
                                            Modifier.windowInsetsPadding(
                                                WindowInsets.displayCutout.only(WindowInsetsSides.End)
                                            )
                                        }
                                    )
                                    .testTag("fab_add_entry")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.action_add_entry)
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .windowInsetsPadding(
                                if (useRail) {
                                    WindowInsets.displayCutout
                                        .union(WindowInsets.navigationBars)
                                        .only(WindowInsetsSides.End)
                                } else {
                                    horizontalCutoutAndNavInsets
                                }
                            )
                    ) {
                        AnimatedContent(
                            targetState = destination,
                            transitionSpec = {
                                (fadeIn(tween(180, easing = EmphasizedDecelerate)) +
                                    scaleIn(
                                        animationSpec = tween(180, easing = EmphasizedDecelerate),
                                        initialScale = 0.97f
                                    )) togetherWith fadeOut(tween(90, easing = EmphasizedAccelerate))
                            },
                            label = "destination_fade_through"
                        ) { targetDest ->
                            stateHolder.SaveableStateProvider(key = targetDest.name) {
                                when (targetDest) {
                                    AppDestination.CALENDAR -> CalendarRoute(viewModel)
                                    AppDestination.TIMELINE -> TimelineRoute(viewModel)
                                    AppDestination.SEARCH -> SearchRoute(viewModel)
                                    AppDestination.THEMES -> ThemesRoute(
                                        viewModel = viewModel,
                                        isPinEnabled = securityState.isPinEnabled,
                                        isBiometricEnabled = securityState.isBiometricEnabled,
                                        canUseBiometrics = canUseBiometrics,
                                        onOpenPinSettings = {
                                            if (securityState.isPinEnabled) {
                                                showPinOptionsDialog = true
                                            } else {
                                                firstEnteredPin = ""
                                                setupError = null
                                                pinFlowMode = PinFlowMode.SETUP
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isComposerOpen,
            enter = fadeIn(tween(160, easing = EmphasizedDecelerate)) + slideInVertically(
                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
                initialOffsetY = { it / 10 }
            ),
            exit = fadeOut(tween(130, easing = EmphasizedAccelerate)) + slideOutVertically(
                animationSpec = tween(160, easing = EmphasizedAccelerate),
                targetOffsetY = { it / 10 }
            )
        ) {
            ComposerRoute(viewModel)
        }

        if (pinFlowMode != PinFlowMode.NONE) {
            BackHandler {
                pinFlowMode = PinFlowMode.NONE
                firstEnteredPin = ""
                setupError = null
            }
            PinLockScreen(
                title = stringResource(
                    when (pinFlowMode) {
                        PinFlowMode.SETUP -> R.string.app_lock_setup_title
                        PinFlowMode.CONFIRM -> R.string.app_lock_confirm_title
                        PinFlowMode.VERIFY_DISABLE -> R.string.app_lock_verify_disable_title
                        PinFlowMode.NONE -> R.string.app_lock_setup_title
                    }
                ),
                subtitle = stringResource(
                    when (pinFlowMode) {
                        PinFlowMode.SETUP -> R.string.app_lock_setup_subtitle
                        PinFlowMode.CONFIRM -> R.string.app_lock_confirm_subtitle
                        PinFlowMode.VERIFY_DISABLE -> R.string.app_lock_verify_disable_subtitle
                        PinFlowMode.NONE -> R.string.app_lock_setup_subtitle
                    }
                ),
                errorMessage = setupError,
                lockoutUntilMillis = if (pinFlowMode == PinFlowMode.VERIFY_DISABLE) securityState.lockoutUntilMillis else 0L,
                appIconOption = activeIconOption,
                onPinComplete = { pin ->
                    when (pinFlowMode) {
                        PinFlowMode.SETUP -> {
                            firstEnteredPin = pin
                            setupError = null
                            pinFlowMode = PinFlowMode.CONFIRM
                        }
                        PinFlowMode.CONFIRM -> {
                            if (pin == firstEnteredPin) {
                                viewModel.setAppPin(pin)
                                pinFlowMode = PinFlowMode.NONE
                                firstEnteredPin = ""
                                setupError = null
                            } else {
                                firstEnteredPin = ""
                                setupError = mismatchPinMsg
                                pinFlowMode = PinFlowMode.SETUP
                            }
                        }
                        PinFlowMode.VERIFY_DISABLE -> {
                            viewModel.verifyPinOnly(pin) { ok ->
                                if (ok) {
                                    viewModel.disableAppPin()
                                    pinFlowMode = PinFlowMode.NONE
                                    setupError = null
                                } else {
                                    setupError = wrongPinMsg
                                }
                            }
                        }
                        PinFlowMode.NONE -> Unit
                    }
                },
                onCancel = {
                    pinFlowMode = PinFlowMode.NONE
                    firstEnteredPin = ""
                    setupError = null
                }
            )
        }
    }

    if (showPinOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showPinOptionsDialog = false },
            title = { Text(stringResource(R.string.app_lock_disable_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.app_lock_disable_message))
                    TextButton(
                        onClick = {
                            showPinOptionsDialog = false
                            firstEnteredPin = ""
                            setupError = null
                            pinFlowMode = PinFlowMode.SETUP
                        },
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Text(stringResource(R.string.app_lock_change_pin))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPinOptionsDialog = false
                        setupError = null
                        pinFlowMode = PinFlowMode.VERIFY_DISABLE
                    }
                ) {
                    Text(stringResource(R.string.app_lock_turn_off), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinOptionsDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun CalendarRoute(viewModel: ChronicleViewModel) {
    val visibleMonth by viewModel.visibleMonth.collectAsStateWithLifecycle()
    val selectedDay by viewModel.selectedDay.collectAsStateWithLifecycle()
    val prefs by viewModel.appPreferences.collectAsStateWithLifecycle()
    val glyphSummaries by viewModel.monthGlyphSummaries.collectAsStateWithLifecycle()
    val monthEntryCount by viewModel.monthEntryCount.collectAsStateWithLifecycle()
    val visibleMonthEntries by viewModel.visibleMonthEntries.collectAsStateWithLifecycle()
    val onThisDayEntries by viewModel.onThisDayEntries.collectAsStateWithLifecycle()
    val selectedDayEntries by viewModel.selectedDayEntries.collectAsStateWithLifecycle()
    val isLoaded by viewModel.isDayEntriesLoaded.collectAsStateWithLifecycle()
    val loadError by viewModel.loadError.collectAsStateWithLifecycle()

    CalendarScreen(
        visibleMonth = visibleMonth,
        selectedDay = selectedDay,
        weekStartsOnMonday = prefs.weekStartsOnMonday,
        hapticsEnabled = prefs.hapticsEnabled,
        monthEntryCount = monthEntryCount,
        visibleMonthEntries = visibleMonthEntries,
        onThisDayEntries = onThisDayEntries,
        glyphSummaries = glyphSummaries,
        selectedDayEntries = selectedDayEntries,
        isLoaded = isLoaded,
        loadError = loadError,
        onRetry = viewModel::retryLoad,
        onSetVisibleMonth = viewModel::setVisibleMonth,
        onSelectDay = viewModel::selectDay,
        onJumpToToday = viewModel::jumpToToday,
        onQuickAdd = { type -> viewModel.openNewEntry(type, selectedDay) },
        onEditEntry = viewModel::openEditEntry,
        onToggleChecklistItem = viewModel::toggleChecklistItem,
        onToggleTaskComplete = viewModel::toggleTaskCompleted
    )
}

@Composable
private fun TimelineRoute(viewModel: ChronicleViewModel) {
    val timelineFilter by viewModel.timelineFilter.collectAsStateWithLifecycle()
    val timelineEntries by viewModel.filteredTimelineEntries.collectAsStateWithLifecycle()
    val hasMoreEntries by viewModel.hasMoreTimelineEntries.collectAsStateWithLifecycle()
    val moneySummary by viewModel.timelineMoneySummary.collectAsStateWithLifecycle()
    val isLoaded by viewModel.isTimelineLoaded.collectAsStateWithLifecycle()
    val loadError by viewModel.loadError.collectAsStateWithLifecycle()

    TimelineScreen(
        entries = timelineEntries,
        filter = timelineFilter,
        isLoaded = isLoaded,
        loadError = loadError,
        hasMoreEntries = hasMoreEntries,
        moneySummaryOverride = moneySummary,
        onLoadMore = viewModel::loadMoreTimelineEntries,
        onRetry = viewModel::retryLoad,
        onSelectType = viewModel::setTimelineTypeFilter,
        onToggleReminders = viewModel::toggleTimelineReminderFilter,
        onEditEntry = viewModel::openEditEntry,
        onToggleChecklistItem = viewModel::toggleChecklistItem,
        onToggleTaskComplete = viewModel::toggleTaskCompleted,
        onJumpToDate = viewModel::jumpToDateFromOutside,
        onAddEntry = { viewModel.openNewEntry(EntryType.NOTE) }
    )
}

@Composable
private fun SearchRoute(viewModel: ChronicleViewModel) {
    val searchFilter by viewModel.searchFilter.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val prefs by viewModel.appPreferences.collectAsStateWithLifecycle()
    val isLoaded by viewModel.isSearchLoaded.collectAsStateWithLifecycle()
    val loadError by viewModel.loadError.collectAsStateWithLifecycle()

    SearchScreen(
        filter = searchFilter,
        categories = categories,
        showTagEmojis = prefs.showTagEmojis,
        results = searchResults,
        isLoaded = isLoaded,
        loadError = loadError,
        onRetry = viewModel::retryLoad,
        onQueryChange = viewModel::updateSearchQuery,
        onToggleType = viewModel::toggleSearchType,
        onToggleCategory = viewModel::toggleSearchCategory,
        onToggleMood = viewModel::toggleSearchMood,
        onToggleReminderOnly = viewModel::toggleSearchReminderOnly,
        onSelectDateRange = viewModel::setSearchDateRange,
        onClearFilters = viewModel::clearSearchFilters,
        onEditEntry = viewModel::openEditEntry,
        onJumpToDate = viewModel::jumpToDateFromOutside,
        onToggleChecklistItem = viewModel::toggleChecklistItem,
        onToggleTaskComplete = viewModel::toggleTaskCompleted
    )
}

@Composable
private fun ThemesRoute(
    viewModel: ChronicleViewModel,
    isPinEnabled: Boolean,
    isBiometricEnabled: Boolean,
    canUseBiometrics: Boolean,
    onOpenPinSettings: () -> Unit
) {
    val activeTemplate by viewModel.activeTemplate.collectAsStateWithLifecycle()
    val prefs by viewModel.appPreferences.collectAsStateWithLifecycle()
    val isBackupBusy by viewModel.isBackupBusy.collectAsStateWithLifecycle()

    ThemesScreen(
        activeTemplate = activeTemplate,
        preferences = prefs,
        isPinEnabled = isPinEnabled,
        isBiometricEnabled = isBiometricEnabled,
        canUseBiometrics = canUseBiometrics,
        isBackupBusy = isBackupBusy,
        onSelectTemplate = viewModel::selectTemplate,
        onQueueAppIcon = { option -> viewModel.queueAppIcon(option.id, option.displayName) },
        onCancelPendingAppIcon = viewModel::cancelPendingAppIcon,
        onToggleFollowSystemTheme = viewModel::setFollowSystemTheme,
        onToggleShowTagEmojis = viewModel::setShowTagEmojis,
        onToggleMondayStart = viewModel::setWeekStartsOnMonday,
        onToggleHaptics = viewModel::setHapticsEnabled,
        onToggleHidePreview = viewModel::setHideScreenPreview,
        onToggleBiometric = viewModel::setBiometricEnabled,
        onOpenPinSettings = onOpenPinSettings,
        onExportZip = viewModel::exportZipBackup,
        onExportEncryptedZip = viewModel::exportEncryptedZipBackup,
        onImportZip = viewModel::importZipBackup,
        onImportEncryptedZip = viewModel::importEncryptedZipBackup,
        onExportJson = viewModel::exportBackupJson,
        onExportCsv = viewModel::exportCsv,
        onImportJson = viewModel::importBackupJson
    )
}

@Composable
private fun ComposerRoute(viewModel: ChronicleViewModel) {
    val currentComposer by viewModel.composerState.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val prefs by viewModel.appPreferences.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSavingComposer.collectAsStateWithLifecycle()
    val state = currentComposer ?: return

    EntryComposerSheet(
        state = state,
        categories = categories,
        showTagEmojis = prefs.showTagEmojis,
        isSaving = isSaving,
        onRegisterTempAttachment = viewModel::registerTempAttachment,
        onReleaseTempAttachment = viewModel::releaseTempAttachment,
        onDismiss = viewModel::dismissComposer,
        onUpdate = viewModel::updateComposer,
        onAddChecklistRow = viewModel::addChecklistRow,
        onUpdateChecklistRow = viewModel::updateChecklistRow,
        onToggleChecklistRow = viewModel::toggleChecklistRow,
        onRemoveChecklistRow = viewModel::removeChecklistRow,
        onCreateCategory = viewModel::createCustomCategory,
        onSave = viewModel::saveComposer,
        onDelete = viewModel::deleteEntry
    )
}

private fun AppDestination.labelRes(): Int = when (this) {
    AppDestination.CALENDAR -> R.string.nav_calendar
    AppDestination.TIMELINE -> R.string.nav_timeline
    AppDestination.SEARCH -> R.string.nav_search
    AppDestination.THEMES -> R.string.nav_themes
}

private fun AppDestination.icon(selected: Boolean) = when (this) {
    AppDestination.CALENDAR -> if (selected) Icons.Rounded.CalendarMonth else Icons.Outlined.CalendarMonth
    AppDestination.TIMELINE -> if (selected) Icons.Rounded.ViewAgenda else Icons.Outlined.ViewAgenda
    AppDestination.SEARCH -> if (selected) Icons.Rounded.Search else Icons.Outlined.Search
    AppDestination.THEMES -> if (selected) Icons.Rounded.Palette else Icons.Outlined.Palette
}
