package com.doubleclick.marktinhome.ui.user.screens.products

import androidx.compose.runtime.Composable
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.domain.model.catalog.ProductQuery
import com.doubleclick.marktinhome.ui.user.openProduct

/**
 * Opens a product list for [query]: a parent category alone shows its children as tabs
 * ([CategoryProductsScreen]); anything else (search, a child category, a brand, top deals) is a
 * single list ([ProductListScreen]). Pushed on the tab's own navigator, so the bottom bar stays.
 */
class ProductsScreen(val query: ProductQuery) : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val parentId = query.parentCategoryId
        if (parentId != null && query.childCategoryId == null && query.trademarkId == null && query.query == null) {
            CategoryProductsScreen(parentId, onBack = { navigator.pop() }, onProduct = { navigator.openProduct(it) })
        } else {
            ProductListScreen(query, onBack = { navigator.pop() }, onProduct = { navigator.openProduct(it) })
        }
    }
}
