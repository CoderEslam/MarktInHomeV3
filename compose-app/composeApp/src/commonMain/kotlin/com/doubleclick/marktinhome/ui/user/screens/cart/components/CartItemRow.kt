package com.doubleclick.marktinhome.ui.user.screens.cart.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.doubleclick.domain.model.cart.CartItem
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.cart_item_color
import com.doubleclick.marktinhome.generated.resources.cart_item_size
import com.doubleclick.marktinhome.generated.resources.decrease_quantity
import com.doubleclick.marktinhome.generated.resources.increase_quantity
import com.doubleclick.marktinhome.generated.resources.remove_item
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.RemoteImage
import com.doubleclick.marktinhome.ui.components.formatPrice
import org.jetbrains.compose.resources.stringResource

private const val MAX_QUANTITY = 99

/**
 * One line of the cart: image, name, color/size, a quantity stepper and a remove button.
 * [enabled] is false for the skeleton stand-ins (never clickable); [busy] disables just this row's
 * controls while its change is in flight.
 */
@Composable
fun CartItemRow(
    item: CartItem,
    enabled: Boolean,
    busy: Boolean,
    onOpen: () -> Unit,
    onIncrease: () -> Unit,
    onDecrease: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val controlsEnabled = enabled && !busy
    val name = item.product.name
    val removeDescription = stringResource(Res.string.remove_item, name)
    val increaseDescription = stringResource(Res.string.increase_quantity)
    val decreaseDescription = stringResource(Res.string.decrease_quantity)
    Card(modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(Dimens.spaceMd),
            horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
        ) {
            // The image is decorative: the product name is right next to it.
            RemoteImage(
                item.product.imageUrl,
                Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(Dimens.spaceSm))
                    .clickable(enabled = enabled, role = Role.Button, onClick = onOpen)
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs)) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        name,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = enabled, role = Role.Button, onClick = onOpen)
                    )
                    IconButton(onClick = onRemove, enabled = controlsEnabled, modifier = Modifier.size(32.dp)) {
                        Icon(AppIcons.Delete, contentDescription = removeDescription, modifier = Modifier.size(18.dp))
                    }
                }
                item.color?.let {
                    Text(
                        stringResource(Res.string.cart_item_color, it),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item.size?.let {
                    Text(
                        stringResource(Res.string.cart_item_size, it),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onDecrease,
                            enabled = controlsEnabled && item.quantity > 1,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(AppIcons.Decrease, contentDescription = decreaseDescription, modifier = Modifier.size(18.dp))
                        }
                        Text(
                            item.quantity.toString(),
                            style = MaterialTheme.typography.titleSmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(32.dp)
                        )
                        IconButton(
                            onClick = onIncrease,
                            enabled = controlsEnabled && item.quantity < MAX_QUANTITY,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(AppIcons.Add, contentDescription = increaseDescription, modifier = Modifier.size(18.dp))
                        }
                    }
                    Text(
                        formatPrice(item.lineTotal),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
