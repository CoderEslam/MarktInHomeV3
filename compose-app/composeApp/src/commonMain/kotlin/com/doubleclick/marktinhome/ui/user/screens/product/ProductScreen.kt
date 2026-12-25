package com.doubleclick.marktinhome.ui.user.screens.product

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.product_placeholder
import com.doubleclick.marktinhome.ui.components.AppTopBar
import org.jetbrains.compose.resources.stringResource

/** Placeholder: Task 6 replaces it with the real product page. */
class ProductScreen(val productId: Long) : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        Column(Modifier.fillMaxSize()) {
            AppTopBar(title = "", onBack = { navigator.pop() })
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(Res.string.product_placeholder, productId.toString()))
            }
        }
    }
}
