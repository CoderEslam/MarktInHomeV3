package com.doubleclick.marktinhome

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.Navigator
import dev.glint.compose.background.aurora
import dev.glint.compose.text.TypewriterText

@Composable
fun App() {
    Navigator(SplashPlaceholderScreen())
}

// Temporary screen proving Voyager and Glint work; replaced by the real splash later.
class SplashPlaceholderScreen : Screen {
    @Composable
    override fun Content() {
        Box(Modifier.fillMaxSize().aurora(), contentAlignment = Alignment.Center) {
            TypewriterText("MarktInHome", style = TextStyle(color = Color.White, fontSize = 32.sp))
        }
    }
}
