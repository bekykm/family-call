package com.familycall.launcher

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.BatteryManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.familycall.launcher.data.Child
import com.familycall.launcher.domain.LaunchPlan
import com.familycall.launcher.domain.TelegramAction
import com.familycall.launcher.system.InstalledApp
import com.familycall.launcher.system.PhoneCaller
import com.familycall.launcher.telegram.LaunchResult
import com.familycall.launcher.ui.AdminViewModel
import com.familycall.launcher.ui.AppsScreen
import com.familycall.launcher.ui.EditChildScreen
import com.familycall.launcher.ui.FamilyTheme
import com.familycall.launcher.ui.HomeMessage
import com.familycall.launcher.ui.HomeScreen
import com.familycall.launcher.ui.HomeUiState
import com.familycall.launcher.ui.HomeViewModel
import com.familycall.launcher.ui.OpeningScreen
import com.familycall.launcher.ui.ProblemScreen
import com.familycall.launcher.ui.Screen
import com.familycall.launcher.ui.SetupActions
import com.familycall.launcher.ui.SetupScreen
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

class MainActivity : ComponentActivity() {
    private val app get() = application as FamilyCallApp
    private val home: HomeViewModel by viewModels()
    private val admin: AdminViewModel by viewModels()

    private var charging by mutableStateOf(false)
    private var resumeCount by mutableIntStateOf(0)

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            charging = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        }
    }

    private val photoPicker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) admin.importPhoto(uri)
    }

    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        admin.refreshReadiness()
        // After "don't ask again" Android shows no question any more, so open the settings page.
        if (results.any { (name, granted) -> !granted && !shouldShowRequestPermissionRationale(name) }) {
            app.device.openAppDetails(this)
        }
    }

    private val homeRoleRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        admin.refreshReadiness()
        if (!app.device.isDefaultLauncher()) app.device.openHomeSettings(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        setContent { FamilyTheme { Root() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) home.goHome()
    }

    override fun onStart() {
        super.onStart()
        ContextCompat.registerReceiver(
            this,
            batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onResume() {
        super.onResume()
        app.phoneHint.hide()
        admin.refreshReadiness()
        resumeCount++
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver(batteryReceiver)
        if (!isChangingConfigurations) home.onLeftScreen()
    }

    @Composable
    private fun Root() {
        val state by home.state.collectAsStateWithLifecycle()

        LaunchedEffect(resumeCount, state.loaded, state.settings.keepVolumeMax) {
            if (state.loaded && state.settings.keepVolumeMax) app.device.maximizeVolume()
        }
        LaunchedEffect(charging, state.settings.keepScreenOnWhileCharging) {
            if (charging && state.settings.keepScreenOnWhileCharging) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        LaunchedEffect(state.screen, resumeCount) { setSystemBars(visible = state.screen != Screen.HOME) }

        // A launcher has nowhere to go back to. On Mom's screen Back only closes messages.
        BackHandler {
            when (state.screen) {
                Screen.HOME -> if (state.message != null) home.dismissMessage() else home.setPhoneMode(false)
                Screen.SETUP -> home.show(Screen.HOME)
                Screen.EDIT, Screen.APPS -> home.show(Screen.SETUP)
            }
        }

        when (state.screen) {
            Screen.HOME -> Home(state)
            Screen.SETUP -> {
                val ready by admin.readiness.collectAsStateWithLifecycle()
                SetupScreen(state.children, state.settings, ready, app.photos::load, setupActions)
            }
            Screen.EDIT -> Edit()
            Screen.APPS -> {
                val apps by produceState(emptyList<InstalledApp>()) { value = app.device.installedApps() }
                AppsScreen(apps, onOpen = { app.device.openApp(this, it) }, onBack = { home.show(Screen.SETUP) })
            }
        }
    }

    @Composable
    private fun Home(state: HomeUiState) {
        when (val message = state.message) {
            null -> HomeScreen(
                state = state,
                loadPhoto = app.photos::load,
                onChild = { child ->
                    val phone = child.phone
                    if (state.phoneMode && phone != null) PhoneCaller.call(this, phone) else home.onChildTapped(child)
                },
                onSos = { PhoneCaller.call(this, state.settings.sosNumber) },
                onCall = {
                    if (state.children.any { it.phone != null }) home.setPhoneMode(true) else PhoneCaller.openDialer(this)
                },
                onBack = { home.setPhoneMode(false) },
                onSetup = { home.show(Screen.SETUP) },
            )
            is HomeMessage.Opening -> Opening(message)
            HomeMessage.TelegramMissing -> ProblemScreen(
                title = stringResource(R.string.telegram_missing_title),
                body = stringResource(R.string.telegram_missing_body),
                button = stringResource(R.string.install_telegram),
                onButton = { app.device.openTelegramInstall(this) },
                onBack = home::dismissMessage,
            )
            is HomeMessage.Failed -> ProblemScreen(
                title = stringResource(R.string.failed_title),
                body = null,
                button = stringResource(R.string.normal_call),
                onButton = { PhoneCaller.call(this, message.child.phone.orEmpty()) },
                onBack = home::dismissMessage,
            )
        }
    }

    @Composable
    private fun Opening(message: HomeMessage.Opening) {
        val plan = message.plan
        val showHintHere = !app.phoneHint.canShow()
        val tapped = remember(message) { CompletableDeferred<Unit>() }

        LaunchedEffect(message) {
            if (plan == null) return@LaunchedEffect
            val mustTapIcon = plan is LaunchPlan.OpenChat && plan.showPhoneHint
            withTimeoutOrNull(if (mustTapIcon && showHintHere) HINT_MS else OPENING_MS) { tapped.await() }

            val result = app.telegram.launch(this@MainActivity, message.child, plan)
            val needsIconTap = result == LaunchResult.CHAT_OPENED && message.child.action != TelegramAction.CHAT
            if (needsIconTap) app.phoneHint.show()
            home.onLaunchResult(message.child, result)
            if (result != LaunchResult.FAILED) {
                // Normally Telegram covers us long before this. It only matters in split screen.
                delay(AFTER_LAUNCH_MS)
                home.dismissMessage()
            }
        }
        OpeningScreen(message, showHintHere, app.photos::load, onTap = { if (plan != null) tapped.complete(Unit) })
    }

    @Composable
    private fun Edit() {
        val draft by admin.draft.collectAsStateWithLifecycle()
        val check by admin.check.collectAsStateWithLifecycle()
        val people by admin.people.collectAsStateWithLifecycle()
        EditChildScreen(
            draft = draft,
            check = check,
            people = people,
            loadPhoto = app.photos::load,
            onEdit = admin::edit,
            onPickPhoto = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onOpenPeople = admin::openPeople,
            onClosePeople = admin::closePeople,
            onLink = admin::link,
            onCheck = admin::checkDirectCall,
            onSave = { admin.save { home.show(Screen.SETUP) } },
            onSaveAndTest = {
                admin.save { saved ->
                    home.show(Screen.HOME)
                    home.onChildTapped(saved)
                }
            },
            onDelete = { child -> admin.delete(child) { home.show(Screen.SETUP) } },
            onBack = { home.show(Screen.SETUP) },
        )
    }

    private val setupActions = object : SetupActions {
        private val activity get() = this@MainActivity
        private val device get() = app.device

        override fun home() = home.show(Screen.HOME)
        override fun addChild() = openEditor(null)
        override fun editChild(child: Child) = openEditor(child)
        override fun moveChild(child: Child, by: Int) = admin.move(child, by)
        override fun setSosNumber(value: String) = admin.setSosNumber(value)
        override fun setKeepScreenOn(value: Boolean) = admin.setKeepScreenOn(value)
        override fun setKeepVolumeMax(value: Boolean) = admin.setKeepVolumeMax(value)
        override fun allowContacts() = permissionRequest.launch(arrayOf(Manifest.permission.READ_CONTACTS))
        override fun allowPhone() = permissionRequest.launch(arrayOf(Manifest.permission.CALL_PHONE))
        override fun maximizeVolume() = device.maximizeVolume()
        override fun allApps() = home.show(Screen.APPS)
        override fun allowOverlay() { device.openOverlaySettings(activity) }
        override fun soundSettings() { device.openSoundSettings(activity) }
        override fun androidSettings() { device.openAndroidSettings(activity) }
        override fun changeDefaultLauncher() { device.openHomeSettings(activity) }

        override fun otherLauncher() {
            if (!device.openOtherLauncher(activity)) device.openHomeSettings(activity)
        }

        override fun makeDefaultLauncher() {
            val request = device.requestHomeIntent()
            if (request != null) homeRoleRequest.launch(request) else device.openHomeSettings(activity)
        }

        override fun telegram() {
            val installed = app.telegram.installedPackage()
            if (installed == null || !device.openTelegram(activity, installed)) device.openTelegramInstall(activity)
        }

        override fun telegramAndroidSettings() {
            app.telegram.installedPackage()?.let { device.openAppDetails(activity, it) }
        }

        private fun openEditor(child: Child?) {
            admin.startDraft(child)
            home.show(Screen.EDIT)
        }
    }

    /** Hides the bars on Mom's screen. A swipe from the edge still shows them for a moment. */
    private fun setSystemBars(visible: Boolean) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (visible) bars.show(WindowInsetsCompat.Type.systemBars()) else bars.hide(WindowInsetsCompat.Type.systemBars())
    }

    private companion object {
        const val OPENING_MS = 500L
        const val HINT_MS = 3_500L
        const val AFTER_LAUNCH_MS = 4_000L
    }
}
