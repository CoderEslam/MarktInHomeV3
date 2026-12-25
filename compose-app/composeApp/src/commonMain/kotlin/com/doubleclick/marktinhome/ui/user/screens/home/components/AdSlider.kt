package com.doubleclick.marktinhome.ui.user.screens.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.doubleclick.domain.model.catalog.Ad
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.RemoteImage
import kotlinx.coroutines.delay

private const val AUTO_ADVANCE_MS = 4_000L

/** Ads in a pager that moves on by itself every 4 s (and waits while the user is dragging). */
@Composable
fun AdSlider(ads: List<Ad>, modifier: Modifier = Modifier) {
    if (ads.isEmpty()) {
        Box(modifier.fillMaxWidth().height(AD_HEIGHT).background(MaterialTheme.colorScheme.surfaceVariant))
        return
    }
    val pagerState = rememberPagerState { ads.size }
    LaunchedEffect(ads.size) {
        if (ads.size < 2) return@LaunchedEffect
        while (true) {
            delay(AUTO_ADVANCE_MS)
            if (!pagerState.isScrollInProgress) {
                pagerState.animateScrollToPage((pagerState.currentPage + 1) % ads.size)
            }
        }
    }
    HorizontalPager(pagerState, modifier.fillMaxWidth().height(AD_HEIGHT)) { page ->
        val ad = ads[page]
        Box(Modifier.fillMaxSize()) {
            RemoteImage(ad.imageUrl, Modifier.fillMaxSize(), contentDescription = ad.text)
            ad.text?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .background(Color.Black.copy(alpha = 0.35f))
                        .fillMaxWidth()
                        .padding(Dimens.spaceMd)
                )
            }
        }
    }
}

private val AD_HEIGHT = 220.dp
