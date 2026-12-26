package com.doubleclick.marktinhome.ui.user.screens.link

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.back
import com.doubleclick.marktinhome.generated.resources.link_gone
import com.doubleclick.marktinhome.generated.resources.link_title
import com.doubleclick.marktinhome.generated.resources.qr_own_code
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.LoadingView
import com.doubleclick.marktinhome.ui.user.replaceWithQrTarget
import org.jetbrains.compose.resources.stringResource
import org.koin.core.parameter.parametersOf

/**
 * Resolves an old Firebase [linkKey] of the given [kind] (`user|product|group|post`) and replaces itself
 * with the screen it points at. The key is named [linkKey] because `key` is Voyager's own screen key.
 * A link that points to nothing, or to my own account, says so; any other failure offers Retry.
 */
class OpenLinkScreen(val kind: String, val linkKey: String) : Screen {

    // Its own key per copy (stored, so it survives the saved state), like the other screens.
    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<OpenLinkViewModel> { parametersOf(kind, linkKey) }
        val state by viewModel.state.collectAsState()

        LaunchedEffect(state.open) {
            val target = state.open ?: return@LaunchedEffect
            viewModel.onEvent(OpenLinkEvent.NavigationHandled)
            navigator.replaceWithQrTarget(target)
        }

        Column(Modifier.fillMaxSize()) {
            AppTopBar(title = stringResource(Res.string.link_title), onBack = { navigator.pop() })
            when {
                state.gone -> Notice(stringResource(Res.string.link_gone), onBack = { navigator.pop() })
                state.ownCode -> Notice(stringResource(Res.string.qr_own_code), onBack = { navigator.pop() })
                state.error.isNotEmpty() -> ErrorView(
                    message = state.error.getErrorMessage(isError = true),
                    onRetry = { viewModel.onEvent(OpenLinkEvent.Retry) }
                )
                else -> LoadingView()
            }
        }
    }
}

@Composable
private fun Notice(message: String, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(Dimens.screenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.spaceLg, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        OutlinedButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.back))
        }
    }
}
