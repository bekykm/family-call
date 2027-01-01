package com.familycall.launcher.system

import android.app.Activity
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.graphics.drawable.toBitmap
import com.familycall.launcher.telegram.TelegramGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledApp(val label: String, val component: ComponentName, val icon: Bitmap)

class DeviceControls(private val context: Context) {

    /** Turns up ringtone, notifications, media and in-call volume. Skips what Android refuses. */
    fun maximizeVolume() {
        val audio = context.getSystemService(AudioManager::class.java)
        val streams = listOf(
            AudioManager.STREAM_RING,
            AudioManager.STREAM_NOTIFICATION,
            AudioManager.STREAM_MUSIC,
            AudioManager.STREAM_VOICE_CALL,
        )
        streams.forEach { stream ->
            try {
                audio.setStreamVolume(stream, audio.getStreamMaxVolume(stream), 0)
            } catch (_: SecurityException) {
                // Do Not Disturb is on. The admin can change it in the sound settings.
            }
        }
    }

    fun isDefaultLauncher(): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val current = context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
        return current?.activityInfo?.packageName == context.packageName
    }

    /** The system question "Use as default Home app?", or null if this phone does not offer it. */
    fun requestHomeIntent(): Intent? {
        if (Build.VERSION.SDK_INT < 29) return null
        val roles = context.getSystemService(RoleManager::class.java) ?: return null
        val canAsk = roles.isRoleAvailable(RoleManager.ROLE_HOME) && !roles.isRoleHeld(RoleManager.ROLE_HOME)
        return if (canAsk) roles.createRequestRoleIntent(RoleManager.ROLE_HOME) else null
    }

    fun openHomeSettings(activity: Activity): Boolean =
        start(activity, Intent(Settings.ACTION_HOME_SETTINGS)) || start(activity, Intent(Settings.ACTION_SETTINGS))

    fun openSoundSettings(activity: Activity): Boolean = start(activity, Intent(Settings.ACTION_SOUND_SETTINGS))

    fun openAndroidSettings(activity: Activity): Boolean = start(activity, Intent(Settings.ACTION_SETTINGS))

    fun openOverlaySettings(activity: Activity): Boolean =
        start(activity, Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))) ||
            start(activity, Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))

    /** Android's page for one app: permissions, notifications and battery use. */
    fun openAppDetails(activity: Activity, packageName: String = context.packageName): Boolean =
        start(activity, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))

    fun openTelegram(activity: Activity, packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        return start(activity, intent)
    }

    fun openTelegramInstall(activity: Activity): Boolean =
        start(activity, Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${TelegramGateway.PACKAGE}"))) ||
            start(activity, Intent(Intent.ACTION_VIEW, Uri.parse("https://telegram.org/android")))

    /** Opens the phone's original home screen without changing the default. */
    fun openOtherLauncher(activity: Activity): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return context.packageManager.queryIntentActivities(home, 0)
            .filter { it.activityInfo.packageName != context.packageName }
            .sortedByDescending { it.priority >= 0 } // Android's own fallback screen has a negative priority.
            .any { found ->
                val component = ComponentName(found.activityInfo.packageName, found.activityInfo.name)
                start(activity, Intent(home).setComponent(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
    }

    suspend fun installedApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val manager = context.packageManager
        val launchable = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        manager.queryIntentActivities(launchable, 0)
            .filter { it.activityInfo.packageName != context.packageName }
            .map {
                InstalledApp(
                    label = it.loadLabel(manager).toString(),
                    component = ComponentName(it.activityInfo.packageName, it.activityInfo.name),
                    icon = it.loadIcon(manager).toBitmap(96, 96),
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    fun openApp(activity: Activity, app: InstalledApp): Boolean = start(
        activity,
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(app.component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
    )

    private fun start(activity: Activity, intent: Intent): Boolean = try {
        activity.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
