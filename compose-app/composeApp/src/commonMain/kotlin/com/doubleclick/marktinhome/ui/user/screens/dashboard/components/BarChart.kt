package com.doubleclick.marktinhome.ui.user.screens.dashboard.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The least a bar's slot is wide: a bar is a touch target. */
private val MinSlot = 48.dp
private val ChartHeight = 160.dp

/** A bar never vanishes: even a 0 keeps this much of the chart (also what an all-zero chart draws). */
private const val FlatFraction = 0.02f

/**
 * Each value as a fraction (0..1) of the chart height. The tallest bar fills it; with every value
 * 0 (or negative) there is nothing to divide by, so all bars are flat.
 */
fun barFractions(values: List<Float>): List<Float> {
    val max = values.maxOrNull() ?: return emptyList()
    if (max <= 0f) return values.map { FlatFraction }
    return values.map { (it.coerceAtLeast(0f) / max).coerceIn(FlatFraction, 1f) }
}

/**
 * The sideways scroll (px) that centres bar [index] of [count] slots of [slotPx] in a viewport of
 * [viewportPx], never scrolling past either end (0 when everything fits).
 */
fun barScrollOffset(index: Int, count: Int, slotPx: Int, viewportPx: Int): Int {
    val maxScroll = (count * slotPx - viewportPx).coerceAtLeast(0)
    return (index * slotPx + slotPx / 2 - viewportPx / 2).coerceIn(0, maxScroll)
}

/**
 * The day bar the day chart opens on: the latest day with sales, else [today] (the day of the
 * month when the chart shows the current month, null otherwise), else none (the chart's start).
 */
fun dayFocus(days: List<Float>, today: Int?): Int? {
    val lastWithSales = days.indexOfLast { it > 0f }
    if (lastWithSales >= 0) return lastWithSales
    return today?.minus(1)?.takeIf { it in days.indices }
}

/**
 * A bar chart drawn with Canvas: one bar per value, a [labels] entry under each, [selected] bar
 * highlighted. A slot is at least 48dp wide (the chart scrolls sideways when that does not fit,
 * and opens scrolled so bar [focus] is in view), and each one reads [descriptions] (for example
 * "March: 12 orders") to a screen reader. With [onSelect] null the bars are not buttons (nothing
 * to pick), only read out.
 */
@Composable
fun BarChart(
    values: List<Float>,
    labels: List<String>,
    selected: Int?,
    onSelect: ((Int) -> Unit)?,
    modifier: Modifier = Modifier,
    descriptions: List<String> = labels,
    focus: Int? = selected
) {
    val fractions = barFractions(values)
    val barColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    val selectedColor = MaterialTheme.colorScheme.primary
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val slot: Dp = if (values.isEmpty()) MinSlot else maxOf(MinSlot, maxWidth / values.size)
        val scroll = rememberScrollState()
        val density = LocalDensity.current
        val viewportPx = with(density) { maxWidth.roundToPx() }
        val slotPx = with(density) { slot.roundToPx() }
        // Opens on the focused bar, and moves to it again when the focus or the data changes
        // (another month picked, a new year loaded); scrolling by hand in between is left alone.
        LaunchedEffect(focus, values.size, slotPx, viewportPx) {
            if (focus != null && focus in values.indices) {
                scroll.scrollTo(barScrollOffset(focus, values.size, slotPx, viewportPx))
            }
        }
        Row(Modifier.horizontalScroll(scroll)) {
            fractions.forEachIndexed { index, fraction ->
                val isSelected = index == selected
                Column(
                    Modifier
                        .width(slot)
                        .then(if (onSelect != null) Modifier.clickable(role = Role.Button) { onSelect(index) } else Modifier)
                        .clearAndSetSemantics {
                            contentDescription = descriptions.getOrElse(index) { labels.getOrElse(index) { "" } }
                            if (onSelect != null) {
                                role = Role.Button
                                this.selected = isSelected
                            }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Canvas(Modifier.fillMaxWidth().height(ChartHeight).padding(horizontal = 6.dp)) {
                        val barHeight = size.height * fraction
                        drawRoundRect(
                            color = if (isSelected) selectedColor else barColor,
                            topLeft = Offset(0f, size.height - barHeight),
                            size = Size(size.width, barHeight),
                            cornerRadius = CornerRadius(4.dp.toPx())
                        )
                    }
                    Text(
                        labels.getOrElse(index) { "" },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = if (isSelected) selectedColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        }
    }
}
