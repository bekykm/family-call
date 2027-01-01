package com.familycall.launcher

import com.familycall.launcher.domain.TelegramLinks
import com.familycall.launcher.domain.TelegramTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TelegramTargetTest {
    private fun parse(text: String) = TelegramTarget.parse(text)

    @Test fun usernames() {
        val expected = TelegramTarget.Username("sara_k")
        listOf("sara_k", "@sara_k", " @sara_k ", "t.me/sara_k", "https://t.me/sara_k", "https://t.me/sara_k?profile")
            .forEach { assertEquals(it, expected, parse(it)) }
    }

    @Test fun phoneNumbers() {
        val expected = TelegramTarget.Phone("353871234567")
        listOf("+353871234567", "+353 87 123 4567", "+353 (87) 123-4567", "00353871234567", "https://t.me/+353871234567", "\u202A+353 87 123 4567\u202C")
            .forEach { assertEquals(it, expected, parse(it)) }
    }

    @Test fun numericChatId() {
        assertEquals(TelegramTarget.UserId(123456789L), parse("123456789"))
        assertEquals(TelegramTarget.UserId(7123456789L), parse("7123456789"))
    }

    @Test fun rejectsWhatCannotWork() {
        listOf(
            "", "   ", "@", "@ab", "@1abc", "@sara k", "sara k", "+", "+12", "+0871234567",
            "0871234567",            // local number, no country code
            "-1001234567890",        // group, not a person
            "https://t.me/+AbCdEf123", // group invite link
            "+35387123456789012", "99999999999999999999999",
        ).forEach { assertNull("'$it' must be rejected", parse(it)) }
    }

    @Test fun chatLinks() {
        assertEquals("tg://resolve?domain=sara_k", TelegramLinks.chatUris(TelegramTarget.Username("sara_k")).first())
        assertEquals("tg://resolve?phone=353871234567", TelegramLinks.chatUris(TelegramTarget.Phone("353871234567")).first())
        assertEquals("tg://openmessage?user_id=42", TelegramLinks.chatUris(TelegramTarget.UserId(42)).first())
    }
}
