package com.origaminotes.core.logic

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class BoardViewTest {

    @Test fun `an empty board goes home`() {
        assertArrayEquals(BoardView.HOME, BoardView.fit(null, 1000f, 2000f, 2f, 100f), 0f)
    }

    @Test fun `a small board is centred at 100 percent, not blown up`() {
        // 100 × 50 canvas units at density 2 = 200 × 100 px, in a 1000 × 2000 view.
        val (panX, panY, zoom) = BoardView.fit(floatArrayOf(0f, 0f, 100f, 50f), 1000f, 2000f, 2f, 100f).toList()
        assertEquals(1f, zoom, 0f)
        assertEquals(400f, panX, 0.01f) // 500 − 50·2
        assertEquals(950f, panY, 0.01f) // 1000 − 25·2
    }

    @Test fun `a wide board zooms out to fit between the insets`() {
        // 2000 units wide at density 1, 1000 − 2·100 = 800 px of room → 0.4.
        val (panX, _, zoom) = BoardView.fit(floatArrayOf(-1000f, 0f, 1000f, 100f), 1000f, 2000f, 1f, 100f).toList()
        assertEquals(0.4f, zoom, 0.0001f)
        assertEquals(500f, panX, 0.01f) // the board's middle (x = 0) in the view's middle
    }

    @Test fun `a huge board stops at the smallest zoom`() {
        val (_, _, zoom) = BoardView.fit(floatArrayOf(0f, 0f, 100_000f, 10f), 1000f, 2000f, 1f, 100f).toList()
        assertEquals(BoardView.MIN_ZOOM, zoom, 0f)
    }
}
