package cz.tenerife.guide.core.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationBackHistoryTest {

    @Test
    fun walksBackThroughRealTabHistoryAndNeverPopsPastRoot() {
        val history = NavigationBackHistory<String>("board")
        assertEquals("board", history.current)
        assertFalse(history.canGoBack)

        history.push("planner")
        history.push("lines")
        history.push("lines") // duplicate consecutive push ignored
        history.push("treks")

        assertEquals(4, history.size)
        assertTrue(history.canGoBack)

        assertEquals("lines", history.popBack())
        assertEquals("planner", history.popBack())
        assertEquals("board", history.popBack())
        assertFalse(history.canGoBack)

        // At root, popBack() returns null instead of exiting or throwing
        assertNull(history.popBack())
        assertEquals("board", history.current)
    }
}
