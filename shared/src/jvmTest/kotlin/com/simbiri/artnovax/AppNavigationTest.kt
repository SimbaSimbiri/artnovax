package com.simbiri.artnovax

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.dp
import com.simbiri.artnovax.account.FakeServer
import com.simbiri.artnovax.account.MemorySessionStore
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AppNavigationTest {

    @Test
    fun `every area opens from the navigation`() = runApp(width = 400f, height = 800f) {
        onNodeWithText("A calmer way to create.").assertIsDisplayed()

        listOf(
            "Sessions" to "Grounding Through Color",
            "Journey" to "Your streak, time, and mood trend will appear here.",
            "Me" to "Your profile, reminders, and privacy settings will appear here.",
            "Home" to "A calmer way to create.",
        ).forEach { (label, content) ->
            navigationItem(label).performClick()
            navigationItem(label).assertIsSelected()
            waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(content)).fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText(content).assertIsDisplayed()
        }
    }

    @Test
    fun `phones have the navigation at the bottom`() = runApp(width = 400f, height = 800f) {
        assertTrue(navigationItem("Home").getUnclippedBoundsInRoot().top > 700.dp)
    }

    @Test
    fun `tablets have the navigation at the side`() = runApp(width = 800f, height = 1_280f) {
        assertNavigationAtSide()
    }

    @Test
    fun `desktop windows have the navigation at the side`() = runApp(width = 1_100f, height = 760f) {
        assertNavigationAtSide()
    }

    private fun ComposeUiTest.assertNavigationAtSide() {
        val home = navigationItem("Home").getUnclippedBoundsInRoot()
        val profile = navigationItem("Me").getUnclippedBoundsInRoot()

        assertTrue(home.right < 200.dp && profile.right < 200.dp)
        assertTrue(profile.top > home.bottom)
    }

    private fun ComposeUiTest.navigationItem(label: String) = onNode(hasText(label) and hasClickAction())

    private fun runApp(width: Float, height: Float, test: ComposeUiTest.() -> Unit) =
        runSkikoComposeUiTest(size = Size(width, height)) {
            val services = FakeServer().services(MemorySessionStore(FakeServer.session()))
            setContent { App(services) }
            waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("Sessions")).fetchSemanticsNodes().isNotEmpty() }
            test()
        }
}
