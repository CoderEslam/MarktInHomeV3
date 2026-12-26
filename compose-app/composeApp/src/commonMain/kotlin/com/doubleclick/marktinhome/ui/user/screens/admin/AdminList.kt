package com.doubleclick.marktinhome.ui.user.screens.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.EmptyView
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.LoadingView
import com.doubleclick.marktinhome.ui.components.MessageSnackbar

/**
 * The page of a flat admin list (trademarks, ads): top bar, the rows in cards, pull to refresh, the
 * error view with Retry, an empty state, the "+" button and the snackbar for a refused delete.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> AdminListPage(
    title: String,
    addDescription: String,
    emptyMessage: String,
    rows: List<T>,
    rowKey: (T) -> Long,
    isLoading: Boolean,
    isRefreshing: Boolean,
    error: String,
    message: String,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    onAdd: () -> Unit,
    onMessageShown: () -> Unit,
    row: @Composable RowScope.(T) -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            AppTopBar(title = title, onBack = onBack)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    error.isNotEmpty() -> ErrorView(message = error.getErrorMessage(isError = true), onRetry = onRetry)

                    isLoading -> LoadingView()

                    else -> PullToRefreshBox(isRefreshing = isRefreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            Modifier.fillMaxSize(),
                            // Room under the last row for the "+" button.
                            contentPadding = PaddingValues(
                                start = Dimens.screenPadding, top = Dimens.screenPadding,
                                end = Dimens.screenPadding, bottom = 88.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
                        ) {
                            if (rows.isEmpty()) {
                                item(key = "empty") { EmptyView(message = emptyMessage, modifier = Modifier.fillParentMaxSize()) }
                            }
                            items(rows, key = rowKey) { item ->
                                Card(Modifier.fillMaxWidth()) {
                                    Row(
                                        Modifier.padding(start = Dimens.spaceSm),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
                                    ) { row(item) }
                                }
                            }
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = onAdd,
            modifier = Modifier.align(Alignment.BottomEnd).padding(Dimens.screenPadding)
        ) {
            Icon(AppIcons.Add, contentDescription = addDescription)
        }
        MessageSnackbar(
            message = message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
            onShown = onMessageShown,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}
