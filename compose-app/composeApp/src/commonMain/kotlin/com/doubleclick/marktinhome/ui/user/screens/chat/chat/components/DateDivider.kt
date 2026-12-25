package com.doubleclick.marktinhome.ui.user.screens.chat.chat.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.chat_today
import com.doubleclick.marktinhome.generated.resources.chat_yesterday
import com.doubleclick.marktinhome.theme.Dimens
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Instant

/** The day above that day's messages: "Today", "Yesterday" or `yyyy-MM-dd`. */
@Composable
fun DateDivider(day: LocalDate, modifier: Modifier = Modifier) {
    val today = Clock.System.now().toLocalDateTime(TimeZoneContext.System.currentTimeZone()).date
    val label = when (day) {
        today -> stringResource(Res.string.chat_today)
        today.minus(DatePeriod(days = 1)) -> stringResource(Res.string.chat_yesterday)
        else -> day.toString()
    }
    Box(modifier.fillMaxWidth().padding(vertical = Dimens.spaceSm), contentAlignment = Alignment.Center) {
        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(50)) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Dimens.spaceMd, vertical = Dimens.spaceXs)
            )
        }
    }
}

/** The local day of a message time (the backend's UTC `yyyy-MM-dd'T'HH:mm:ss.SSS'Z'`); null when it is not a date. */
fun chatDay(iso: String, zone: TimeZone = TimeZoneContext.System.currentTimeZone()): LocalDate? =
    try {
        Instant.parse(iso).toLocalDateTime(zone).date
    } catch (_: IllegalArgumentException) {
        null
    }
