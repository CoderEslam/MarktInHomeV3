package com.doubleclick.marktinhome.ui.user.screens.chat.chat.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.doubleclick.domain.model.chat.ContactCard
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.chat_call
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import org.jetbrains.compose.resources.stringResource

/** A shared contact: name and number, and Call (the dialer, with the number typed in). */
@Composable
fun ContactBubble(card: ContactCard, onCall: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
            Icon(AppIcons.Profile, contentDescription = null, modifier = Modifier.size(32.dp))
            Column {
                Text(card.name, style = MaterialTheme.typography.bodyLarge)
                Text(card.phone, style = MaterialTheme.typography.bodyMedium)
            }
        }
        OutlinedButton(onClick = { onCall(card.phone) }) {
            Icon(AppIcons.Phone, contentDescription = null, tint = LocalContentColor.current, modifier = Modifier.size(16.dp))
            Text(stringResource(Res.string.chat_call), modifier = Modifier.padding(start = Dimens.spaceSm))
        }
    }
}
