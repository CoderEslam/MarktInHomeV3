package com.doubleclick.marktinhome.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.core.screen.Screen
import com.doubleclick.marktinhome.core.session.rememberLogout
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.home_title
import com.doubleclick.marktinhome.generated.resources.log_out
import com.doubleclick.marktinhome.theme.Dimens
import org.jetbrains.compose.resources.stringResource

/**
 * Placeholder for the signed-in app; Task 4 replaces it with the real home. The log out button is
 * temporary too (local only, no API call): the real logout UI comes in Task 9.
 */
class MainScreen : Screen {
    @Composable
    override fun Content() {
        val logout = rememberLogout()
        Column(
            modifier = Modifier.fillMaxSize().padding(Dimens.screenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.spaceXl, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(stringResource(Res.string.home_title), style = MaterialTheme.typography.headlineLarge)
            OutlinedButton(onClick = logout) { Text(stringResource(Res.string.log_out)) }
        }
    }
}
