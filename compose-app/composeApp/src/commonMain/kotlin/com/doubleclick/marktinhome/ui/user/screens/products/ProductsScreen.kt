package com.doubleclick.marktinhome.ui.user.screens.products

import androidx.compose.runtime.Composable
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.domain.model.catalog.ProductQuery
import com.doubleclick.domain.model.catalog.ProductSort
import com.doubleclick.marktinhome.ui.user.openProduct

/**
 * Opens a product list for [query]: a parent category alone shows its children as tabs
 * ([CategoryProductsScreen]); anything else (search, a child category, a brand, top deals) is a
 * single list ([ProductListScreen]). Pushed on the tab's own navigator, so the bottom bar stays.
 */
class ProductsScreen(
    // Only primitives: Voyager saves screens as java.io.Serializable on Android, so a backgrounded
    // app would crash on a ProductQuery (see ResturantKMP's TrackOrderScreen, which keeps only the id).
    private val query: String? = null,
    private val parentCategoryId: Long? = null,
    private val childCategoryId: Long? = null,
    private val trademarkId: Long? = null,
    private val sort: String = ProductSort.NEWEST.name
) : Screen {

    // Its own key per copy (stored, so it survives the saved state): the same screen open in two
    // tabs, or twice in one, must not share its models.
    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val query = ProductQuery(
            query = query,
            parentCategoryId = parentCategoryId,
            childCategoryId = childCategoryId,
            trademarkId = trademarkId,
            sort = ProductSort.entries.firstOrNull { it.name == sort } ?: ProductSort.NEWEST
        )
        val navigator = LocalNavigator.currentOrThrow
        val parentId = query.parentCategoryId
        if (parentId != null && query.childCategoryId == null && query.trademarkId == null && query.query == null) {
            CategoryProductsScreen(parentId, onBack = { navigator.pop() }, onProduct = { navigator.openProduct(it) })
        } else {
            ProductListScreen(query, onBack = { navigator.pop() }, onProduct = { navigator.openProduct(it) })
        }
    }
}
