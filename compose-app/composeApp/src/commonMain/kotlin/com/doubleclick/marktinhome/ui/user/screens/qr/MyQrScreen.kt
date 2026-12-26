package com.doubleclick.marktinhome.ui.user.screens.qr

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.data.SettingsManager
import com.doubleclick.marktinhome.core.qr.QrRouter
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.my_qr_description
import com.doubleclick.marktinhome.generated.resources.my_qr_hint
import com.doubleclick.marktinhome.generated.resources.my_qr_title
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.user.screens.chat.components.Avatar
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** QR code side, in dp: big enough for a phone camera across a table. */
private val QrSize = 240.dp

/** My name, avatar and the QR code others scan to chat with me (`marktinhome://user/{id}`). */
class MyQrScreen : Screen {
    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val settingsManager: SettingsManager = koinInject()
        val me = remember { settingsManager.getUser() }
        val painter = rememberQrCodePainter(QrRouter.userCode(me.id))

        Column(Modifier.fillMaxSize()) {
            AppTopBar(title = stringResource(Res.string.my_qr_title), onBack = { navigator.pop() })
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(Dimens.screenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.spaceLg),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Avatar(imageUrl = me.imageUrl, name = me.name, size = 80.dp)
                Text(me.name, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                // Always dark on white, even in the dark theme: scanners expect a light background.
                Box(
                    Modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).padding(Dimens.spaceLg),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painter,
                        contentDescription = stringResource(Res.string.my_qr_description, me.name),
                        modifier = Modifier.size(QrSize)
                    )
                }
                Text(
                    stringResource(Res.string.my_qr_hint),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
