package com.familycall.launcher.telegram

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.familycall.launcher.data.Child
import com.familycall.launcher.domain.LaunchPlan
import com.familycall.launcher.domain.LaunchPlanner
import com.familycall.launcher.domain.TelegramAction
import com.familycall.launcher.domain.TelegramLinks
import com.familycall.launcher.domain.TelegramRow
import com.familycall.launcher.domain.TelegramTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What we really know after handing over to Telegram. Deliberately there is no "call started". */
enum class LaunchResult { CALL_REQUESTED, CHAT_OPENED, FAILED }

/**
 * Everything that talks to Telegram.
 *
 * Telegram has no public API or link that starts a private call. Two things exist:
 *
 *  1. Documented links that open a chat (see [TelegramLinks]).
 *  2. An undocumented door: when contact syncing is on, Telegram adds "Telegram Voice Call" and
 *     "Telegram Video Call" lines to the phone's contacts, the same lines the Contacts app shows.
 *     Opening such a line makes Telegram place the call. Telegram may remove this at any time.
 *
 * Not used: tg://call?phone=…, which needs an extra confirmation and offers to create a new
 * contact when the number is unknown, and accessibility automation, which is fragile and unsafe.
 */
class TelegramGateway(private val context: Context) {

    fun installedPackage(): String? = PACKAGES.firstOrNull { name ->
        try {
            context.packageManager.getPackageInfo(name, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun has(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    suspend fun planFor(child: Child): LaunchPlan = withContext(Dispatchers.IO) {
        val row = when (child.action) {
            TelegramAction.CHAT -> null
            TelegramAction.VOICE -> findRow(child, MIME_VOICE)
            TelegramAction.VIDEO -> findRow(child, MIME_VIDEO)
        }
        LaunchPlanner.plan(
            action = child.action,
            telegramInstalled = installedPackage() != null,
            contactsPermission = has(Manifest.permission.READ_CONTACTS),
            phonePermission = has(Manifest.permission.CALL_PHONE),
            callRow = row,
        )
    }

    /** People the admin can link a child to: everyone Telegram saved a call line for. */
    suspend fun syncedPeople(): List<TelegramRow> = withContext(Dispatchers.IO) {
        rows(MIME_VOICE).distinctBy { it.userId }.sortedBy { it.name.lowercase() }
    }

    suspend fun launch(activity: Activity, child: Child, plan: LaunchPlan): LaunchResult {
        val telegram = installedPackage() ?: return LaunchResult.FAILED
        if (plan is LaunchPlan.RequestCall) {
            val mime = if (plan.video) MIME_VIDEO else MIME_VOICE
            if (activity.open(rowIntent(telegram, plan.rowId, mime))) return LaunchResult.CALL_REQUESTED
        }
        return if (openChat(activity, telegram, child)) LaunchResult.CHAT_OPENED else LaunchResult.FAILED
    }

    private suspend fun openChat(activity: Activity, telegram: String, child: Child): Boolean {
        val target = TelegramTarget.parse(child.telegram)
        val profile = withContext(Dispatchers.IO) { findRow(child, MIME_PROFILE) }
        val intents = buildList {
            // Telegram's own contact line comes first: it points at exactly one person.
            profile?.let { add(rowIntent(telegram, it.rowId, MIME_PROFILE)) }
            val links = target?.let(TelegramLinks::chatUris).orEmpty() +
                child.linkedUserId?.let { TelegramLinks.chatUris(TelegramTarget.UserId(it)) }.orEmpty()
            links.forEach { add(Intent(Intent.ACTION_VIEW, Uri.parse(it)).setPackage(telegram)) }
        }
        return intents.any { activity.open(it) }
    }

    private fun rowIntent(telegram: String, rowId: Long, mime: String): Intent =
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(ContentUris.withAppendedId(ContactsContract.Data.CONTENT_URI, rowId), mime)
            .setPackage(telegram)

    private fun Activity.open(intent: Intent): Boolean = try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    private fun findRow(child: Child, mime: String): TelegramRow? {
        val target = TelegramTarget.parse(child.telegram)
        if (child.linkedUserId == null && target is TelegramTarget.Username) return null
        return LaunchPlanner.findRow(rows(mime), target, child.linkedUserId)
    }

    /** Row IDs can change when Telegram syncs again, so this is read fresh for every tap. */
    private fun rows(mime: String): List<TelegramRow> {
        if (!has(Manifest.permission.READ_CONTACTS)) return emptyList()
        val columns = arrayOf(
            ContactsContract.Data._ID,
            ContactsContract.Data.DATA4, // Telegram user ID
            ContactsContract.Data.DISPLAY_NAME,
            ContactsContract.Data.DATA3, // e.g. "Voice call +353871234567"
        )
        return try {
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                columns,
                "${ContactsContract.Data.MIMETYPE} = ?",
                arrayOf(mime),
                null,
            )?.use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        val userId = cursor.getString(1)?.toLongOrNull() ?: continue
                        add(TelegramRow(cursor.getLong(0), userId, cursor.getString(2).orEmpty(), cursor.getString(3).orEmpty()))
                    }
                }
            }.orEmpty()
        } catch (_: RuntimeException) {
            // Some phones throw from the contacts provider. Opening the chat still works.
            emptyList()
        }
    }

    companion object {
        const val PACKAGE = "org.telegram.messenger"
        private val PACKAGES = listOf(PACKAGE, "org.telegram.messenger.web")
        private const val MIME = "vnd.android.cursor.item/vnd.org.telegram.messenger.android"
        private const val MIME_VOICE = "$MIME.call"
        private const val MIME_VIDEO = "$MIME.call.video"
        private const val MIME_PROFILE = "$MIME.profile"
    }
}
