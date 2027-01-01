package com.familycall.launcher.domain

/** The three ways to say who a child is on Telegram. */
sealed interface TelegramTarget {
    data class Username(val name: String) : TelegramTarget

    /** Digits only, including the country code, without "+". */
    data class Phone(val digits: String) : TelegramTarget

    /** The numeric chat ID of a private chat, which is the person's user ID. */
    data class UserId(val id: Long) : TelegramTarget

    companion object {
        private val USERNAME = Regex("^[A-Za-z][A-Za-z0-9_]{3,31}$")
        private val LINK = Regex("^(?:https?://)?(?:www\\.)?(?:t\\.me|telegram\\.me|telegram\\.dog)/", RegexOption.IGNORE_CASE)
        private val FORMATTING = Regex("[\\s()\\-.\\u200B-\\u200F\\u202A-\\u202E\\u2066-\\u2069\\u00A0]")

        /**
         * Understands @name, name, t.me/name, +353 87 123 4567, 00353871234567 and numeric IDs.
         * Returns null when the text cannot be used.
         *
         * Plain digits are treated as a chat ID. A phone number must start with + or 00, because
         * Telegram needs the country code and the two would otherwise look the same.
         */
        fun parse(raw: String): TelegramTarget? {
            var text = raw.trim()
            val link = LINK.find(text)
            if (link != null) text = text.substring(link.range.last + 1).takeWhile { it != '/' && it != '?' && it != '#' }

            if (!text.startsWith("@") && USERNAME.matches(text)) return Username(text)
            if (text.startsWith("@")) return text.drop(1).takeIf(USERNAME::matches)?.let(::Username)

            // Negative IDs are groups and channels, which cannot be called.
            if (text.startsWith("-")) return null

            val compact = text.replace(FORMATTING, "")
            val international = when {
                compact.startsWith("+") -> compact.drop(1)
                compact.startsWith("00") -> compact.drop(2)
                else -> null
            }
            if (international != null) {
                val valid = international.length in 7..15 && international.all { it in '0'..'9' } && international[0] != '0'
                return if (valid) Phone(international) else null
            }
            // A leading 0 is a local phone number without country code.
            if (compact.isEmpty() || compact[0] == '0' || !compact.all { it in '0'..'9' }) return null
            return compact.toLongOrNull()?.let(::UserId)
        }
    }
}

object TelegramLinks {
    /** Links that open a private chat, best first. None of them starts a call. */
    fun chatUris(target: TelegramTarget): List<String> = when (target) {
        is TelegramTarget.Username -> listOf(
            "tg://resolve?domain=${target.name}",
            "https://t.me/${target.name}",
        )
        is TelegramTarget.Phone -> listOf(
            "tg://resolve?phone=${target.digits}",
            "https://t.me/+${target.digits}",
        )
        is TelegramTarget.UserId -> listOf(
            "tg://openmessage?user_id=${target.id}",
            "tg://user?id=${target.id}",
        )
    }
}
