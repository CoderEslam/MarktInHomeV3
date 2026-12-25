package com.doubleclick.marktinhome.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.doubleclick.domain.model.catalog.ProductSummary
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.discount_badge
import com.doubleclick.marktinhome.theme.Dimens
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

// The image is decorative (contentDescription null): the product name is right under it.

/** A product tile; the caller sets its width (a fixed width in a row, the cell in a grid). */
@Composable
fun ProductCard(
    product: ProductSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** False for the skeleton stand-ins: they must never be tappable. */
    enabled: Boolean = true
) {
    Card(modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)) {
        Box {
            RemoteImage(product.imageUrl, Modifier.fillMaxWidth().height(130.dp))
            if (product.discount > 0) {
                Text(
                    stringResource(Res.string.discount_badge, product.discount.roundToInt()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onError,
                    modifier = Modifier
                        .padding(Dimens.spaceSm)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.error)
                        .padding(horizontal = Dimens.spaceSm, vertical = 2.dp)
                )
            }
        }
        Column(Modifier.padding(Dimens.spaceSm)) {
            Text(product.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(formatPrice(product.price), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            if (product.lastPrice > product.price) {
                Text(
                    formatPrice(product.lastPrice),
                    style = MaterialTheme.typography.bodySmall,
                    textDecoration = TextDecoration.LineThrough,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** 12.5 -> "12.50"; no locale or currency handling yet. */
fun formatPrice(value: Double): String {
    val cents = kotlin.math.round(value * 100).toLong()
    return "${cents / 100}.${(cents % 100).toString().padStart(2, '0')}"
}
