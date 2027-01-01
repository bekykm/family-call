package com.familycall.launcher

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.familycall.launcher.data.Child
import com.familycall.launcher.domain.ChatReason
import com.familycall.launcher.domain.LaunchPlan
import com.familycall.launcher.ui.HomeMessage
import com.familycall.launcher.ui.HomeScreen
import com.familycall.launcher.ui.HomeUiState
import com.familycall.launcher.ui.OpeningScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {
    @get:Rule val compose = createComposeRule()

    private val children = (1L..25L).map { Child(id = it, name = "Child $it", telegram = "@child_$it", phone = if (it == 2L) "123" else null) }

    private fun show(state: HomeUiState, onChild: (Child) -> Unit = {}, onSos: () -> Unit = {}) = compose.setContent {
        HomeScreen(state, { null }, onChild, onSos, {}, {}, {})
    }

    @Test fun twentyFiveChildrenCanAllBeReachedAndTapped() {
        var tapped: Child? = null
        show(HomeUiState(loaded = true, children = children), onChild = { tapped = it })
        compose.onNodeWithTag("children").performScrollToNode(hasContentDescription("Child 25"))
        compose.onNodeWithContentDescription("Child 25").performClick()
        compose.runOnIdle { assertEquals(25L, tapped?.id) }
    }

    @Test fun sosStaysVisibleWithManyChildren() {
        var pressed = 0
        show(HomeUiState(loaded = true, children = children), onSos = { pressed++ })
        compose.onNodeWithTag("sos").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, pressed) }
    }

    @Test fun phoneModeShowsOnlyChildrenWithAPhoneNumber() {
        show(HomeUiState(loaded = true, children = children, phoneMode = true))
        compose.onNodeWithContentDescription("Child 2").assertIsDisplayed()
        compose.onNodeWithContentDescription("Child 1").assertDoesNotExist()
    }

    @Test fun hintAppearsOnlyWhenMomMustTapTheIcon() {
        compose.setContent {
            OpeningScreen(HomeMessage.Opening(children[0], LaunchPlan.OpenChat(ChatReason.NO_CALL_SHORTCUT)), true, { null }, {})
        }
        // The very first screen on a slow phone can take a moment to get its size.
        compose.waitUntil(10_000) { runCatching { compose.onNodeWithTag("phone-hint").assertIsDisplayed() }.isSuccess }
    }

    @Test fun noHintWhenACallWasRequested() {
        compose.setContent { OpeningScreen(HomeMessage.Opening(children[0], LaunchPlan.RequestCall(1, false)), true, { null }, {}) }
        compose.onNodeWithTag("phone-hint").assertDoesNotExist()
    }
}
