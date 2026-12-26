package com.doubleclick.marktinhome.ui.user.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.core.image.rememberImagePicker
import com.doubleclick.marktinhome.core.session.rememberLogout
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.domain.model.user.isAdmin
import com.doubleclick.marktinhome.generated.resources.admin_ads
import com.doubleclick.marktinhome.generated.resources.admin_categories
import com.doubleclick.marktinhome.generated.resources.admin_section
import com.doubleclick.marktinhome.generated.resources.admin_trademarks
import com.doubleclick.marktinhome.generated.resources.cancel
import com.doubleclick.marktinhome.generated.resources.edit_profile
import com.doubleclick.marktinhome.generated.resources.log_out
import com.doubleclick.marktinhome.generated.resources.logout_confirm_message
import com.doubleclick.marktinhome.generated.resources.logout_confirm_title
import com.doubleclick.marktinhome.generated.resources.messages_title
import com.doubleclick.marktinhome.generated.resources.open_dashboard
import com.doubleclick.marktinhome.generated.resources.open_favorites
import com.doubleclick.marktinhome.generated.resources.open_incoming_orders
import com.doubleclick.marktinhome.generated.resources.open_my_orders
import com.doubleclick.marktinhome.generated.resources.open_my_products
import com.doubleclick.marktinhome.generated.resources.open_my_qr
import com.doubleclick.marktinhome.generated.resources.open_scan_qr
import com.doubleclick.marktinhome.generated.resources.profile_title
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.user.openAdminAds
import com.doubleclick.marktinhome.ui.user.openAdminCategories
import com.doubleclick.marktinhome.ui.user.openAdminTrademarks
import com.doubleclick.marktinhome.ui.user.openConversations
import com.doubleclick.marktinhome.ui.user.openDashboard
import com.doubleclick.marktinhome.ui.user.openEditProfile
import com.doubleclick.marktinhome.ui.user.openFavorites
import com.doubleclick.marktinhome.ui.user.openIncomingOrders
import com.doubleclick.marktinhome.ui.user.openMyOrders
import com.doubleclick.marktinhome.ui.user.openMyProducts
import com.doubleclick.marktinhome.ui.user.openMyQr
import com.doubleclick.marktinhome.ui.user.openScanQr
import com.doubleclick.marktinhome.ui.user.screens.profile.components.ProfileAvatar
import com.doubleclick.marktinhome.ui.user.screens.profile.components.ProfileRow
import org.jetbrains.compose.resources.stringResource

/** The Profile tab: the account, the avatar, and the rows that lead to the account's screens. */
class ProfileScreen : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<ProfileViewModel>()
        val state by viewModel.state.collectAsState()
        val logout = rememberLogout()
        val picker = rememberImagePicker(
            onPicked = { viewModel.onEvent(ProfileEvent.AvatarPicked(it)) },
            onFailed = { viewModel.onEvent(ProfileEvent.Message(it)) }
        )

        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                AppTopBar(title = stringResource(Res.string.profile_title))
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(Dimens.screenPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ProfileAvatar(
                        imageUrl = state.user.imageUrl,
                        name = state.user.name,
                        isUploading = state.isUploadingAvatar,
                        onClick = { picker.launch() }
                    )
                    Text(
                        state.user.name,
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = Dimens.spaceMd)
                    )
                    Text(state.user.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    state.user.phone?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider(Modifier.padding(vertical = Dimens.spaceLg))
                    ProfileRow(AppIcons.Edit, stringResource(Res.string.edit_profile), onClick = { navigator.openEditProfile() })
                    ProfileRow(AppIcons.Messages, stringResource(Res.string.messages_title), onClick = { navigator.openConversations() })
                    ProfileRow(AppIcons.Orders, stringResource(Res.string.open_my_orders), onClick = { navigator.openMyOrders() })
                    // Any account can sell, so everyone sees the incoming orders.
                    ProfileRow(AppIcons.IncomingOrders, stringResource(Res.string.open_incoming_orders), onClick = { navigator.openIncomingOrders() })
                    ProfileRow(AppIcons.Favorite, stringResource(Res.string.open_favorites), onClick = { navigator.openFavorites() })
                    // Any account can sell, so everyone sees their products.
                    ProfileRow(AppIcons.MyProducts, stringResource(Res.string.open_my_products), onClick = { navigator.openMyProducts() })
                    // Same for the sales dashboard.
                    ProfileRow(AppIcons.Dashboard, stringResource(Res.string.open_dashboard), onClick = { navigator.openDashboard() })
                    ProfileRow(AppIcons.MyQr, stringResource(Res.string.open_my_qr), onClick = { navigator.openMyQr() })
                    ProfileRow(AppIcons.ScanQr, stringResource(Res.string.open_scan_qr), onClick = { navigator.openScanQr() })
                    // Admin rows show only for admins; the server is still the authority (a 403 shows its message).
                    if (state.user.isAdmin) {
                        Text(
                            stringResource(Res.string.admin_section),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.spaceLg, vertical = Dimens.spaceSm)
                        )
                        ProfileRow(AppIcons.AdminCategories, stringResource(Res.string.admin_categories), onClick = { navigator.openAdminCategories() })
                        ProfileRow(AppIcons.AdminTrademarks, stringResource(Res.string.admin_trademarks), onClick = { navigator.openAdminTrademarks() })
                        ProfileRow(AppIcons.AdminAds, stringResource(Res.string.admin_ads), onClick = { navigator.openAdminAds() })
                    }
                    ProfileRow(
                        AppIcons.Logout,
                        stringResource(Res.string.log_out),
                        onClick = { viewModel.onEvent(ProfileEvent.AskLogout) },
                        destructive = true
                    )
                }
            }
            MessageSnackbar(
                message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                onShown = { viewModel.onEvent(ProfileEvent.Message("")) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        if (state.confirmLogout) {
            AlertDialog(
                onDismissRequest = { viewModel.onEvent(ProfileEvent.DismissLogout) },
                title = { Text(stringResource(Res.string.logout_confirm_title)) },
                text = { Text(stringResource(Res.string.logout_confirm_message)) },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.onEvent(ProfileEvent.DismissLogout)
                        logout()
                    }) {
                        Text(stringResource(Res.string.log_out), color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.onEvent(ProfileEvent.DismissLogout) }) {
                        Text(stringResource(Res.string.cancel))
                    }
                }
            )
        }
    }
}
