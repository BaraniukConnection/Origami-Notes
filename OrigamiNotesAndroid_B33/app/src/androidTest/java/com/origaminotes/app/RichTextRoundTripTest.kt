package com.origaminotes.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mohamedrejeb.richeditor.model.RichTextState
import com.origaminotes.core.logic.HtmlEntities
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Note bodies are stored as the HTML this library emits, so every save/reload is a round trip.
 * If it is not lossless, typing is quietly destructive.
 */
@RunWith(AndroidJUnit4::class)
class RichTextRoundTripTest {

    /** The path a note actually takes: edit -> toHtml -> store -> setHtml. */
    private fun roundTrip(text: String): String {
        val html = HtmlEntities.decodeCharacters(RichTextState().setText(text).toHtml())
        return RichTextState().setHtml(html).toText()
    }

    /** Without the decode step, to keep the underlying library bug documented. */
    private fun roundTripRaw(text: String): String =
        RichTextState().setHtml(RichTextState().setText(text).toHtml()).toText()

    @Test fun raw_library_round_trip_still_drops_cyrillic_spaces() {
        assertEquals("РезюменаАІтренінг", roundTripRaw("Резюме на АІ тренінг"))
    }

    @Test fun structural_entities_are_not_decoded() {
        val html = HtmlEntities.decodeCharacters("<p>a &amp; b &lt;tag&gt; \u0420</p>")
        assertEquals("<p>a &amp; b &lt;tag&gt; \u0420</p>", html)
    }

    @Test fun latin_survives() {
        val s = "check repos for ai optimize"
        assertEquals(s, roundTrip(s))
    }

    @Test fun cyrillic_survives() {
        val s = "Резюме на АІ тренінг"
        assertEquals(s, roundTrip(s))
    }

    @Test fun mixed_scripts_survive() {
        val s = "Резюме на AI training 2026"
        assertEquals(s, roundTrip(s))
    }

    @Test fun punctuation_and_spaces_survive() {
        val s = "Купити: хліб, молоко / сир"
        assertEquals(s, roundTrip(s))
    }

    /** What the toolbar produces — the mirror is rebuilt from this on every save. */
    @Test fun cyrillic_with_formatting_survives() {
        val html = "<p><b>Резюме</b> на <i>АІ</i> тренінг</p>"
        assertEquals("Резюме на АІ тренінг", RichTextState().setHtml(html).toText())
    }
}

/**
 * What an IME does when you accept a suggestion: select the typed word and replace it.
 * Reported symptom is the caret jumping to the next row, so the paragraph boundary is suspect.
 */
@RunWith(AndroidJUnit4::class)
class ImeSuggestionTest {

    @Test fun replacing_a_word_mid_paragraph_keeps_the_text() {
        val s = RichTextState()
        s.setHtml("<p>hello wrld</p>")
        s.selection = androidx.compose.ui.text.TextRange(6, 10)
        s.replaceSelectedText("world")
        assertEquals("hello world", s.toText())
    }

    @Test fun replacing_the_last_word_keeps_the_paragraph() {
        val s = RichTextState()
        s.setHtml("<p>first line</p><p>second lien</p>")
        val text = s.toText()
        val start = text.lastIndexOf("lien")
        s.selection = androidx.compose.ui.text.TextRange(start, start + 4)
        s.replaceSelectedText("line")
        assertEquals("first line\nsecond line", s.toText())
    }

    @Test fun replacing_a_word_at_paragraph_end_does_not_merge_rows() {
        val s = RichTextState()
        s.setHtml("<p>one two</p><p>three</p>")
        val start = s.toText().indexOf("two")
        s.selection = androidx.compose.ui.text.TextRange(start, start + 3)
        s.replaceSelectedText("2")
        assertEquals("one 2\nthree", s.toText())
    }
}
