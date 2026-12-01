package com.origaminotes.core.logic

/**
 * A bucket fill over raw ARGB pixels: every pixel connected to the seed (4 neighbours) that is
 * close enough to the seed's colour turns [color]. Close enough is [tolerance] per channel, so the
 * soft edge of an antialiased line is filled up to rather than leaving a light halo.
 *
 * Scanline: each run of matching pixels in a row is filled at once, and only the rows above and
 * below are looked at for new runs — far fewer steps than a pixel at a time.
 */
object FloodFill {

    fun fill(pixels: IntArray, width: Int, height: Int, x: Int, y: Int, color: Int, tolerance: Int = 48) {
        if (x !in 0 until width || y !in 0 until height) return
        val target = pixels[y * width + x]
        if (target == color) return
        fun matches(i: Int) = pixels[i] != color && close(pixels[i], target, tolerance)

        val stack = ArrayDeque<Long>()
        stack.addLast(pack(x, y))
        while (stack.isNotEmpty()) {
            val p = stack.removeLast()
            val px = (p shr 32).toInt()
            val py = p.toInt()
            val row = py * width
            if (!matches(row + px)) continue
            var left = px
            while (left > 0 && matches(row + left - 1)) left--
            var right = px
            while (right < width - 1 && matches(row + right + 1)) right++
            for (i in left..right) pixels[row + i] = color
            for (ny in intArrayOf(py - 1, py + 1)) {
                if (ny !in 0 until height) continue
                val nrow = ny * width
                var i = left
                while (i <= right) {
                    if (matches(nrow + i)) {
                        stack.addLast(pack(i, ny))
                        // One seed per run: skip to the run's end.
                        while (i <= right && matches(nrow + i)) i++
                    } else i++
                }
            }
        }
    }

    private fun pack(x: Int, y: Int): Long = (x.toLong() shl 32) or (y.toLong() and 0xFFFFFFFFL)

    private fun close(a: Int, b: Int, tolerance: Int): Boolean {
        for (shift in intArrayOf(24, 16, 8, 0)) {
            val d = ((a ushr shift) and 0xFF) - ((b ushr shift) and 0xFF)
            if (d > tolerance || d < -tolerance) return false
        }
        return true
    }
}
