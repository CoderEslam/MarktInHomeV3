package com.doubleclick.marktinhome.ui.user.screens.product

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.data.json
import com.doubleclick.domain.model.catalog.ColorOption
import com.doubleclick.domain.model.catalog.ProductDetail
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.add_to_cart
import com.doubleclick.marktinhome.generated.resources.back
import com.doubleclick.marktinhome.generated.resources.brand_label
import com.doubleclick.marktinhome.generated.resources.cancel
import com.doubleclick.marktinhome.generated.resources.color_label
import com.doubleclick.marktinhome.generated.resources.comments_open
import com.doubleclick.marktinhome.generated.resources.decrease_quantity
import com.doubleclick.marktinhome.generated.resources.description_label
import com.doubleclick.marktinhome.generated.resources.discount_badge
import com.doubleclick.marktinhome.generated.resources.favorite_add
import com.doubleclick.marktinhome.generated.resources.favorite_remove
import com.doubleclick.marktinhome.generated.resources.image_position
import com.doubleclick.marktinhome.generated.resources.increase_quantity
import com.doubleclick.marktinhome.generated.resources.message_seller
import com.doubleclick.marktinhome.generated.resources.product_delete
import com.doubleclick.marktinhome.generated.resources.product_delete_action
import com.doubleclick.marktinhome.generated.resources.product_delete_message
import com.doubleclick.marktinhome.generated.resources.product_delete_title
import com.doubleclick.marktinhome.generated.resources.product_edit_action
import com.doubleclick.marktinhome.generated.resources.quantity_label
import com.doubleclick.marktinhome.generated.resources.rate_stars
import com.doubleclick.marktinhome.generated.resources.no_ratings_yet
import com.doubleclick.marktinhome.generated.resources.ratings_count
import com.doubleclick.marktinhome.generated.resources.rating_summary
import com.doubleclick.marktinhome.generated.resources.share
import com.doubleclick.marktinhome.generated.resources.size_label
import com.doubleclick.marktinhome.generated.resources.sold_by
import com.doubleclick.marktinhome.generated.resources.tap_to_rate
import com.doubleclick.marktinhome.generated.resources.your_rating
import com.doubleclick.marktinhome.shareText
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.PrimaryButton
import com.doubleclick.marktinhome.ui.components.RemoteImage
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.formatPrice
import com.doubleclick.marktinhome.ui.user.openChat
import com.doubleclick.marktinhome.ui.user.openComments
import com.doubleclick.marktinhome.ui.user.openProductEditor
import dev.glint.compose.interaction.pop
import dev.glint.compose.loading.AutoSkeleton
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.core.parameter.parametersOf
import kotlin.math.roundToInt

private val StarColor = Color(0xFFFFB400)

/** The product page. [productId] is the numeric id; the backend accepts legacy ids too. */
class ProductScreen(val productId: Long) : Screen {

    // Its own key per copy (stored, so it survives the saved state): the same screen open in two
    // tabs, or twice in one, must not share its models.
    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<ProductViewModel> { parametersOf(productId.toString()) }
        val state by viewModel.state.collectAsState()
        val product = state.product
        // Deleted (here or elsewhere): "This product is no longer for sale." shows, then the page goes back.
        LaunchedEffect(state.isGone, state.message) {
            if (state.isGone && state.message.isEmpty()) navigator.pop()
        }

        Column(Modifier.fillMaxSize()) {
            val favoriteDescription = stringResource(
                if (product?.isFavorite == true) Res.string.favorite_remove else Res.string.favorite_add
            )
            val shareDescription = stringResource(Res.string.share)
            AppTopBar(
                // The name is the heading in the page; the bar stays empty (as the earlier placeholder).
                title = "",
                onBack = { navigator.pop() },
                actions = {
                    // My own product: Edit and Delete instead of buying it.
                    if (product != null && state.canEdit && !state.isGone) {
                        val editDescription = stringResource(Res.string.product_edit_action)
                        val deleteDescription = stringResource(Res.string.product_delete_action)
                        IconButton(onClick = { navigator.openProductEditor(json().encodeToString(product)) }, enabled = !state.isDeleting) {
                            Icon(AppIcons.Edit, contentDescription = editDescription)
                        }
                        IconButton(onClick = { viewModel.onEvent(ProductEvent.AskDelete) }, enabled = !state.isDeleting) {
                            Icon(AppIcons.Delete, contentDescription = deleteDescription)
                        }
                    }
                    // The pop burst draws outside the heart, so it sits on the button's own modifier,
                    // ahead of the clip IconButton applies to its content.
                    IconButton(
                        onClick = { viewModel.onEvent(ProductEvent.ToggleFavorite) },
                        enabled = product != null,
                        modifier = Modifier.pop(product?.isFavorite == true)
                    ) {
                        Icon(
                            AppIcons.Favorite,
                            contentDescription = favoriteDescription,
                            // Unspecified keeps IconButton's own (dimmed when disabled) content color.
                            tint = if (product?.isFavorite == true) MaterialTheme.colorScheme.error else Color.Unspecified
                        )
                    }
                    IconButton(
                        onClick = { product?.let { shareText(it.shareUrl) } },
                        enabled = product != null && product.shareUrl.isNotEmpty()
                    ) {
                        Icon(AppIcons.Share, contentDescription = shareDescription)
                    }
                }
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.error.isNotEmpty() -> ProductError(
                        message = state.error.getErrorMessage(isError = true),
                        notFound = state.notFound,
                        onBack = { navigator.pop() },
                        onRetry = { viewModel.onEvent(ProductEvent.Retry) }
                    )

                    else -> {
                        // A fresh AutoSkeleton per loading state: Glint draws the skeleton only when
                        // loading is true from the first composition.
                        key(state.isLoading) {
                            AutoSkeleton(loading = state.isLoading) {
                                ProductContent(
                                    product = product ?: ProductDetail.Sample,
                                    state = state,
                                    interactive = !state.isLoading,
                                    onEvent = viewModel::onEvent,
                                    onOpenComments = { navigator.openComments(it) },
                                    canMessageSeller = state.canMessageSeller,
                                    onMessageSeller = { navigator.openChat(it) }
                                )
                            }
                        }
                    }
                }
                MessageSnackbar(
                    message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                    onShown = { viewModel.onEvent(ProductEvent.ClearMessage) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
            if (state.error.isEmpty()) {
                Surface(tonalElevation = 3.dp) {
                    PrimaryButton(
                        text = stringResource(Res.string.add_to_cart),
                        onClick = { viewModel.onEvent(ProductEvent.AddToCart) },
                        enabled = state.canAddToCart,
                        loading = state.isAddingToCart,
                        modifier = Modifier.padding(Dimens.screenPadding)
                    )
                }
            }
        }

        if (state.confirmDelete) {
            AlertDialog(
                onDismissRequest = { viewModel.onEvent(ProductEvent.DismissDelete) },
                title = { Text(stringResource(Res.string.product_delete_title)) },
                text = { Text(stringResource(Res.string.product_delete_message)) },
                confirmButton = {
                    TextButton(onClick = { viewModel.onEvent(ProductEvent.ConfirmDelete) }, enabled = !state.isDeleting) {
                        Text(stringResource(Res.string.product_delete), color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.onEvent(ProductEvent.DismissDelete) }, enabled = !state.isDeleting) {
                        Text(stringResource(Res.string.cancel))
                    }
                }
            )
        }
    }
}

@Composable
private fun ProductError(message: String, notFound: Boolean, onBack: () -> Unit, onRetry: () -> Unit) {
    if (notFound) {
        // Retrying a missing product cannot help: offer Back.
        Column(
            Modifier.fillMaxSize().padding(Dimens.screenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.spaceLg, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = onBack) { Text(stringResource(Res.string.back)) }
        }
    } else {
        ErrorView(message = message, onRetry = onRetry)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductContent(
    product: ProductDetail,
    state: ProductState,
    /** False while the skeleton stand-in is shown: nothing in it may react to taps. */
    interactive: Boolean,
    onEvent: (ProductEvent) -> Unit,
    onOpenComments: (Long) -> Unit,
    canMessageSeller: Boolean,
    onMessageSeller: (Long) -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ImagePager(product)
        Column(Modifier.padding(Dimens.screenPadding), verticalArrangement = Arrangement.spacedBy(Dimens.spaceMd)) {
            Text(product.name, style = MaterialTheme.typography.headlineSmall)
            PriceRow(product)
            RatingRow(product, enabled = interactive && !state.isRating, onRate = { onEvent(ProductEvent.Rate(it)) })
            product.trademark?.takeIf { it.name.isNotEmpty() }?.let {
                Text(stringResource(Res.string.brand_label, it.name), style = MaterialTheme.typography.bodyMedium)
            }
            if (product.seller.name.isNotEmpty()) {
                Text(
                    stringResource(Res.string.sold_by, product.seller.name),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (canMessageSeller) {
                OutlinedButton(onClick = { onMessageSeller(product.seller.id) }, enabled = interactive) {
                    Icon(AppIcons.Messages, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(Res.string.message_seller), modifier = Modifier.padding(start = Dimens.spaceSm))
                }
            }
            if (product.colors.isNotEmpty()) {
                Text(stringResource(Res.string.color_label), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
                    product.colors.forEach { color ->
                        FilterChip(
                            selected = state.selectedColor == color.name,
                            onClick = { onEvent(ProductEvent.SelectColor(color.name)) },
                            enabled = interactive,
                            label = { Text(color.name) },
                            leadingIcon = colorDot(color)
                        )
                    }
                }
            }
            if (product.sizes.isNotEmpty()) {
                Text(stringResource(Res.string.size_label), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
                    product.sizes.forEach { size ->
                        FilterChip(
                            selected = state.selectedSize == size,
                            onClick = { onEvent(ProductEvent.SelectSize(size)) },
                            enabled = interactive,
                            label = { Text(size) }
                        )
                    }
                }
            }
            QuantityStepper(state.quantity, enabled = interactive, onEvent = onEvent)
            product.descriptionHtml?.takeIf { it.isNotBlank() }?.let { html ->
                Text(stringResource(Res.string.description_label), style = MaterialTheme.typography.titleSmall)
                Text(AnnotatedString.fromHtml(html), style = MaterialTheme.typography.bodyMedium)
            }
            HorizontalDivider()
            Row(
                Modifier.fillMaxWidth()
                    .clickable(enabled = interactive, role = Role.Button) { onOpenComments(product.id) }
                    .padding(vertical = Dimens.spaceMd),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(Res.string.comments_open),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Icon(AppIcons.Back, contentDescription = null, modifier = Modifier.size(18.dp).graphicsLayer { rotationY = 180f }) // the arrow points left: mirror it
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ImagePager(product: ProductDetail) {
    val pages = product.images.size.coerceAtLeast(1)
    val pagerState = rememberPagerState { pages }
    Box(Modifier.fillMaxWidth().height(300.dp)) {
        HorizontalPager(pagerState, Modifier.fillMaxSize()) { page ->
            RemoteImage(
                url = product.images.getOrNull(page),
                modifier = Modifier.fillMaxSize(),
                contentDescription = if (product.images.isEmpty()) product.name
                else "${product.name}. ${stringResource(Res.string.image_position, page + 1, pages)}"
            )
        }
        if (pages > 1) {
            Row(
                Modifier.align(Alignment.BottomCenter).padding(Dimens.spaceMd),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(pages) { index ->
                    // Decorative: the pager's page text already says which image this is.
                    Box(
                        Modifier.size(8.dp).clip(CircleShape).background(
                            if (index == pagerState.currentPage) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun PriceRow(product: ProductDetail) {
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm), verticalAlignment = Alignment.CenterVertically) {
        Text(formatPrice(product.price), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        if (product.lastPrice > product.price) {
            Text(
                formatPrice(product.lastPrice),
                style = MaterialTheme.typography.bodyMedium,
                textDecoration = TextDecoration.LineThrough,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (product.discount > 0) {
            Text(
                stringResource(Res.string.discount_badge, product.discount.roundToInt()),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onError,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.error)
                    .padding(horizontal = Dimens.spaceSm, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun RatingRow(product: ProductDetail, enabled: Boolean, onRate: (Int) -> Unit) {
    val filled = product.myRating ?: product.avgRating.roundToInt()
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            (1..5).forEach { star ->
                val description = stringResource(Res.string.rate_stars, star)
                IconButton(onClick = { onRate(star) }, enabled = enabled, modifier = Modifier.size(40.dp)) {
                    Icon(
                        AppIcons.Star,
                        contentDescription = description,
                        tint = if (star <= filled) StarColor else MaterialTheme.colorScheme.outline
                    )
                }
            }
            Spacer(Modifier.size(Dimens.spaceSm))
            Text(
                if (product.ratingCount == 0) stringResource(Res.string.no_ratings_yet)
                else stringResource(
                    Res.string.rating_summary,
                    formatRating(product.avgRating),
                    pluralStringResource(Res.plurals.ratings_count, product.ratingCount, product.ratingCount)
                ),
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Text(
            product.myRating?.let { stringResource(Res.string.your_rating, it) } ?: stringResource(Res.string.tap_to_rate),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun QuantityStepper(quantity: Int, enabled: Boolean, onEvent: (ProductEvent) -> Unit) {
    val decrease = stringResource(Res.string.decrease_quantity)
    val increase = stringResource(Res.string.increase_quantity)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
        Text(stringResource(Res.string.quantity_label), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        IconButton(onClick = { onEvent(ProductEvent.Decrease) }, enabled = enabled && quantity > 1) {
            Icon(AppIcons.Decrease, contentDescription = decrease)
        }
        Text(quantity.toString(), style = MaterialTheme.typography.titleMedium)
        IconButton(onClick = { onEvent(ProductEvent.Increase) }, enabled = enabled && quantity < 99) {
            Icon(AppIcons.Add, contentDescription = increase)
        }
    }
}

/** A small swatch in front of a color chip when the backend sent a usable `#RRGGBB`. */
private fun colorDot(color: ColorOption): (@Composable () -> Unit)? {
    val parsed = parseHex(color.hex) ?: return null
    return { Box(Modifier.size(16.dp).clip(CircleShape).background(parsed)) }
}

private fun parseHex(hex: String?): Color? {
    val digits = hex?.removePrefix("#") ?: return null
    if (digits.length != 6) return null
    val value = digits.toLongOrNull(16) ?: return null
    return Color(0xFF000000 or value)
}

private fun formatRating(value: Double): String {
    val tenths = (value * 10).roundToInt()
    return "${tenths / 10}.${tenths % 10}"
}
