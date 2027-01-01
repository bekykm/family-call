package com.familycall.launcher.system

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.telephony.PhoneNumberUtils
import androidx.core.content.ContextCompat
import com.familycall.launcher.domain.PhoneNumbers

/** Normal cellular calls through the phone's own dialer app. */
object PhoneCaller {
    /**
     * Calls [rawNumber] directly when Android allows it, otherwise opens the dialer with the number
     * filled in. Android does not let ordinary apps call emergency numbers such as 112 by
     * themselves, so for those the dialer opens and the green button must still be pressed.
     */
    fun call(activity: Activity, rawNumber: String): Boolean {
        val number = PhoneNumbers.clean(rawNumber) ?: return openDialer(activity)
        val uri = Uri.fromParts("tel", number, null)
        val allowed = ContextCompat.checkSelfPermission(activity, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED
        if (allowed && !isEmergency(number) && start(activity, Intent(Intent.ACTION_CALL, uri))) return true
        return start(activity, Intent(Intent.ACTION_DIAL, uri))
    }

    fun openDialer(activity: Activity): Boolean = start(activity, Intent(Intent.ACTION_DIAL))

    @Suppress("DEPRECATION")
    private fun isEmergency(number: String): Boolean =
        number in COMMON_EMERGENCY || try {
            PhoneNumberUtils.isEmergencyNumber(number)
        } catch (_: RuntimeException) {
            false // Tablets without a phone radio.
        }

    private fun start(activity: Activity, intent: Intent): Boolean = try {
        activity.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    private val COMMON_EMERGENCY = setOf("112", "911", "999", "000", "110", "119", "907", "991", "939")
}
