package com.doubleclick.marktinhome.ui.user.screens.groups.group

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.back
import com.doubleclick.marktinhome.generated.resources.group_edit
import com.doubleclick.marktinhome.generated.resources.group_gone
import com.doubleclick.marktinhome.generated.resources.group_share
import com.doubleclick.marktinhome.generated.resources.group_title
import com.doubleclick.marktinhome.shareText
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.LoadingView
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.user.openChat
import com.doubleclick.marktinhome.ui.user.openEditGroup
import com.doubleclick.marktinhome.ui.user.screens.groups.components.GroupHeader
import org.jetbrains.compose.resources.stringResource
import org.koin.core.parameter.parametersOf

/** One group's page; [groupId] is the numeric id or an old Firebase key. */
class GroupScreen(val groupId: String) : Screen {

    // Its own key per copy (stored, so it survives the saved state): the same screen open in two
    // tabs, or twice in one, must not share its models.
    override val key: ScreenKey = uniqueScreenKey

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<GroupViewModel> { parametersOf(groupId) }
        val state by viewModel.state.collectAsState()
        val group = state.group
        val shareDescription = stringResource(Res.string.group_share)
        val editDescription = stringResource(Res.string.group_edit)

        Column(Modifier.fillMaxSize()) {
            AppTopBar(
                title = group?.name ?: stringResource(Res.string.group_title),
                onBack = { navigator.pop() },
                actions = {
                    if (group != null && !state.gone) {
                        IconButton(
                            onClick = { shareText(group.shareUrl) },
                            enabled = group.shareUrl.isNotEmpty()
                        ) {
                            Icon(AppIcons.Share, contentDescription = shareDescription)
                        }
                        if (state.canEdit) {
                            IconButton(onClick = { navigator.openEditGroup(group.id) }) {
                                Icon(AppIcons.Edit, contentDescription = editDescription)
                            }
                        }
                    }
                }
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.gone -> GroupGone(onBack = { navigator.pop() })

                    state.error.isNotEmpty() -> ErrorView(
                        message = state.error.getErrorMessage(isError = true),
                        onRetry = { viewModel.onEvent(GroupEvent.Retry) }
                    )

                    group == null -> LoadingView()

                    else -> PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = { viewModel.onEvent(GroupEvent.Refresh) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(Modifier.fillMaxSize()) {
                            item(key = "header") {
                                GroupHeader(group, onOpenOwner = { navigator.openChat(it) })
                            }
                        }
                    }
                }
                MessageSnackbar(
                    message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                    onShown = { viewModel.onEvent(GroupEvent.ClearMessage) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

/** The group was deleted (404): retrying cannot help, so the only way is Back. */
@Composable
private fun GroupGone(onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(Dimens.screenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.spaceLg, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            stringResource(Res.string.group_gone),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        OutlinedButton(onClick = onBack) { Text(stringResource(Res.string.back)) }
    }
}
