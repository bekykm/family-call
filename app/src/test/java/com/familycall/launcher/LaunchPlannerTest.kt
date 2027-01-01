package com.familycall.launcher

import com.familycall.launcher.domain.ChatReason
import com.familycall.launcher.domain.LaunchPlan
import com.familycall.launcher.domain.LaunchPlanner
import com.familycall.launcher.domain.TelegramAction
import com.familycall.launcher.domain.TelegramRow
import com.familycall.launcher.domain.TelegramTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LaunchPlannerTest {
    private val sara = TelegramRow(rowId = 10, userId = 1, name = "Sara", label = "Voice call +353871234567")
    private val daniel = TelegramRow(rowId = 20, userId = 2, name = "Daniel", label = "Voice call +251911234567")
    private val rows = listOf(sara, daniel)

    private fun plan(
        action: TelegramAction = TelegramAction.VOICE,
        installed: Boolean = true,
        contacts: Boolean = true,
        phone: Boolean = true,
        row: TelegramRow? = sara,
    ) = LaunchPlanner.plan(action, installed, contacts, phone, row)

    @Test fun missingTelegramAlwaysWins() {
        TelegramAction.entries.forEach { assertEquals(LaunchPlan.TelegramMissing, plan(action = it, installed = false)) }
    }

    @Test fun requestsVoiceAndVideo() {
        assertEquals(LaunchPlan.RequestCall(10, video = false), plan())
        assertEquals(LaunchPlan.RequestCall(10, video = true), plan(action = TelegramAction.VIDEO))
    }

    @Test fun fallsBackToChatWithPhoneHint() {
        mapOf(
            plan(contacts = false) to ChatReason.NEEDS_CONTACTS_PERMISSION,
            plan(phone = false) to ChatReason.NEEDS_PHONE_PERMISSION,
            plan(row = null) to ChatReason.NO_CALL_SHORTCUT,
        ).forEach { (plan, reason) ->
            assertEquals(LaunchPlan.OpenChat(reason), plan)
            assertTrue((plan as LaunchPlan.OpenChat).showPhoneHint)
        }
    }

    @Test fun chatOnlyNeverCallsAndShowsNoHint() {
        val plan = plan(action = TelegramAction.CHAT) as LaunchPlan.OpenChat
        assertFalse(plan.showPhoneHint)
    }

    @Test fun findsTheRightPerson() {
        assertEquals(daniel, LaunchPlanner.findRow(rows, TelegramTarget.Username("dan_k"), linkedUserId = 2))
        assertEquals(daniel, LaunchPlanner.findRow(rows, TelegramTarget.Phone("251911234567"), null))
        assertEquals(sara, LaunchPlanner.findRow(rows, TelegramTarget.UserId(1), null))
    }

    @Test fun readsPhoneNumberFromTelegramLabel() {
        assertEquals("+353871234567", sara.phone)
        assertNull(sara.copy(label = "Voice call Sara").phone)
    }

    @Test fun neverGuessesAPerson() {
        assertNull(LaunchPlanner.findRow(rows, TelegramTarget.Username("sara_k"), null))
        assertNull(LaunchPlanner.findRow(rows, TelegramTarget.Phone("911234567"), null))
        assertNull(LaunchPlanner.findRow(rows, TelegramTarget.Phone("353871234567"), linkedUserId = 99))
        assertNull(LaunchPlanner.findRow(listOf(sara.copy(label = "Voice call Sara 353871234567")), TelegramTarget.Phone("353871234567"), null))
        assertNull(LaunchPlanner.findRow(emptyList(), null, null))
    }
}
