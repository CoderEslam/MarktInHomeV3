package com.doubleclick.marktinhome.ui.user.screens.orders

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.my_orders_title
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.EmptyView
import org.jetbrains.compose.resources.stringResource

/** Placeholder: Task 8 replaces it in place with the buyer's order list. */
class MyOrdersScreen : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        Column(Modifier.fillMaxSize()) {
            AppTopBar(title = stringResource(Res.string.my_orders_title), onBack = { navigator.pop() })
            EmptyView(message = stringResource(Res.string.my_orders_title))
        }
    }
}
