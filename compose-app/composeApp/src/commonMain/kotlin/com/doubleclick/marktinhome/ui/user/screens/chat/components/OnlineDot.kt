package com.doubleclick.marktinhome.ui.user.screens.chat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.chat_online
import org.jetbrains.compose.resources.stringResource

private val OnlineColor = Color(0xFF2E9D4B)

/** The green dot of someone online, ringed in the surface color so it stands out on an avatar. */
@Composable
fun OnlineDot(modifier: Modifier = Modifier, size: Dp = 12.dp) {
    val description = stringResource(Res.string.chat_online)
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(OnlineColor)
            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
            .semantics { contentDescription = description }
    )
}
