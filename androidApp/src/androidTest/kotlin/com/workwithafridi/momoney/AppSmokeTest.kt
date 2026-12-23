package com.workwithafridi.momoney

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

/**
 * Launches the real app (production wiring: Room, DataStore, Binance) and checks that the first
 * screen renders, whichever persisted state the device is in.
 */
class AppSmokeTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun appStartsAndShowsAFirstScreen() {
        val firstScreen = hasText("Skip") or hasText("Continue", substring = true) or hasText("Market")
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodes(firstScreen, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
