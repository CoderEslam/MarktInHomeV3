package com.doubleclick.marktinhome.selling

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.doubleclick.marktinhome.ui.user.screens.selling.components.toDescriptionHtml
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.Test
import kotlin.test.assertTrue

/** What the backend keeps of a description: these tags, without attributes. */
private val ALLOWED_TAGS = setOf("p", "br", "b", "strong", "i", "em", "u", "s", "ul", "ol", "li")

private val TAG = Regex("""<\s*(/?)\s*([a-zA-Z0-9]+)([^>]*?)(/?)\s*>""")

/** Every tag of [html] as (name, attributes). */
private fun tags(html: String) = TAG.findAll(html).map { it.groupValues[2].lowercase() to it.groupValues[3].trim() }.toList()

/** The tags open around [text] in [html] (a plain stack walk; enough for richeditor's output). */
private fun tagsAround(html: String, text: String): Set<String> {
    val open = ArrayDeque<String>()
    var index = 0
    for (match in TAG.findAll(html)) {
        val run = html.substring(index, match.range.first)
        if (text in run) return open.toSet()
        val name = match.groupValues[2].lowercase()
        when {
            match.groupValues[1] == "/" -> open.lastIndexOf(name).takeIf { it >= 0 }?.let { open.removeAt(it) }
            match.groupValues[4] == "/" || name == "br" -> Unit
            else -> open.addLast(name)
        }
        index = match.range.last + 1
    }
    return if (text in html.substring(index)) open.toSet() else error("\"$text\" is not in $html")
}

class DescriptionHtmlTest {

    /** Review item 5: combined styles from the toolbar must reach the backend as allowlisted tags. */
    @Test
    fun combinedStylesSaveAsAllowedTags() {
        val rich = RichTextState()
        rich.setHtml("<p>bolditalic plain understrike</p>")
        // What the toolbar does: select, then toggle each style.
        rich.selection = TextRange(0, 10)
        rich.toggleSpanStyle(SpanStyle(fontWeight = FontWeight.Bold))
        rich.toggleSpanStyle(SpanStyle(fontStyle = FontStyle.Italic))
        rich.selection = TextRange(17, 28)
        rich.toggleSpanStyle(SpanStyle(textDecoration = TextDecoration.Underline))
        rich.toggleSpanStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))

        println("richeditor toHtml(): ${rich.toHtml()}")
        val saved = rich.toDescriptionHtml()
        println("saved description: $saved")

        tags(saved).forEach { (name, attributes) ->
            assertTrue(name in ALLOWED_TAGS, "<$name> is not kept by the backend: $saved")
            assertTrue(attributes.isEmpty(), "<$name $attributes> has attributes: $saved")
        }
        val boldItalic = tagsAround(saved, "bolditalic")
        assertTrue("b" in boldItalic || "strong" in boldItalic, "bold was lost: $saved")
        assertTrue("i" in boldItalic || "em" in boldItalic, "italic was lost: $saved")
        val underStrike = tagsAround(saved, "understrike")
        assertTrue("u" in underStrike, "underline was lost: $saved")
        assertTrue("s" in underStrike, "strikethrough was lost: $saved")
        val plain = tagsAround(saved, "plain")
        assertTrue(plain.none { it in setOf("b", "strong", "i", "em", "u", "s") }, "plain text got a style: $saved")
    }
}
