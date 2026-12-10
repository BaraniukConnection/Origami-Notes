package com.origaminotes.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class DarkStyleTest {
    @Test fun `a stored name reads back as its style`() {
        DarkStyle.entries.forEach { assertEquals(it, DarkStyle.fromName(it.name)) }
    }

    @Test fun `an unknown or absent stored name is the green dark`() {
        assertEquals(DarkStyle.GREEN, DarkStyle.fromName("OLED"))
        assertEquals(DarkStyle.GREEN, DarkStyle.fromName(null))
    }
}
