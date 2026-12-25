package com.doubleclick.marktinhome.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.doubleclick.marktinhome.theme.Dimens

/** Recent-search chips (Home and Search). */
@Composable
fun RecentSearchRow(searches: List<String>, onSearch: (String) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    LazyRow(
        modifier,
        contentPadding = PaddingValues(horizontal = Dimens.screenPadding),
        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)
    ) {
        items(searches) { search ->
            AssistChip(onClick = { onSearch(search) }, enabled = enabled, label = { Text(search) })
        }
    }
}
