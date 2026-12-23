package io.github.ndev.flockeyes

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.platform.app.InstrumentationRegistry

/**
 * What's on the screen, and taps on it. Compose's own way of finding things reads them on the test's thread,
 * which only goes well while the app is at rest; with the camera running it never is, and now and then both
 * read at once and the test failed ("multithreaded access to SnapshotStateObserver"). Here everything is
 * read on the main thread, between two frames, and tapped like a finger does.
 */
class Screen(private val compose: ComposeTestRule) {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    fun text(text: String, substring: Boolean = false) = Found(hasText(text, substring))
    fun tag(tag: String) = Found(hasTestTag(tag))
    fun described(text: String) = Found(hasContentDescription(text))

    inner class Found(private val what: SemanticsMatcher) {
        fun shows(): Boolean = look { it.isNotEmpty() }

        fun says(text: String): Boolean = look { l -> l.any { hasText(text, substring = true).matches(it) } }

        /** A finger on the middle of it, once it's there and has stopped moving. */
        fun tap() {
            var at: Offset? = null
            compose.waitUntil(10_000) {
                val before = at
                at = look { l -> l.singleOrNull()?.let(::middle) }
                (at != null && at == before).also { if (!it) Thread.sleep(80) }
            }
            val p = at!!
            val down = SystemClock.uptimeMillis()
            touch(MotionEvent.ACTION_DOWN, down, p)
            Thread.sleep(50)
            touch(MotionEvent.ACTION_UP, down, p)
            compose.waitForIdle()
        }

        /** Scrolls the list it's in until all of it is in view. */
        fun scrollTo() {
            compose.waitUntil(10_000) { shows() }
            look { l ->
                val n = l.single()
                val list = generateSequence(n.parent) { it.parent }.first { SemanticsActions.ScrollBy in it.config }
                val top = n.positionInRoot.y
                val bottom = top + n.size.height
                val view = list.boundsInRoot
                val by = if (bottom > view.bottom) bottom - view.bottom else if (top < view.top) top - view.top else 0f
                if (by != 0f) list.config.getOrNull(SemanticsActions.ScrollBy)?.action?.invoke(0f, by)
            }
            compose.waitForIdle()
        }

        private fun <T> look(read: (List<SemanticsNode>) -> T): T {
            // Every window there is (a dialog is one of its own); nothing about what's in them is read yet.
            val windows = LinkedHashSet<ViewRootForTest>()
            compose.onAllNodes(SemanticsMatcher("windows") { n -> (n.root as? ViewRootForTest)?.let(windows::add); false }).fetchSemanticsNodes()
            return compose.runOnUiThread {
                read(windows.filter { it.view.isAttachedToWindow }.flatMap { it.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true) }.filter(what::matches))
            }
        }
    }

    private fun middle(n: SemanticsNode): Offset {
        val at = IntArray(2)
        (n.root as ViewRootForTest).view.getLocationOnScreen(at)
        val c = n.boundsInRoot.center
        return Offset(at[0] + c.x, at[1] + c.y)
    }

    private fun touch(action: Int, down: Long, at: Offset) {
        val e = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, at.x, at.y, 0)
        e.source = InputDevice.SOURCE_TOUCHSCREEN
        check(instrumentation.uiAutomation.injectInputEvent(e, true)) { "the touch at $at wasn't taken" }
        e.recycle()
    }
}
