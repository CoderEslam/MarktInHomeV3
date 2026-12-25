package com.doubleclick.marktinhome.ui.user.screens.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.doubleclick.domain.model.catalog.ParentCategory
import com.doubleclick.domain.model.catalog.ProductSummary
import com.doubleclick.domain.model.catalog.Trademark
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.see_all
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.RemoteImage
import org.jetbrains.compose.resources.stringResource

// Category, brand and product images are decorative (contentDescription null): the name is shown
// right under or beside them, so a screen reader would only repeat it. Ads use their text.

/** Title with an optional "See all" action. */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, onSeeAll: (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = Dimens.screenPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (onSeeAll != null) {
            TextButton(onClick = onSeeAll) { Text(stringResource(Res.string.see_all)) }
        }
    }
}

@Composable
fun CategoryRow(categories: List<ParentCategory>, onCategory: (Long) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(
        modifier,
        contentPadding = PaddingValues(horizontal = Dimens.screenPadding),
        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
    ) {
        items(categories, key = { it.id }) { category ->
            Column(
                Modifier.width(72.dp).clickable(role = Role.Button) { onCategory(category.id) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                RemoteImage(category.imageUrl, Modifier.size(64.dp).clip(CircleShape))
                Text(
                    category.name,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = Dimens.spaceXs)
                )
            }
        }
    }
}

@Composable
fun TrademarkRow(trademarks: List<Trademark>, onTrademark: (Long) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(
        modifier,
        contentPadding = PaddingValues(horizontal = Dimens.screenPadding),
        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
    ) {
        items(trademarks, key = { it.id }) { trademark ->
            Column(
                Modifier.width(72.dp).clickable(role = Role.Button) { onTrademark(trademark.id) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                RemoteImage(
                    trademark.imageUrl,
                    Modifier.size(64.dp).clip(RoundedCornerShape(Dimens.cornerRadius)),
                    contentScale = ContentScale.Crop
                )
                Text(
                    trademark.name,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = Dimens.spaceXs)
                )
            }
        }
    }
}

@Composable
fun RecentSearchRow(searches: List<String>, onSearch: (String) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(
        modifier,
        contentPadding = PaddingValues(horizontal = Dimens.screenPadding),
        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)
    ) {
        items(searches) { search ->
            AssistChip(onClick = { onSearch(search) }, label = { Text(search) })
        }
    }
}

@Composable
fun ProductRow(products: List<ProductSummary>, onProduct: (Long) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(
        modifier,
        contentPadding = PaddingValues(horizontal = Dimens.screenPadding),
        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
    ) {
        items(products, key = { it.id }) { product -> ProductCard(product, onClick = { onProduct(product.id) }) }
    }
}

@Composable
fun ProductCard(product: ProductSummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(modifier.width(150.dp).clickable(role = Role.Button, onClick = onClick)) {
        Box {
            RemoteImage(product.imageUrl, Modifier.fillMaxWidth().height(130.dp))
            if (product.discount > 0) {
                Text(
                    "-${product.discount.toInt()}%",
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
