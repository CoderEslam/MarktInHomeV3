package com.doubleclick.marktinhome.ui.user.screens.admin.ads

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.data.json
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.admin_ad_no_text
import com.doubleclick.marktinhome.generated.resources.admin_add_ad
import com.doubleclick.marktinhome.generated.resources.admin_ads
import com.doubleclick.marktinhome.generated.resources.admin_ads_empty
import com.doubleclick.marktinhome.generated.resources.admin_delete_ad_message
import com.doubleclick.marktinhome.generated.resources.admin_delete_ad_title
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.RemoteImage
import com.doubleclick.marktinhome.ui.user.openAdminItemForm
import com.doubleclick.marktinhome.ui.user.screens.admin.AdminDeleteDialog
import com.doubleclick.marktinhome.ui.user.screens.admin.AdminListPage
import com.doubleclick.marktinhome.ui.user.screens.admin.AdminRowMenu
import com.doubleclick.marktinhome.ui.user.screens.admin.form.AdminKind
import org.jetbrains.compose.resources.stringResource

/** Admin: the ads (image and text); "+" adds one, each row's menu edits or deletes it. */
class AdminAdsScreen : Screen {
    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<AdminAdsViewModel>()
        val state by viewModel.state.collectAsState()

        AdminListPage(
            title = stringResource(Res.string.admin_ads),
            addDescription = stringResource(Res.string.admin_add_ad),
            emptyMessage = stringResource(Res.string.admin_ads_empty),
            rows = state.ads,
            rowKey = { it.id },
            isLoading = state.isLoading,
            isRefreshing = state.isRefreshing,
            error = state.error,
            message = state.message,
            onBack = { navigator.pop() },
            onRetry = { viewModel.onEvent(AdminAdsEvent.Retry) },
            onRefresh = { viewModel.onEvent(AdminAdsEvent.Refresh) },
            onAdd = { navigator.openAdminItemForm(AdminKind.AD.name, null, null) },
            onMessageShown = { viewModel.onEvent(AdminAdsEvent.ClearMessage) }
        ) { ad ->
            // Decorative: the text is right next to it.
            RemoteImage(ad.imageUrl, Modifier.size(width = 96.dp, height = 56.dp).clip(RoundedCornerShape(Dimens.spaceSm)))
            val text = ad.text?.takeIf { it.isNotBlank() }
            Text(
                text ?: stringResource(Res.string.admin_ad_no_text),
                style = MaterialTheme.typography.bodyMedium,
                color = if (text == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            AdminRowMenu(
                enabled = !state.isDeleting,
                onEdit = { navigator.openAdminItemForm(AdminKind.AD.name, json().encodeToString(ad), null) },
                onDelete = { viewModel.onEvent(AdminAdsEvent.AskDelete(ad.id)) }
            )
        }

        if (state.pendingDelete != null) {
            AdminDeleteDialog(
                title = stringResource(Res.string.admin_delete_ad_title),
                message = stringResource(Res.string.admin_delete_ad_message),
                isDeleting = state.isDeleting,
                onConfirm = { viewModel.onEvent(AdminAdsEvent.ConfirmDelete) },
                onDismiss = { viewModel.onEvent(AdminAdsEvent.DismissDelete) }
            )
        }
    }
}
