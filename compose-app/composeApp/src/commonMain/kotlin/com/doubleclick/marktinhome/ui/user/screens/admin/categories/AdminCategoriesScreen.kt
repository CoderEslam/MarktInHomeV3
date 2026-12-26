package com.doubleclick.marktinhome.ui.user.screens.admin.categories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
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
import com.doubleclick.domain.model.catalog.ChildCategory
import com.doubleclick.domain.model.catalog.ParentCategory
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.admin_add_category
import com.doubleclick.marktinhome.generated.resources.admin_categories
import com.doubleclick.marktinhome.generated.resources.admin_categories_empty
import com.doubleclick.marktinhome.generated.resources.admin_collapse
import com.doubleclick.marktinhome.generated.resources.admin_delete_category_message
import com.doubleclick.marktinhome.generated.resources.admin_delete_category_title
import com.doubleclick.marktinhome.generated.resources.admin_delete_sub_category_message
import com.doubleclick.marktinhome.generated.resources.admin_delete_sub_category_title
import com.doubleclick.marktinhome.generated.resources.admin_expand
import com.doubleclick.marktinhome.generated.resources.admin_no_sub_categories
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.EmptyView
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.LoadingView
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.RemoteImage
import com.doubleclick.marktinhome.ui.user.openAdminItemForm
import com.doubleclick.marktinhome.ui.user.screens.admin.AdminDeleteDialog
import com.doubleclick.marktinhome.ui.user.screens.admin.AdminRowMenu
import com.doubleclick.marktinhome.ui.user.screens.admin.form.AdminKind
import org.jetbrains.compose.resources.stringResource

/**
 * Admin: the categories in sortOrder, each expandable to its sub-categories. A parent's menu edits,
 * deletes or adds a sub-category; "+" adds a parent.
 */
class AdminCategoriesScreen : Screen {
    override val key: ScreenKey = uniqueScreenKey

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<AdminCategoriesViewModel>()
        val state by viewModel.state.collectAsState()

        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                AppTopBar(title = stringResource(Res.string.admin_categories), onBack = { navigator.pop() })
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        state.error.isNotEmpty() -> ErrorView(
                            message = state.error.getErrorMessage(isError = true),
                            onRetry = { viewModel.onEvent(AdminCategoriesEvent.Retry) }
                        )

                        state.isLoading -> LoadingView()

                        else -> PullToRefreshBox(
                            isRefreshing = state.isRefreshing,
                            onRefresh = { viewModel.onEvent(AdminCategoriesEvent.Refresh) },
                            modifier = Modifier.fillMaxSize()
                        ) {
                            LazyColumn(
                                Modifier.fillMaxSize(),
                                // Room under the last row for the "+" button.
                                contentPadding = PaddingValues(
                                    start = Dimens.screenPadding, top = Dimens.screenPadding,
                                    end = Dimens.screenPadding, bottom = 88.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
                            ) {
                                if (state.categories.isEmpty()) {
                                    item(key = "empty") {
                                        EmptyView(
                                            message = stringResource(Res.string.admin_categories_empty),
                                            modifier = Modifier.fillParentMaxSize()
                                        )
                                    }
                                }
                                items(state.categories, key = { it.id }) { parent ->
                                    ParentRow(
                                        parent = parent,
                                        expanded = parent.id in state.expanded,
                                        enabled = !state.isDeleting,
                                        onToggle = { viewModel.onEvent(AdminCategoriesEvent.ToggleExpanded(parent.id)) },
                                        onEdit = { navigator.openAdminItemForm(AdminKind.CATEGORY.name, json().encodeToString(parent), null) },
                                        onDelete = { viewModel.onEvent(AdminCategoriesEvent.AskDelete(parent.id, isChild = false)) },
                                        onAddChild = { navigator.openAdminItemForm(AdminKind.CHILD.name, null, parent.id) },
                                        onEditChild = {
                                            navigator.openAdminItemForm(AdminKind.CHILD.name, json().encodeToString(it), it.parentId)
                                        },
                                        onDeleteChild = { viewModel.onEvent(AdminCategoriesEvent.AskDelete(it.id, isChild = true)) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            val addDescription = stringResource(Res.string.admin_add_category)
            FloatingActionButton(
                onClick = { navigator.openAdminItemForm(AdminKind.CATEGORY.name, null, null) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(Dimens.screenPadding)
            ) {
                Icon(AppIcons.Add, contentDescription = addDescription)
            }
            MessageSnackbar(
                message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                onShown = { viewModel.onEvent(AdminCategoriesEvent.ClearMessage) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        state.pendingDelete?.let { pending ->
            AdminDeleteDialog(
                title = stringResource(if (pending.isChild) Res.string.admin_delete_sub_category_title else Res.string.admin_delete_category_title),
                message = stringResource(if (pending.isChild) Res.string.admin_delete_sub_category_message else Res.string.admin_delete_category_message),
                isDeleting = state.isDeleting,
                onConfirm = { viewModel.onEvent(AdminCategoriesEvent.ConfirmDelete) },
                onDismiss = { viewModel.onEvent(AdminCategoriesEvent.DismissDelete) }
            )
        }
    }
}

@Composable
private fun ParentRow(
    parent: ParentCategory,
    expanded: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddChild: () -> Unit,
    onEditChild: (ChildCategory) -> Unit,
    onDeleteChild: (ChildCategory) -> Unit
) {
    Card(Modifier.fillMaxWidth()) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(start = Dimens.spaceSm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
            ) {
                // Decorative: the name is right next to it.
                RemoteImage(parent.imageUrl, Modifier.size(48.dp).clip(RoundedCornerShape(Dimens.spaceSm)))
                Text(
                    parent.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onToggle) {
                    Icon(
                        if (expanded) AppIcons.MoreReactions else AppIcons.Expand,
                        contentDescription = stringResource(if (expanded) Res.string.admin_collapse else Res.string.admin_expand)
                    )
                }
                AdminRowMenu(enabled = enabled, onEdit = onEdit, onDelete = onDelete, onAddChild = onAddChild)
            }
            if (expanded) {
                if (parent.children.isEmpty()) {
                    Text(
                        stringResource(Res.string.admin_no_sub_categories),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = Dimens.spaceXl, bottom = Dimens.spaceMd)
                    )
                }
                parent.children.forEach { child ->
                    Row(
                        Modifier.fillMaxWidth().padding(start = Dimens.spaceXl),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
                    ) {
                        RemoteImage(child.imageUrl, Modifier.size(36.dp).clip(RoundedCornerShape(Dimens.spaceSm)))
                        Text(child.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        AdminRowMenu(enabled = enabled, onEdit = { onEditChild(child) }, onDelete = { onDeleteChild(child) })
                    }
                }
            }
        }
    }
}
