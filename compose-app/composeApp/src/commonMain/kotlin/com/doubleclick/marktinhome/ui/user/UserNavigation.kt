package com.doubleclick.marktinhome.ui.user

import androidx.compose.runtime.staticCompositionLocalOf
import cafe.adriel.voyager.navigator.Navigator
import com.doubleclick.domain.model.catalog.ProductQuery
import com.doubleclick.domain.model.catalog.ProductSort
import com.doubleclick.marktinhome.ui.user.screens.product.ProductScreen
import com.doubleclick.marktinhome.ui.user.screens.products.ProductsScreen
import com.doubleclick.marktinhome.ui.user.screens.search.SearchScreen

/**
 * The app navigator above the tabs (provided by MainScreen): screens pushed on it cover the bottom
 * bar. Not `navigator.parent`: that chain ends in BottomSheetNavigator's own navigator, where a
 * pushed screen would open as a sheet.
 */
val LocalAppNavigator = staticCompositionLocalOf<Navigator> { error("LocalAppNavigator is provided by MainScreen") }

fun Navigator.openProduct(productId: Long) = push(ProductScreen(productId))

fun Navigator.openProducts(query: ProductQuery) = push(ProductsScreen(query))

fun Navigator.openCategory(parentCategoryId: Long) =
    openProducts(ProductQuery(parentCategoryId = parentCategoryId))

fun Navigator.openTrademark(trademarkId: Long) =
    openProducts(ProductQuery(trademarkId = trademarkId))

fun Navigator.openTopDeals() = openProducts(ProductQuery(sort = ProductSort.TOP_DEALS))

fun Navigator.openSearch() = push(SearchScreen())
