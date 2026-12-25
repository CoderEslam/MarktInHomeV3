package com.doubleclick.marktinhome.core.extension

import androidx.compose.runtime.Composable
import com.doubleclick.domain.ServerMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.allStringResources
import com.doubleclick.marktinhome.generated.resources.server_error_or_internet_connection_problem
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.InternalResourceApi
import org.jetbrains.compose.resources.stringResource

/**
 * The text to show for a [com.doubleclick.domain.RequestState.Error] message. Order: a string
 * resource named like the key, then backend text marked with [ServerMessage], then (for errors) the
 * generic text instead of a raw body. [stringFor] looks a key up in the resources.
 */
fun String.resolveErrorMessage(
    isError: Boolean,
    generic: String,
    stringFor: (String) -> String?
): String {
    stringFor(this)?.let { return it }
    ServerMessage.unwrap(this)?.let { return it }
    return if (isError) generic else this
}

@OptIn(InternalResourceApi::class, ExperimentalResourceApi::class)
@Composable
fun String.getErrorMessage(isError: Boolean = false): String {
    // Every message key is also the name of a string resource, so resolve it directly.
    val resource = Res.allStringResources[this]
    val generic = stringResource(Res.string.server_error_or_internet_connection_problem)
    val resolved = resource?.let { stringResource(it) }
    return resolveErrorMessage(isError, generic) { resolved }
}
