package com.doubleclick.marktinhome.ui.auth.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.hide
import com.doubleclick.marktinhome.generated.resources.show
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import dev.glint.compose.background.meshGradient
import org.jetbrains.compose.resources.stringResource

/** Login / register header: a clipped Glint mesh gradient with the title and subtitle on it. */
@Composable
fun AuthHeader(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            // Clip first so the gradient follows the rounded corners.
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .meshGradient()
    ) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = Dimens.spaceXl, vertical = 40.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.spaceSm)
        ) {
            Text(title, style = TextStyle(color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold))
            Text(subtitle, style = TextStyle(color = Color.White.copy(alpha = 0.9f), fontSize = 15.sp))
        }
    }
}

/** Text field with the first server/validation message for it shown underneath. */
@Composable
fun AuthTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePassword: (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = if (isPassword) KeyboardType.Password else keyboardType),
        visualTransformation = if (isPassword && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (isPassword && onTogglePassword != null) {
            {
                TextButton(onClick = onTogglePassword) {
                    Text(stringResource(if (passwordVisible) Res.string.hide else Res.string.show))
                }
            }
        } else null,
        shape = RoundedCornerShape(Dimens.cornerRadius),
        modifier = modifier.fillMaxWidth()
    )
}

/** "prompt  action" row at the bottom of a form. */
@Composable
fun AuthFooterLink(prompt: String, action: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(prompt, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = onClick) { Text(action) }
    }
}

/** A state's `message` (key, server text or raw body) as a snackbar, cleared once shown. */
@Composable
fun AuthMessage(message: String, onShown: () -> Unit, modifier: Modifier = Modifier) {
    MessageSnackbar(
        message = message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
        onShown = onShown,
        modifier = modifier
    )
}
