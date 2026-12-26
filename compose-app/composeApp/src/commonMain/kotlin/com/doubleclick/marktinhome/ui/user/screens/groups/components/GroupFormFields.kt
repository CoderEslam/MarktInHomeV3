package com.doubleclick.marktinhome.ui.user.screens.groups.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.group_details
import com.doubleclick.marktinhome.generated.resources.group_name
import com.doubleclick.marktinhome.theme.Dimens
import org.jetbrains.compose.resources.stringResource

/**
 * A group's name (one line) and details (several lines), each with its error under it: the app's
 * own check (a resource key) or the server's 422 text, shown as it comes.
 */
@Composable
fun GroupFormFields(
    name: String,
    details: String,
    fieldErrors: Map<String, String>,
    onNameChange: (String) -> Unit,
    onDetailsChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val nameError = fieldErrors["name"]?.getErrorMessage()
    val detailsError = fieldErrors["details"]?.getErrorMessage()
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Dimens.spaceMd)) {
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text(stringResource(Res.string.group_name)) },
            singleLine = true,
            enabled = enabled,
            isError = nameError != null,
            supportingText = nameError?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            shape = RoundedCornerShape(Dimens.cornerRadius),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = details,
            onValueChange = onDetailsChange,
            label = { Text(stringResource(Res.string.group_details)) },
            minLines = 4,
            enabled = enabled,
            isError = detailsError != null,
            supportingText = detailsError?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            shape = RoundedCornerShape(Dimens.cornerRadius),
            modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp)
        )
    }
}
