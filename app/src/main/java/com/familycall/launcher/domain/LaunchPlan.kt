package com.familycall.launcher.domain

enum class TelegramAction { CHAT, VOICE, VIDEO }

/** Why we open a chat instead of asking Telegram to start a call. */
enum class ChatReason { REQUESTED, NEEDS_CONTACTS_PERMISSION, NEEDS_PHONE_PERMISSION, NO_CALL_SHORTCUT }

/** One "Telegram Voice Call" or "Telegram Video Call" line that Telegram saved in the phone's contacts. */
data class TelegramRow(val rowId: Long, val userId: Long, val name: String, val label: String) {
    /** The full number Telegram wrote into the label, for example "+353871234567". */
    val phone: String?
        get() = if ('+' in label) label.substringAfterLast('+').filter(Char::isDigit).takeIf { it.length in 7..15 }?.let { "+$it" } else null
}

sealed interface LaunchPlan {
    data object TelegramMissing : LaunchPlan

    /** Ask Telegram to start the call. Telegram never tells us whether it really did. */
    data class RequestCall(val rowId: Long, val video: Boolean) : LaunchPlan

    /** [showPhoneHint] is true when Mom still has to tap the phone icon herself. */
    data class OpenChat(val reason: ChatReason) : LaunchPlan {
        val showPhoneHint: Boolean get() = reason != ChatReason.REQUESTED
    }
}

object LaunchPlanner {
    fun plan(
        action: TelegramAction,
        telegramInstalled: Boolean,
        contactsPermission: Boolean,
        phonePermission: Boolean,
        callRow: TelegramRow?,
    ): LaunchPlan = when {
        !telegramInstalled -> LaunchPlan.TelegramMissing
        action == TelegramAction.CHAT -> LaunchPlan.OpenChat(ChatReason.REQUESTED)
        !contactsPermission -> LaunchPlan.OpenChat(ChatReason.NEEDS_CONTACTS_PERMISSION)
        !phonePermission -> LaunchPlan.OpenChat(ChatReason.NEEDS_PHONE_PERMISSION)
        callRow == null -> LaunchPlan.OpenChat(ChatReason.NO_CALL_SHORTCUT)
        else -> LaunchPlan.RequestCall(callRow.rowId, video = action == TelegramAction.VIDEO)
    }

    /**
     * Finds the line that belongs to this child. Only exact matches count: calling the wrong
     * person would be worse than opening the chat.
     */
    fun findRow(rows: List<TelegramRow>, target: TelegramTarget?, linkedUserId: Long?): TelegramRow? {
        if (linkedUserId != null) return rows.firstOrNull { it.userId == linkedUserId }
        return when (target) {
            is TelegramTarget.UserId -> rows.firstOrNull { it.userId == target.id }
            is TelegramTarget.Phone -> rows.firstOrNull { it.phone == "+${target.digits}" }
            is TelegramTarget.Username, null -> null
        }
    }
}
