package com.simbiri.artnovax

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.setMain
import javax.swing.SwingUtilities
import kotlin.coroutines.CoroutineContext

/**
 * Runs screens and their view models on one thread, as in the real apps.
 * Without this, view models would run in the background and change their state
 * at the same time as the screen.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
internal fun runUiTest(
    size: Size,
    test: ComposeUiTest.() -> Unit,
) {
    val composition = StandardTestDispatcher()
    Dispatchers.setMain(TestThreadDispatcher(composition, Thread.currentThread()))
    // Stays in place afterwards, because a view model may still be finishing.
    runSkikoComposeUiTest(size = size, effectContext = composition) { test() }
}

/** Sends work from other threads to the queue of the screens. */
private class TestThreadDispatcher(
    private val composition: TestDispatcher,
    private val testThread: Thread,
) : CoroutineDispatcher() {
    /** The test tool draws on the thread of Swing while the test waits. */
    override fun isDispatchNeeded(context: CoroutineContext): Boolean =
        Thread.currentThread() !== testThread && !SwingUtilities.isEventDispatchThread()

    override fun dispatch(context: CoroutineContext, block: Runnable) = composition.dispatch(context, block)
}
