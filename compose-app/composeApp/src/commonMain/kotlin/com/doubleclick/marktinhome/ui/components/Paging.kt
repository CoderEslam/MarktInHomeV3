package com.doubleclick.marktinhome.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.paging_shown_of_total
import com.doubleclick.marktinhome.generated.resources.retry
import com.doubleclick.marktinhome.theme.Dimens
import org.jetbrains.compose.resources.stringResource

// Paging helpers shared by the paged lists (same shape as ResturantKMP's OrdersPaging.kt).

/** Asks for the next page when the last rows of [listState] come into view. */
@Composable
fun LoadMoreWhenNearEnd(listState: LazyListState, enabled: Boolean, onLoadMore: () -> Unit) {
    val nearEnd by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            last >= info.totalItemsCount - NEAR_END_ROWS
        }
    }
    LoadMoreEffect(nearEnd, enabled, onLoadMore)
}

/** [LoadMoreWhenNearEnd] for a grid. */
@Composable
fun LoadMoreWhenNearEnd(gridState: LazyGridState, enabled: Boolean, onLoadMore: () -> Unit) {
    val nearEnd by remember(gridState) {
        derivedStateOf {
            val info = gridState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            last >= info.totalItemsCount - NEAR_END_ROWS
        }
    }
    LoadMoreEffect(nearEnd, enabled, onLoadMore)
}

@Composable
private fun LoadMoreEffect(nearEnd: Boolean, enabled: Boolean, onLoadMore: () -> Unit) {
    val latest by rememberUpdatedState(onLoadMore)
    LaunchedEffect(nearEnd, enabled) {
        if (nearEnd && enabled) latest()
    }
}

private const val NEAR_END_ROWS = 3

/**
 * Under the last row: a spinner while the next page loads, the failure ([loadMoreError] is the
 * text already resolved with `getErrorMessage(isError = true)`) with a retry, or "x of y".
 */
@Composable
fun PagingFooter(
    shown: Int,
    total: Int,
    isLoadingMore: Boolean,
    loadMoreError: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxWidth().padding(vertical = Dimens.spaceMd)
    ) {
        when {
            isLoadingMore -> CircularProgressIndicator(Modifier.size(24.dp))
            loadMoreError.isNotEmpty() -> {
                Text(loadMoreError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = onRetry) { Text(stringResource(Res.string.retry)) }
            }
            total > 0 -> Text(
                stringResource(Res.string.paging_shown_of_total, shown, total),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
