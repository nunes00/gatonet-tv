package app.gatonet.tv.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.gatonet.tv.ui.components.mouseInput
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class MouseInputTest {
    private class Log {
        val clicks = mutableListOf<Offset>()
        var secondary = 0
        var doubles = 0
        val wheel = mutableListOf<Int>()
    }

    private fun withSurface(test: androidx.compose.ui.test.ComposeUiTest.(Log) -> Unit) = runComposeUiTest {
        val log = Log()
        setContent {
            Box(
                Modifier.size(200.dp).testTag("surface").mouseInput(
                    onClick = { log.clicks += it },
                    onSecondaryClick = { log.secondary++ },
                    onDoubleClick = { log.doubles++ },
                    onWheel = { log.wheel += it },
                ),
            )
        }
        test(log)
    }

    @Test
    fun clickReportsItsPosition() = withSurface { log ->
        onNodeWithTag("surface").performMouseInput { click(Offset(10f, 30f)) }
        waitForIdle()
        assertEquals(listOf(Offset(10f, 30f)), log.clicks)
        assertEquals(0, log.doubles)
    }

    @Test
    fun doubleClickIsTwoClicksThenADouble() = withSurface { log ->
        onNodeWithTag("surface").performMouseInput { doubleClick() }
        waitForIdle()
        assertEquals(2, log.clicks.size)
        assertEquals(1, log.doubles)
    }

    @Test
    fun rightClickIsSecondary() = withSurface { log ->
        onNodeWithTag("surface").performMouseInput { rightClick() }
        waitForIdle()
        assertEquals(1, log.secondary)
        assertEquals(0, log.clicks.size)
    }

    @Test
    fun wheelReportsWholeNotches() = withSurface { log ->
        onNodeWithTag("surface").performMouseInput {
            scroll(1f)
            scroll(-2f)
            scroll(0.5f) // half a notch: kept for the next one
            scroll(0.5f)
        }
        waitForIdle()
        assertEquals(listOf(1, -2, 1), log.wheel)
    }
}
