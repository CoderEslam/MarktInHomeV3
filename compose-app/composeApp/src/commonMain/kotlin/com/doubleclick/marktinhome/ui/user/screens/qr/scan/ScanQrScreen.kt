package com.doubleclick.marktinhome.ui.user.screens.qr.scan

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.core.media.AppPermission
import com.doubleclick.marktinhome.core.media.ExternalTarget
import com.doubleclick.marktinhome.core.media.hasPermission
import com.doubleclick.marktinhome.core.media.openExternal
import com.doubleclick.marktinhome.core.media.rememberPermissionRequest
import com.doubleclick.marktinhome.core.qr.QrScannerView
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.qr_camera_denied
import com.doubleclick.marktinhome.generated.resources.qr_camera_unavailable
import com.doubleclick.marktinhome.generated.resources.qr_open_settings
import com.doubleclick.marktinhome.generated.resources.scan_qr_hint
import com.doubleclick.marktinhome.generated.resources.scan_qr_title
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.user.replaceWithQrTarget
import org.jetbrains.compose.resources.stringResource

/** Where the camera permission stands on this screen. */
private enum class CameraAccess { ASKING, GRANTED, DENIED }

/**
 * Scans a MarktInHome QR code and opens what it points at in place of this screen. Asks for the camera
 * first; when it is denied, says so with a button to the app's settings.
 */
class ScanQrScreen : Screen {
    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<ScanQrViewModel>()
        val state by viewModel.state.collectAsState()

        // Saved, with whether the system dialog was already asked for: a rotation while it is up
        // does not ask a second time.
        var access by rememberSaveable {
            mutableStateOf(if (hasPermission(AppPermission.CAMERA)) CameraAccess.GRANTED else CameraAccess.ASKING)
        }
        var asked by rememberSaveable { mutableStateOf(false) }
        val permission = rememberPermissionRequest(AppPermission.CAMERA) { granted ->
            access = if (granted) CameraAccess.GRANTED else CameraAccess.DENIED
        }
        LaunchedEffect(Unit) {
            if (access == CameraAccess.ASKING && !asked) {
                asked = true
                permission.launch()
            }
        }
        // Back from the settings: the camera may be allowed now.
        LifecycleResumeEffect(access) {
            if (access == CameraAccess.DENIED && hasPermission(AppPermission.CAMERA)) access = CameraAccess.GRANTED
            onPauseOrDispose { }
        }

        LaunchedEffect(state.open) {
            val target = state.open ?: return@LaunchedEffect
            viewModel.onEvent(ScanQrEvent.NavigationHandled)
            navigator.replaceWithQrTarget(target)
        }

        Column(Modifier.fillMaxSize()) {
            AppTopBar(title = stringResource(Res.string.scan_qr_title), onBack = { navigator.pop() })
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.cameraUnavailable -> CenteredText(stringResource(Res.string.qr_camera_unavailable))
                    access == CameraAccess.DENIED -> CameraDenied(
                        onOpenSettings = {
                            if (!openExternal(ExternalTarget.AppSettings)) {
                                viewModel.onEvent(ScanQrEvent.ShowMessage("qr_settings_failed"))
                            }
                        }
                    )
                    access == CameraAccess.GRANTED -> Scanner(
                        isLoading = state.isLoading,
                        onCode = { viewModel.onEvent(ScanQrEvent.Code(it)) },
                        onUnavailable = { viewModel.onEvent(ScanQrEvent.CameraUnavailable) }
                    )
                    else -> Unit
                }
                MessageSnackbar(
                    message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                    onShown = { viewModel.onEvent(ScanQrEvent.ClearMessage) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

@Composable
private fun Scanner(isLoading: Boolean, onCode: (String) -> Unit, onUnavailable: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        QrScannerView(modifier = Modifier.fillMaxSize(), onCode = onCode, onUnavailable = onUnavailable)
        // A frame to aim with; the whole preview is read, not only inside it.
        Box(
            Modifier.align(Alignment.Center).size(240.dp)
                .border(3.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(20.dp))
        ) {
            if (isLoading) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
        }
        Text(
            stringResource(Res.string.scan_qr_hint),
            color = Color.White,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(Dimens.spaceXl)
        )
    }
}

@Composable
private fun CameraDenied(onOpenSettings: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(Dimens.screenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.spaceLg, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            stringResource(Res.string.qr_camera_denied),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
        Button(onClick = onOpenSettings, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.qr_open_settings))
        }
    }
}

@Composable
private fun CenteredText(text: String) {
    Box(Modifier.fillMaxSize().padding(Dimens.screenPadding), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
}
