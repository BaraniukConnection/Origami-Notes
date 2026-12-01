package com.origaminotes.core.logic

import com.origaminotes.core.model.DrawLayer
import com.origaminotes.core.model.DrawOp
import com.origaminotes.core.model.DrawShape
import com.origaminotes.core.model.Drawing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DrawingTest {

    @Test fun `a drawing round trips through its JSON`() {
        val drawing = Drawing(
            1080, 2000,
            listOf(
                DrawLayer(id = "a", name = "Layer 1", ops = listOf(
                    DrawOp.Stroke(0xFF112233.toInt(), 12f, 0.5f, erase = false, points = listOf(1f, 2.5f, 3f, 4f)),
                    DrawOp.Stroke(0, 30f, 1f, erase = true, points = listOf(5f, 6f)),
                    DrawOp.Shape(DrawShape.ELLIPSE, -1, 4f, 1f, 10f, 20f, 30f, 40f),
                    DrawOp.Fill(7, 8, 0xFF00FF00.toInt(), 1f)
                )),
                DrawLayer(id = "b", name = "Sky", visible = false, opacity = 0.4f)
            )
        )
        assertEquals(drawing, DrawingCodec.decode(DrawingCodec.encode(drawing)))
    }

    @Test fun `note blocks are not a drawing`() {
        assertNull(DrawingCodec.decode("""{"v":1,"blocks":[]}"""))
        assertNull(DrawingCodec.decode(null))
    }

    @Test fun `a fill stops at the line and fills what it encloses`() {
        val w = 5; val h = 5; val white = -1; val black = 0xFF000000.toInt(); val red = 0xFFFF0000.toInt()
        // A box drawn in black from (1,1) to (3,3); only (2,2) is inside it.
        val px = IntArray(w * h) { white }
        for (i in 1..3) { px[1 * w + i] = black; px[3 * w + i] = black; px[i * w + 1] = black; px[i * w + 3] = black }
        FloodFill.fill(px, w, h, 2, 2, red)
        assertEquals(red, px[2 * w + 2])
        assertEquals(white, px[0])
        FloodFill.fill(px, w, h, 0, 0, red)
        assertEquals(red, px[4 * w + 4])
        assertEquals(black, px[1 * w + 1])
    }
}
