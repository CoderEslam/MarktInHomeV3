package com.doubleclick.marktinhome.ui.user.screens.products

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.model.rememberScreenModel
import org.koin.compose.getKoin
import com.doubleclick.domain.model.catalog.ProductQuery
import com.doubleclick.domain.model.catalog.ProductSort
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.all_products
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.LoadingView
import org.jetbrains.compose.resources.stringResource
import org.koin.core.parameter.parametersOf

/**
 * A parent category: its name in the top bar and, when it has children, a tab row ("All" plus
 * one tab per child), each tab a paged list. The sort menu applies to the open tab.
 *
 * A [Screen] extension using `rememberScreenModel(tag)` (see [ProductListContent]): the category
 * ViewModel and each tab's list ViewModel are different instances hosted by the same screen.
 */
@Composable
fun Screen.CategoryProductsScreen(
    parentCategoryId: Long,
    onBack: () -> Unit,
    onProduct: (Long) -> Unit
) {
    val koin = getKoin()
    val viewModel = rememberScreenModel(tag = "category:$parentCategoryId") {
        koin.get<CategoryProductsViewModel> { parametersOf(parentCategoryId) }
    }
    val state by viewModel.state.collectAsState()
    var sort by rememberSaveable(stateSaver = Saver(save = { it.ordinal }, restore = { ProductSort.entries[it] })) {
        mutableStateOf(ProductSort.NEWEST)
    }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        AppTopBar(
            title = state.category?.name.orEmpty(),
            onBack = onBack,
            actions = { if (state.category != null) SortMenu(sort, onSelect = { sort = it }) }
        )
        val category = state.category
        when {
            state.error.isNotEmpty() -> ErrorView(
                message = state.error.getErrorMessage(isError = true),
                onRetry = { viewModel.onEvent(CategoryProductsEvent.Retry) }
            )

            category == null -> LoadingView()

            else -> {
                // Tab 0 is every child of the parent; tab n is the (n-1)th child.
                val tabs = listOf<Long?>(null) + category.children.map { it.id }
                val tab = selectedTab.coerceIn(0, tabs.lastIndex)
                if (category.children.isNotEmpty()) {
                    PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = 0.dp) {
                        tabs.forEachIndexed { index, childId ->
                            Tab(
                                selected = index == tab,
                                onClick = { selectedTab = index },
                                text = {
                                    Text(
                                        if (childId == null) stringResource(Res.string.all_products)
                                        else category.children[index - 1].name
                                    )
                                }
                            )
                        }
                    }
                }
                ProductListContent(
                    query = ProductQuery(parentCategoryId = category.id, childCategoryId = tabs[tab]),
                    sort = sort,
                    onProduct = onProduct,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
