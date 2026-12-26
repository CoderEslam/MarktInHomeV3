package com.doubleclick.marktinhome.core.navigation

import androidx.compose.runtime.Composable

/**
 * Takes the system back (Android's back key or gesture) while [enabled], so a screen can handle it
 * itself (a step back in a multi-step form) instead of the navigator closing it.
 * Android: `androidx.activity.compose.BackHandler`.
 */
@Composable
expect fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit)
