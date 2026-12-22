package com.skarif.kairos.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Dropping a dragged queue row: the rows are already in place, so nothing may jump when the new order lands. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QueueDropTest {
    @get:Rule val compose = createComposeRule()

    private val drag = QueueDrag()
    private lateinit var scope: CoroutineScope
    private var order by mutableStateOf(listOf("a", "b", "c", "d"))

    @Before fun show() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            scope = rememberCoroutineScope()
            LazyColumn(Modifier.height(400.dp)) {
                items(order, key = { it }) { k ->
                    Box(Modifier.then(queueRowMotion(drag)).fillMaxWidth().height(50.dp).testTag(k))
                }
            }
        }
        frames(5)
    }

    private fun frames(n: Int) = repeat(n) { compose.mainClock.advanceTimeByFrame() }
    private fun top(k: String) = with(compose.density) {
        compose.onNodeWithTag(k).fetchSemanticsNode().positionInRoot.y.toDp().value
    }

    private fun dragThenDrop(new: List<String>) {
        compose.runOnUiThread { drag.key = new.first() }
        frames(5)
        compose.runOnUiThread { order = new; scope.launch { drag.land() } }
    }

    @Test fun droppedRowsStayInPlaceOnEveryFrame() {
        dragThenDrop(listOf("c", "a", "b", "d"))
        frames(1)
        repeat(30) { f ->
            listOf("c", "a", "b", "d").forEachIndexed { i, k -> assertEquals("$k, frame $f", i * 50f, top(k), 0.5f) }
            frames(1)
        }
    }

    @Test fun laterChangesStillSlide() {
        dragThenDrop(listOf("c", "a", "b", "d"))
        frames(10)
        compose.runOnUiThread { order = listOf("a", "b", "d") }
        val path = List(40) { frames(1); top("a") }
        assertTrue("a should slide up, not jump: $path", path.any { it > 1f && it < 49f })
        frames(120)
        assertEquals(0f, top("a"), 0.5f)
    }
}
