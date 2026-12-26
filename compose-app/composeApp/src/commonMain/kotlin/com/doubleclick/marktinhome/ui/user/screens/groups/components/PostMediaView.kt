package com.doubleclick.marktinhome.ui.user.screens.groups.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.doubleclick.domain.model.group.PostMedia
import com.doubleclick.domain.model.group.PostMediaType
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.chat_open_photo
import com.doubleclick.marktinhome.generated.resources.chat_play_video
import com.doubleclick.marktinhome.generated.resources.image_position
import com.doubleclick.marktinhome.generated.resources.message_preview_photo
import com.doubleclick.marktinhome.generated.resources.message_preview_video
import com.doubleclick.marktinhome.generated.resources.post_media_unknown
import com.doubleclick.marktinhome.generated.resources.post_photo_counter
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.RemoteImage
import org.jetbrains.compose.resources.stringResource

/**
 * A post's media, full width: one photo; 2 to 10 photos as a pager with "1/3" and dots; or a video
 * under a play icon. With [videoFrame] (the post page) the video shows its first frame (Coil's video
 * decoder on Android, which downloads the file); without it (the feed) a dark placeholder labelled
 * "Video" stands in and nothing is fetched. A photo opens [onOpenImage], the video [onOpenVideo]. Media of a type this app does not know is never drawn as a photo: it gets a line
 * of text instead.
 */
@Composable
fun PostMediaView(
    media: List<PostMedia>,
    onOpenImage: (String) -> Unit,
    onOpenVideo: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    videoFrame: Boolean = false
) {
    val video = media.firstOrNull { it.type == PostMediaType.VIDEO }
    val photos = media.filter { it.type == PostMediaType.IMAGE }
    val hasUnknown = media.any { it.type == PostMediaType.UNKNOWN }
    if (video == null && photos.isEmpty() && !hasUnknown) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
        when {
            video != null -> VideoFrame(video.url, showFrame = videoFrame, onClick = { onOpenVideo(video.url) }, enabled = enabled)
            photos.size == 1 -> {
                val url = photos.single().url
                RemoteImage(
                    url = url,
                    contentDescription = stringResource(Res.string.message_preview_photo),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(PHOTO_RATIO)
                        .clickable(enabled = enabled, role = Role.Image, onClickLabel = stringResource(Res.string.chat_open_photo)) { onOpenImage(url) }
                )
            }
            photos.size > 1 -> PhotoPager(photos.map { it.url }, onOpenImage, enabled)
        }
        if (hasUnknown) {
            Text(
                stringResource(Res.string.post_media_unknown),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Dimens.screenPadding)
            )
        }
    }
}

@Composable
private fun PhotoPager(urls: List<String>, onOpenImage: (String) -> Unit, enabled: Boolean) {
    val pagerState = rememberPagerState { urls.size }
    val openLabel = stringResource(Res.string.chat_open_photo)
    Box(Modifier.fillMaxWidth().aspectRatio(PHOTO_RATIO)) {
        HorizontalPager(pagerState, Modifier.fillMaxSize()) { page ->
            RemoteImage(
                url = urls[page],
                contentDescription = stringResource(Res.string.image_position, page + 1, urls.size),
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(enabled = enabled, role = Role.Image, onClickLabel = openLabel) { onOpenImage(urls[page]) }
            )
        }
        // "1/3" in a corner, decorative: each page's description already says which photo it is.
        Text(
            stringResource(Res.string.post_photo_counter, pagerState.currentPage + 1, urls.size),
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(Dimens.spaceSm)
                .clip(RoundedCornerShape(Dimens.spaceMd))
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = Dimens.spaceSm, vertical = 2.dp)
        )
        Row(
            Modifier.align(Alignment.BottomCenter).padding(Dimens.spaceSm),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            repeat(urls.size) { index ->
                Box(
                    Modifier.size(7.dp).clip(CircleShape).background(
                        if (index == pagerState.currentPage) Color.White else Color.White.copy(alpha = 0.45f)
                    )
                )
            }
        }
    }
}

@Composable
private fun VideoFrame(url: String, showFrame: Boolean, onClick: () -> Unit, enabled: Boolean) {
    val playLabel = stringResource(Res.string.chat_play_video)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(VIDEO_RATIO)
            .background(Color.Black)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = playLabel, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (showFrame) RemoteImage(url = url, modifier = Modifier.fillMaxSize())
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
            Icon(
                AppIcons.Play,
                contentDescription = playLabel,
                tint = Color.White,
                modifier = Modifier
                    .size(56.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                    .padding(14.dp)
            )
            if (!showFrame) {
                Text(stringResource(Res.string.message_preview_video), style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
        }
    }
}

private const val PHOTO_RATIO = 1f
private const val VIDEO_RATIO = 16f / 9f
