package com.origaminotes.app

import androidx.compose.ui.text.TextRange
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mohamedrejeb.richeditor.model.RichTextState
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * After Enter the caret must sit on the new row. The device trace shows it sliding back one
 * position, onto the end of the previous row, a fraction of a second later.
 */
@RunWith(AndroidJUnit4::class)
class ParagraphCaretTest {

    @Test fun caret_lands_after_the_new_paragraph() {
        val s = RichTextState()
        s.setText("Пі")
        s.selection = TextRange(2)
        s.addTextAfterSelection("\n")
        assertEquals("Пі\n", s.toText())
        assertEquals(3, s.selection.start)
    }

    @Test fun caret_lands_after_a_paragraph_added_mid_text() {
        val s = RichTextState()
        s.setText("one two")
        s.selection = TextRange(3)
        s.addTextAfterSelection("\n")
        assertEquals("one\n two", s.toText())
        assertEquals(4, s.selection.start)
    }

    @Test fun typing_after_enter_goes_to_the_new_row() {
        val s = RichTextState()
        s.setText("немає")
        s.selection = TextRange(5)
        s.addTextAfterSelection("\n")
        s.addTextAfterSelection("коментарів")
        assertEquals("немає\nкоментарів", s.toText())
    }
}
