package com.doubleclick.marktinhome.ui.user.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.marktinhome.core.session.rememberLogout
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.log_out
import com.doubleclick.marktinhome.generated.resources.open_favorites
import com.doubleclick.marktinhome.generated.resources.open_incoming_orders
import com.doubleclick.marktinhome.generated.resources.open_my_orders
import com.doubleclick.marktinhome.generated.resources.profile_placeholder
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.user.openFavorites
import com.doubleclick.marktinhome.ui.user.openIncomingOrders
import com.doubleclick.marktinhome.ui.user.openMyOrders
import org.jetbrains.compose.resources.stringResource

/**
 * Placeholder: Task 9 replaces it with the real profile. The log out button is temporary too
 * (local only, no API call). The Favorites button is temporary as well (Task 9 gives it a proper entry), and so are My orders and Incoming orders.
 */
class ProfileScreen : Screen {
    @Composable
    override fun Content() {
        val logout = rememberLogout()
        val navigator = LocalNavigator.currentOrThrow
        Column(
            modifier = Modifier.fillMaxSize().padding(Dimens.screenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.spaceXl, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(stringResource(Res.string.profile_placeholder))
            OutlinedButton(onClick = { navigator.openFavorites() }) { Text(stringResource(Res.string.open_favorites)) }
            OutlinedButton(onClick = { navigator.openMyOrders() }) { Text(stringResource(Res.string.open_my_orders)) }
            OutlinedButton(onClick = { navigator.openIncomingOrders() }) { Text(stringResource(Res.string.open_incoming_orders)) }
            OutlinedButton(onClick = logout) { Text(stringResource(Res.string.log_out)) }
        }
    }
}
