package com.doubleclick.marktinhome.ui.start

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import dev.glint.compose.background.aurora
import dev.glint.compose.text.TypewriterText

/**
 * Placeholder root screen (the Glint aurora from the scaffold). Replaced by the real routing screen,
 * which sends the user to Main / Onboarding / Login from `sessionDestination(...)`.
 */
class StartScreen : Screen {
    @Composable
    override fun Content() {
        Box(Modifier.fillMaxSize().aurora(), contentAlignment = Alignment.Center) {
            TypewriterText("MarktInHome", style = TextStyle(color = Color.White, fontSize = 32.sp))
        }
    }
}
