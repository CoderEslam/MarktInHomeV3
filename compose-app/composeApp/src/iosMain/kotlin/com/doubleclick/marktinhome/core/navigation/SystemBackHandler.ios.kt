package com.doubleclick.marktinhome.core.navigation

import androidx.compose.runtime.Composable

/** iOS has no system back button: nothing to take. */
@Composable
actual fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit) = Unit
