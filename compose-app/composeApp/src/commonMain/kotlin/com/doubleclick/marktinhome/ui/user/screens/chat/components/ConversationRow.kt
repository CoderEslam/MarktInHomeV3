package com.doubleclick.marktinhome.ui.user.screens.chat.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.doubleclick.domain.model.chat.Conversation
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.unread_messages
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.user.screens.chat.formatChatTime
import com.doubleclick.marktinhome.ui.user.screens.chat.previewText
import org.jetbrains.compose.resources.pluralStringResource

/** One conversation: avatar with the online dot, name, the last message, its time and my unread count. */
@Composable
fun ConversationRow(
    conversation: Conversation,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val user = conversation.otherUser
    val unread = conversation.unreadCount
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = Dimens.screenPadding, vertical = Dimens.spaceMd),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
    ) {
        Avatar(imageUrl = user.imageUrl, name = user.name, online = user.online)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    user.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                (conversation.lastMessageAt ?: conversation.lastMessage?.createdAt)?.let {
                    Text(
                        formatChatTime(it),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (unread > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = Dimens.spaceSm)
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    conversation.lastMessage?.previewText().orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (unread > 0) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (unread > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (unread > 0) {
                    val description = pluralStringResource(Res.plurals.unread_messages, unread, unread)
                    Badge(
                        containerColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = Dimens.spaceSm).clearAndSetSemantics { contentDescription = description }
                    ) {
                        Text(if (unread > 99) "99+" else unread.toString())
                    }
                }
            }
        }
    }
}
