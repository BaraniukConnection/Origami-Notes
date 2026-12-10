package com.mohamedrejeb.richeditor.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bugs fixed in VDS: Typer, driven through the same entry point the text field uses.
 *
 * In these JVM tests `SystemClock.uptimeMillis()` always reads 0, so every caret move counts as
 * "right after an edit" — the time window itself is not exercised here.
 */
class TyperRegressionTest {

    private fun state(html: String) = RichTextState().apply { setHtml(html) }

    private fun RichTextState.moveCaret(to: Int) =
        onTextFieldValueChange(textFieldValue.copy(selection = TextRange(to)))

    private fun RichTextState.select(range: TextRange) =
        onTextFieldValueChange(textFieldValue.copy(selection = range))

    /** Types at the caret the way a keyboard commit arrives: new text, caret after it. */
    private fun RichTextState.type(text: String) {
        val v = textFieldValue
        val at = v.selection.min
        onTextFieldValueChange(
            TextFieldValue(v.text.substring(0, at) + text + v.text.substring(at), TextRange(at + text.length))
        )
    }

    // ── HTML encoder keeps real UTF-8 ───────────────────────────────────────────────────────────

    @Test
    fun cyrillicWithSpaces_roundTrips() {
        val text = "Резюме на АІ тренінг"
        val html = RichTextState().setText(text).toHtml()
        assertEquals("<p>$text</p>", html)
        assertEquals(text, state(html).toText())
        // A second pass changes nothing either.
        assertEquals(html, state(html).toHtml())
    }

    @Test
    fun mixedScriptsAndPunctuation_roundTrip() {
        val text = "Купити: хліб, молоко / сир — AI 2026 ✓"
        assertEquals(text, state(RichTextState().setText(text).toHtml()).toText())
    }

    @Test
    fun markupCharacters_areStillEscaped() {
        val text = "a & b <tag> \"q\""
        val html = RichTextState().setText(text).toHtml()
        assertEquals("<p>a &amp; b &lt;tag&gt; &quot;q&quot;</p>", html)
        assertEquals(text, state(html).toText())
    }

    @Test
    fun spaceBetweenTwoFormattedWords_survives() {
        val html = "<p><b>bold</b> <i>italic</i></p>"
        assertEquals("bold italic", state(html).toText())
    }

    @Test
    fun formattedCyrillic_keepsItsSpaces() {
        val html = "<p><b>Резюме</b> на <i>АІ</i> тренінг</p>"
        assertEquals("Резюме на АІ тренінг", state(state(html).toHtml()).toText())
    }

    // ── Typing after a link that ends a line ────────────────────────────────────────────────────

    @Test
    fun typingAfterLinkThatEndsALine_staysOnThatLine() {
        val s = state("<p>abc <a href=\"https://x.com\">link</a></p><p>def</p>")
        s.moveCaret(8)
        s.type("x")
        s.type("y")
        assertEquals(TextRange(10), s.selection)
        assertEquals(
            "<p>abc <a href=\"https://x.com\" target=\"_blank\">link</a>xy</p><p>def</p>",
            s.toHtml()
        )
    }

    @Test
    fun typingAfterLinkOnLastLine_staysOutsideTheLink() {
        val s = state("<p>abc <a href=\"https://x.com\">link</a></p>")
        s.moveCaret(8)
        s.type("xy")
        assertEquals("<p>abc <a href=\"https://x.com\" target=\"_blank\">link</a>xy</p>", s.toHtml())
    }

    @Test
    fun typingAfterLinkMidLine_joinsTheFollowingText() {
        val s = state("<p>abc <a href=\"https://x.com\">link</a> more</p><p>def</p>")
        s.moveCaret(8)
        s.type("xy")
        assertEquals(
            "<p>abc <a href=\"https://x.com\" target=\"_blank\">link</a>xy more</p><p>def</p>",
            s.toHtml()
        )
    }

    @Test
    fun typingAfterLinkInsideBold_staysBoldButLeavesTheLink() {
        val s = state("<p>abc <b><a href=\"https://x.com\">link</a></b></p><p>def</p>")
        s.moveCaret(8)
        s.type("xy")
        assertEquals(
            "<p>abc <b><a href=\"https://x.com\" target=\"_blank\">link</a>xy</b></p><p>def</p>",
            s.toHtml()
        )
    }

    @Test
    fun typingInsideLink_extendsTheLink() {
        val s = state("<p>abc <a href=\"https://x.com\">link</a></p><p>def</p>")
        s.moveCaret(6)
        s.type("xy")
        assertEquals("<p>abc <a href=\"https://x.com\" target=\"_blank\">lixynk</a></p><p>def</p>", s.toHtml())
    }

    // ── #30: keyboard steps over the paragraph separator after a commit ─────────────────────────

    @Test
    fun imeCommitThatStepsOverLineBreakInSameBatch_keepsCaretOnLineAndTypesTheSpace() {
        val s = state("<p>helo</p><p>World</p>")
        s.moveCaret(4)
        // "helo" -> "hello", and the caret placed one past the separator space.
        s.onTextFieldValueChange(TextFieldValue("hello World", TextRange(6)))
        assertEquals(TextRange(6), s.selection)
        assertEquals("<p>hello </p><p>World</p>", s.toHtml())
    }

    @Test
    fun imeStepOverLineBreakRightAfterCommit_typesTheSpaceAndStaysOnLine() {
        val s = state("<p>helo</p><p>World</p>")
        s.moveCaret(4)
        s.onTextFieldValueChange(TextFieldValue("hello World", TextRange(5)))
        s.onTextFieldValueChange(TextFieldValue("hello World", TextRange(6)))
        assertEquals(TextRange(6), s.selection)
        assertEquals("<p>hello </p><p>World</p>", s.toHtml())
    }

    /** #30 follow-up: after a suggestion at a line end, the next word must not stick to it. */
    @Test
    fun typingAfterSuggestionAtLineEnd_keepsWordsApart() {
        val s = state("<p>helo</p><p>World</p>")
        s.moveCaret(4)
        s.onTextFieldValueChange(TextFieldValue("hello World", TextRange(6)))
        s.type("there")
        assertEquals("hello there\nWorld", s.toText())
        assertEquals(TextRange(11), s.selection)
    }

    @Test
    fun stepOverLineBreakAfterASpace_addsNoSecondSpace() {
        val s = state("<p>hello</p><p>World</p>")
        s.moveCaret(5)
        s.type(" ")
        s.onTextFieldValueChange(TextFieldValue("hello  World", TextRange(7)))
        assertEquals(TextRange(6), s.selection)
        assertEquals("hello \nWorld", s.toText())
    }

    @Test
    fun caretMoveWithinALine_isUntouched() {
        val s = state("<p>hello</p><p>World</p>")
        s.moveCaret(2)
        s.type("x")
        s.moveCaret(4)
        assertEquals(TextRange(4), s.selection)
    }

    // ── #31: highlight applied to a selection shows once the selection goes ────────────────────

    @Test
    fun highlightAppliedToSelection_isVisibleAfterDeselect() {
        val red = Color(0xFFFF0000)
        val s = state("<p>hello world</p>")
        s.select(TextRange(0, 5))
        s.addSpanStyle(SpanStyle(background = red))
        s.moveCaret(8)

        val highlighted = s.annotatedString.spanStyles
            .filter { it.item.background == red }
            .map { TextRange(it.start, it.end) }
        assertTrue("highlight missing: $highlighted", TextRange(0, 5) in highlighted)
        // No transparent override left over from the selection.
        assertTrue(s.annotatedString.spanStyles.none { it.item.background == Color.Transparent })
    }

    // ── Writing feel: selections stay put ──────────────────────────────────────────────────────

    @Test
    fun movingASelectionWithoutHighlights_doesNotRebuildTheText() {
        val s = state("<p>hello <b>bold</b> world</p><p>second line</p>")
        s.select(TextRange(0, 5))
        val built = s.annotatedString
        s.select(TextRange(0, 9))
        s.select(TextRange(2, 14))
        assertTrue("the text was rebuilt while only the selection moved", built === s.annotatedString)
        assertEquals(TextRange(2, 14), s.selection)
    }

    @Test
    fun selectionOverPlainText_addsNoTransparentBackground() {
        val s = state("<p>hello world</p>")
        s.select(TextRange(0, 5))
        s.moveCaret(1)
        s.select(TextRange(0, 11))
        assertTrue(s.annotatedString.spanStyles.none { it.item.background == Color.Transparent })
    }

    @Test
    fun selectionOverAHighlight_stillHidesItWhileSelected() {
        val red = Color(0xFFFF0000)
        val s = state("<p>hello world</p>")
        s.select(TextRange(0, 5))
        s.addSpanStyle(SpanStyle(background = red))
        s.select(TextRange(0, 8))
        assertTrue(s.annotatedString.spanStyles.any { it.item.background == Color.Transparent })
    }

    // ── Link colour per URL ──────────────────────────────────────────────────────────────────────

    @Test
    fun linkColorFor_picksColourByUrl() {
        val note = Color(0xFF00AA00)
        val web = Color(0xFF0000AA)
        val s = state("<p><a href=\"origaminote://5\">note</a> <a href=\"https://x.com\">web</a></p>")
        s.config.linkColorFor = { url -> if (url.startsWith("origaminote://")) note else web }

        fun colourAt(index: Int) = s.annotatedString.spanStyles
            .last { index in it.start until it.end && it.item.color != Color.Unspecified }.item.color
        assertEquals(note, colourAt(1))
        assertEquals(web, colourAt(6))
    }

    // ── Editing a link after it was made (B38) ──────────────────────────────────────────────────

    private val linked = "<p>See <a href=\"https://a.com\">site</a> now</p>"

    @Test
    fun linkAt_findsTheWholeLinkFromAnyOfItsCharacters() {
        val s = state(linked)
        val link = LinkSpan("site", "https://a.com", TextRange(4, 8))
        assertEquals(link, s.linkAt(4))
        assertEquals(link, s.linkAt(7))
        assertEquals(null, s.linkAt(3))
        assertEquals(null, s.linkAt(8))
    }

    @Test
    fun linkAtCaret_seesTheLinkFromEitherSide() {
        val s = state(linked)
        s.moveCaret(4)
        assertEquals("site", s.linkAtCaret?.text)
        s.moveCaret(8)
        assertEquals("site", s.linkAtCaret?.text)
    }

    @Test
    fun replaceLink_newAddressKeepsTheText() {
        val s = state(linked)
        s.replaceLink(s.linkAt(4)!!, "site", "https://b.com")
        assertEquals("See site now", s.toText())
        assertEquals("https://b.com", s.linkAt(5)?.url)
    }

    @Test
    fun replaceLink_newTextReplacesTheLinkOnly() {
        val s = state(linked)
        s.replaceLink(s.linkAt(4)!!, "the page", "https://b.com")
        assertEquals("See the page now", s.toText())
        assertEquals(LinkSpan("the page", "https://b.com", TextRange(4, 12)), s.linkAt(4))
        assertEquals(null, s.linkAt(13))
    }

    @Test
    fun addLink_midTextDoesNotSwallowWhatFollows() {
        val s = state("<p>See now</p>")
        s.moveCaret(4)
        s.addLink("site ", "https://a.com")
        assertEquals("See site now", s.toText())
        assertEquals("site ", s.linkAt(4)?.text)
        assertEquals(null, s.linkAt(9))
    }

    @Test
    fun unlink_keepsTheText() {
        val s = state(linked)
        s.unlink(s.linkAt(4)!!)
        assertEquals("See site now", s.toText())
        assertEquals(null, s.linkAt(5))
        assertTrue(!s.toHtml().contains("<a"))
    }

    @Test
    fun aStaleLinkIsLeftAlone() {
        val s = state(linked)
        val stale = LinkSpan("site", "https://a.com", TextRange(0, 4))
        s.unlink(stale)
        s.replaceLink(stale, "x", "https://x.com")
        assertEquals("See site now", s.toText())
        assertEquals("https://a.com", s.linkAt(4)?.url)
    }
}
