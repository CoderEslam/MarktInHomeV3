package com.doubleclick.marktinhome.ui.user.screens.products

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.domain.model.catalog.ProductQuery
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.products_placeholder
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import org.jetbrains.compose.resources.stringResource

/** Placeholder: Task 5 replaces it with the real product list. Shows the query it was opened with. */
class ProductsScreen(val query: ProductQuery) : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        Column(Modifier.fillMaxSize()) {
            AppTopBar(title = "", onBack = { navigator.pop() })
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(Res.string.products_placeholder, query.toString()),
                    modifier = Modifier.padding(Dimens.screenPadding)
                )
            }
        }
    }
}
