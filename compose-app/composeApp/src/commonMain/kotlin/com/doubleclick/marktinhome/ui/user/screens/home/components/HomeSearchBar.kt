package com.doubleclick.marktinhome.ui.user.screens.home.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.open_categories
import com.doubleclick.marktinhome.generated.resources.search_hint
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import dev.glint.compose.surface.GlassState
import dev.glint.compose.surface.liquidGlass
import org.jetbrains.compose.resources.stringResource

/**
 * Menu button and search bar, both liquid glass over the ad slider behind them. Glint falls back
 * by itself where the shaders are not available (before Android 13).
 */
@Composable
fun HomeSearchBar(
    glass: GlassState,
    onMenu: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val menuDescription = stringResource(Res.string.open_categories)
    val searchDescription = stringResource(Res.string.search_hint)
    Row(
        modifier.fillMaxWidth().padding(Dimens.screenPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(48.dp)
                .liquidGlass(glass, CircleShape)
                .semantics { contentDescription = menuDescription }
                .clickable(role = Role.Button, onClick = onMenu),
            contentAlignment = Alignment.Center
        ) { Icon(AppIcons.OpenNavigation, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface) }
        Row(
            Modifier
                .padding(start = Dimens.spaceSm)
                .weight(1f)
                .height(48.dp)
                .liquidGlass(glass, RoundedCornerShape(24.dp))
                .semantics { contentDescription = searchDescription }
                .clickable(role = Role.Button, onClick = onSearch)
                .padding(horizontal = Dimens.spaceLg),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(AppIcons.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
            Text(
                stringResource(Res.string.search_hint),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = Dimens.spaceSm)
            )
        }
    }
}
