package com.workwithafridi.momoney.support

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.printToLog
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo

/** Small vocabulary for driving the app by what the user sees. */
class JourneyRobot(private val compose: ComposeTestRule) {

    fun waitFor(matcher: SemanticsMatcher, timeoutMillis: Long = 10_000) {
        try {
            compose.waitUntil(timeoutMillis) {
                compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (e: Throwable) {
            // Leave the screen contents in logcat (tag JOURNEY) to diagnose the failure.
            runCatching { compose.onAllNodes(isRoot()).onFirst().printToLog("JOURNEY", maxDepth = 40) }
            throw AssertionError("Timed out waiting for ${matcher.description}", e)
        }
    }

    /** Visible text, or an animated figure that exposes its value as a content description. */
    fun shows(text: String, substring: Boolean = false): SemanticsMatcher =
        hasText(text, substring = substring) or hasContentDescription(text, substring = substring)

    fun waitForText(text: String, substring: Boolean = false, timeoutMillis: Long = 10_000) =
        waitFor(shows(text, substring), timeoutMillis)

    fun waitUntilGone(text: String, timeoutMillis: Long = 10_000) {
        compose.waitUntil(timeoutMillis) {
            compose.onAllNodes(shows(text)).fetchSemanticsNodes().isEmpty()
        }
    }

    /** The clickable node showing [text] (buttons merge their label into one node). */
    fun button(text: String, substring: Boolean = false): SemanticsNodeInteraction =
        compose.onNode(hasText(text, substring = substring) and hasClickAction())

    fun tap(text: String, substring: Boolean = false) {
        waitFor(hasText(text, substring = substring) and hasClickAction())
        button(text, substring).also { runCatching { it.performScrollTo() } }.performClick()
        compose.waitForIdle()
    }

    fun tab(name: String) = tap(name)

    fun type(amount: String) = amount.forEach { c ->
        compose.onNode(hasContentDescription(if (c == '.') "Decimal point" else c.toString()) and hasClickAction()).performClick()
    }

    fun backspace(times: Int = 1) = repeat(times) {
        compose.onNode(hasContentDescription("Delete", substring = true) and hasClickAction()).performClick()
    }

    fun buy(usd: String) {
        tap("Buy BTC")
        waitForText("Review buy")
        type(usd)
        tap("Review buy")
        tap("Confirm buy")
    }
}
