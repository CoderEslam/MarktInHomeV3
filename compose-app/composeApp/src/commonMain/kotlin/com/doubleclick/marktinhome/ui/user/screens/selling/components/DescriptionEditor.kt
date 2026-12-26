package com.doubleclick.marktinhome.ui.user.screens.selling.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.product_description_hint
import com.doubleclick.marktinhome.generated.resources.product_description_label
import com.doubleclick.marktinhome.generated.resources.rich_bold
import com.doubleclick.marktinhome.generated.resources.rich_bullet_list
import com.doubleclick.marktinhome.generated.resources.rich_italic
import com.doubleclick.marktinhome.generated.resources.rich_numbered_list
import com.doubleclick.marktinhome.generated.resources.rich_strikethrough
import com.doubleclick.marktinhome.generated.resources.rich_underline
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.ui.BasicRichTextEditor
import org.jetbrains.compose.resources.stringResource

/**
 * The formatted description: richeditor's [RichTextState] with bold, italic, underline,
 * strikethrough, bulleted and numbered lists (what the backend keeps and the product page shows).
 * It starts from [html] (the ViewModel's, so it survives rotation) and hands every change to
 * [onChange] as HTML, "" when empty. While the text is as it was opened ([originalHtml]) it hands
 * back [originalHtml] itself, so an untouched description is never a draft.
 */
@Composable
fun DescriptionEditor(
    html: String,
    originalHtml: String,
    enabled: Boolean,
    error: String?,
    onChange: (String) -> Unit
) {
    // The ViewModel holds the text: a fresh state is filled from it each time the editor appears.
    val rich = remember { RichTextState() }
    val currentOnChange = rememberUpdatedState(onChange)
    LaunchedEffect(rich) {
        // richeditor writes HTML its own way: what the original looks like once loaded is the baseline.
        val baseline = rich.setHtml(originalHtml).toDescriptionHtml()
        rich.setHtml(html)
        snapshotFlow { rich.annotatedString }.collect {
            val now = rich.toDescriptionHtml()
            currentOnChange.value(if (now == baseline) originalHtml else now)
        }
    }
    val style = rich.currentSpanStyle
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs)) {
        Text(stringResource(Res.string.product_description_label), style = MaterialTheme.typography.titleSmall)
        Row {
            ToolbarButton(AppIcons.Bold, stringResource(Res.string.rich_bold), style.fontWeight == FontWeight.Bold, enabled) {
                rich.toggleSpanStyle(SpanStyle(fontWeight = FontWeight.Bold))
            }
            ToolbarButton(AppIcons.Italic, stringResource(Res.string.rich_italic), style.fontStyle == FontStyle.Italic, enabled) {
                rich.toggleSpanStyle(SpanStyle(fontStyle = FontStyle.Italic))
            }
            ToolbarButton(
                AppIcons.Underline,
                stringResource(Res.string.rich_underline),
                style.textDecoration?.contains(TextDecoration.Underline) == true,
                enabled
            ) {
                rich.toggleSpanStyle(SpanStyle(textDecoration = TextDecoration.Underline))
            }
            StrikethroughButton(
                stringResource(Res.string.rich_strikethrough),
                style.textDecoration?.contains(TextDecoration.LineThrough) == true,
                enabled
            ) {
                rich.toggleSpanStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
            }
            ToolbarButton(AppIcons.BulletList, stringResource(Res.string.rich_bullet_list), rich.isUnorderedList, enabled) {
                rich.toggleUnorderedList()
            }
            ToolbarButton(AppIcons.NumberedList, stringResource(Res.string.rich_numbered_list), rich.isOrderedList, enabled) {
                rich.toggleOrderedList()
            }
        }
        val outline = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 140.dp)
                .border(1.dp, outline, RoundedCornerShape(4.dp))
                .padding(Dimens.spaceMd)
        ) {
            if (rich.annotatedString.text.isEmpty()) {
                Text(
                    stringResource(Res.string.product_description_hint),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            BasicRichTextEditor(
                state = rich,
                enabled = enabled,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (error != null) {
            Text(error.getErrorMessage(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

/** The description as it is saved: "" when empty, otherwise richeditor's HTML. */
internal fun RichTextState.toDescriptionHtml(): String =
    if (annotatedString.text.isBlank()) "" else toHtml()

@Composable
private fun ToolbarButton(icon: ImageVector, description: String, active: Boolean, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(icon, contentDescription = description, tint = if (active) MaterialTheme.colorScheme.primary else Color.Unspecified)
    }
}

/** Feather has no strikethrough icon: a struck-through "S" stands in, read out by its description. */
@Composable
private fun StrikethroughButton(description: String, active: Boolean, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.semantics { contentDescription = description }) {
        Text(
            "S",
            style = MaterialTheme.typography.titleMedium.copy(textDecoration = TextDecoration.LineThrough),
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clearAndSetSemantics {}
        )
    }
}
