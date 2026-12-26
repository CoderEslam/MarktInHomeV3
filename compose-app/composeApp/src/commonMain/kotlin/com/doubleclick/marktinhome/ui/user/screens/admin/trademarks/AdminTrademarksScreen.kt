package com.doubleclick.marktinhome.ui.user.screens.admin.trademarks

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
import com.doubleclick.marktinhome.generated.resources.admin_add_trademark
import com.doubleclick.marktinhome.generated.resources.admin_delete_trademark_message
import com.doubleclick.marktinhome.generated.resources.admin_delete_trademark_title
import com.doubleclick.marktinhome.generated.resources.admin_trademarks
import com.doubleclick.marktinhome.generated.resources.admin_trademarks_empty
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.RemoteImage
import com.doubleclick.marktinhome.ui.user.openAdminItemForm
import com.doubleclick.marktinhome.ui.user.screens.admin.AdminDeleteDialog
import com.doubleclick.marktinhome.ui.user.screens.admin.AdminListPage
import com.doubleclick.marktinhome.ui.user.screens.admin.AdminRowMenu
import com.doubleclick.marktinhome.ui.user.screens.admin.form.AdminKind
import org.jetbrains.compose.resources.stringResource

/** Admin: the trademarks; "+" adds one, each row's menu edits or deletes it. */
class AdminTrademarksScreen : Screen {
    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<AdminTrademarksViewModel>()
        val state by viewModel.state.collectAsState()

        AdminListPage(
            title = stringResource(Res.string.admin_trademarks),
            addDescription = stringResource(Res.string.admin_add_trademark),
            emptyMessage = stringResource(Res.string.admin_trademarks_empty),
            rows = state.trademarks,
            rowKey = { it.id },
            isLoading = state.isLoading,
            isRefreshing = state.isRefreshing,
            error = state.error,
            message = state.message,
            onBack = { navigator.pop() },
            onRetry = { viewModel.onEvent(AdminTrademarksEvent.Retry) },
            onRefresh = { viewModel.onEvent(AdminTrademarksEvent.Refresh) },
            onAdd = { navigator.openAdminItemForm(AdminKind.TRADEMARK.name, null, null) },
            onMessageShown = { viewModel.onEvent(AdminTrademarksEvent.ClearMessage) }
        ) { trademark ->
            // Decorative: the name is right next to it.
            RemoteImage(trademark.imageUrl, Modifier.size(48.dp).clip(RoundedCornerShape(Dimens.spaceSm)))
            Text(
                trademark.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            AdminRowMenu(
                enabled = !state.isDeleting,
                onEdit = { navigator.openAdminItemForm(AdminKind.TRADEMARK.name, json().encodeToString(trademark), null) },
                onDelete = { viewModel.onEvent(AdminTrademarksEvent.AskDelete(trademark.id)) }
            )
        }

        if (state.pendingDelete != null) {
            AdminDeleteDialog(
                title = stringResource(Res.string.admin_delete_trademark_title),
                message = stringResource(Res.string.admin_delete_trademark_message),
                isDeleting = state.isDeleting,
                onConfirm = { viewModel.onEvent(AdminTrademarksEvent.ConfirmDelete) },
                onDismiss = { viewModel.onEvent(AdminTrademarksEvent.DismissDelete) }
            )
        }
    }
}
