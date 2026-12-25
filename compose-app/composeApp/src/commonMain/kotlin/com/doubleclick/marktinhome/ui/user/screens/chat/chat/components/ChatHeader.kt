package com.doubleclick.marktinhome.ui.user.screens.chat.chat.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.doubleclick.domain.model.chat.ChatUser
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.back
import com.doubleclick.marktinhome.generated.resources.chat_last_seen
import com.doubleclick.marktinhome.generated.resources.chat_online
import com.doubleclick.marktinhome.generated.resources.chat_title
import com.doubleclick.marktinhome.generated.resources.chat_typing
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.user.screens.chat.components.Avatar
import com.doubleclick.marktinhome.ui.user.screens.chat.formatChatTime
import org.jetbrains.compose.resources.stringResource

/** The chat's top bar: the peer's avatar and name, and "typing…", "Online" or "last seen <time>" under it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatHeader(peer: ChatUser?, peerTyping: Boolean, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val status = when {
        peerTyping -> stringResource(Res.string.chat_typing)
        peer?.online == true -> stringResource(Res.string.chat_online)
        peer?.lastSeenAt != null -> stringResource(Res.string.chat_last_seen, formatChatTime(peer.lastSeenAt.orEmpty()))
        else -> null
    }
    TopAppBar(
        modifier = modifier,
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(AppIcons.Back, contentDescription = stringResource(Res.string.back))
            }
        },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd)) {
                if (peer != null) Avatar(imageUrl = peer.imageUrl, name = peer.name, size = 40.dp)
                Column {
                    Text(
                        peer?.name ?: stringResource(Res.string.chat_title),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (status != null) {
                        Text(
                            status,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (peerTyping || peer?.online == true) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    )
}
