package com.doubleclick.marktinhome.ui.user.screens.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.remember
import androidx.compose.ui.text.input.ImeAction
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.domain.model.catalog.ProductQuery
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.clear
import com.doubleclick.marktinhome.generated.resources.recent_searches
import com.doubleclick.marktinhome.generated.resources.search_hint
import com.doubleclick.marktinhome.generated.resources.search_prompt
import com.doubleclick.marktinhome.generated.resources.search_title
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.user.openProducts
import com.doubleclick.marktinhome.ui.user.screens.home.components.RecentSearchRow
import org.jetbrains.compose.resources.stringResource

/** A text field and the recent searches; submitting opens the results list for the query. */
class SearchScreen : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<SearchViewModel>()
        val state by viewModel.state.collectAsState()
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { focus.requestFocus() }

        fun search(text: String) {
            val trimmed = text.trim()
            if (trimmed.isNotEmpty()) navigator.openProducts(ProductQuery(query = trimmed))
        }

        Column(Modifier.fillMaxSize()) {
            AppTopBar(title = stringResource(Res.string.search_title), onBack = { navigator.pop() })
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = Dimens.screenPadding),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Dimens.spaceMd)
            ) {
                val clearDescription = stringResource(Res.string.clear)
                OutlinedTextField(
                    value = state.query,
                    onValueChange = { viewModel.onEvent(SearchEvent.QueryChange(it)) },
                    placeholder = { Text(stringResource(Res.string.search_hint)) },
                    leadingIcon = { Icon(AppIcons.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onEvent(SearchEvent.Clear) }) {
                                Icon(AppIcons.Close, contentDescription = clearDescription)
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { search(state.query) }),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.screenPadding).focusRequester(focus)
                )
                if (state.recentSearches.isEmpty()) {
                    Text(
                        stringResource(Res.string.search_prompt),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Dimens.screenPadding)
                    )
                } else {
                    Text(
                        stringResource(Res.string.recent_searches),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = Dimens.screenPadding)
                    )
                    RecentSearchRow(state.recentSearches, onSearch = { search(it) })
                }
            }
        }
    }
}
