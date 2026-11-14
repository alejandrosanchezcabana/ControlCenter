package dev.controlcenter.launcher.clock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.controlcenter.launcher.R
import dev.controlcenter.launcher.style.ClockStyle
import java.util.Locale

/** What the header shows for weather. */
sealed interface WeatherUi {
    data object Hidden : WeatherUi
    data object NeedsPermission : WeatherUi
    data class Ready(val temperature: Int, val label: Int) : WeatherUi
}

/** Taps and long-press handlers for the header's parts. */
class HeaderActions(
    val onClock: () -> Unit,
    val onCalendar: () -> Unit,
    val onWeather: () -> Unit,
    val onEnableWeather: () -> Unit,
    /** Long-press anywhere on the header: open the style picker. */
    val onLongPress: () -> Unit,
)

/**
 * Clock (tap: clock app), date (tap: calendar) and current weather (tap: weather app),
 * laid out per [style]. Replaces Google's At a Glance.
 */
@Composable
fun ClockHeader(
    style: ClockStyle,
    weather: WeatherUi,
    actions: HeaderActions,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val now = rememberCurrentTime()
    val locale = LocalConfiguration.current.locales[0]
    val is24h = DateFormat.is24HourFormat(context)
    val parts = HeaderParts(
        time = DateFormat.format(if (is24h) "HH:mm" else "h:mm", now).toString(),
        hours = DateFormat.format(if (is24h) "HH" else "h", now).toString(),
        minutes = DateFormat.format("mm", now).toString(),
        longDate = longDate(locale, now),
        shortDate = DateFormat.format(
            remember(locale) { DateFormat.getBestDateTimePattern(locale, "EEEEdMMM") },
            now,
        ).toString(),
    )
    val padded = modifier.padding(horizontal = 24.dp, vertical = 16.dp)

    when (style) {
        ClockStyle.Classic -> Column(padded) {
            Part(parts.time, actions.onClock, R.string.clock_label, actions, fontSize = 64.sp, weight = FontWeight.Light)
            Part(parts.longDate, actions.onCalendar, R.string.calendar_label, actions, fontSize = 18.sp, secondary = true)
            WeatherPart(weather, actions, fontSize = 18.sp)
        }
        ClockStyle.Bold -> Column(padded) {
            Part(parts.time, actions.onClock, R.string.clock_label, actions, fontSize = 92.sp, weight = FontWeight.Bold, letterSpacing = (-2).sp)
            Part(parts.longDate, actions.onCalendar, R.string.calendar_label, actions, fontSize = 18.sp, weight = FontWeight.Medium)
            WeatherPart(weather, actions, fontSize = 18.sp)
        }
        ClockStyle.Stacked -> Column(padded) {
            Part(parts.hours, actions.onClock, R.string.clock_label, actions, fontSize = 84.sp, weight = FontWeight.Thin, lineHeight = 80.sp)
            Part(parts.minutes, actions.onClock, R.string.clock_label, actions, fontSize = 84.sp, weight = FontWeight.Thin, lineHeight = 80.sp)
            Part(parts.longDate, actions.onCalendar, R.string.calendar_label, actions, fontSize = 18.sp, secondary = true)
            WeatherPart(weather, actions, fontSize = 18.sp)
        }
        ClockStyle.Centered -> Column(padded.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Part(parts.time, actions.onClock, R.string.clock_label, actions, fontSize = 56.sp, weight = FontWeight.ExtraLight)
            Part(parts.longDate, actions.onCalendar, R.string.calendar_label, actions, fontSize = 16.sp, secondary = true, center = true)
            WeatherPart(weather, actions, fontSize = 16.sp, center = true)
        }
        ClockStyle.Compact -> Row(
            padded,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            // One line: the date gives way (ellipsis) before time or weather wrap.
            Part(
                parts.time, actions.onClock, R.string.clock_label, actions,
                fontSize = 30.sp, weight = FontWeight.Medium, singleLine = true,
            )
            Part(
                parts.shortDate, actions.onCalendar, R.string.calendar_label, actions,
                fontSize = 16.sp, secondary = true, singleLine = true,
                modifier = Modifier.weight(1f, fill = false),
            )
            WeatherPart(weather, actions, fontSize = 16.sp, temperatureOnly = true, singleLine = true)
        }
        ClockStyle.Industrial -> Column(padded) {
            DotMatrixText(parts.time, Modifier.headerClick(actions.onClock, R.string.clock_label, actions))
            Spacer(Modifier.height(14.dp))
            TickRule()
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AccentDot()
                Spacer(Modifier.width(10.dp))
                Part(
                    parts.shortDate.uppercase(locale), actions.onCalendar, R.string.calendar_label, actions,
                    fontSize = 14.sp, secondary = true, singleLine = true,
                    fontFamily = FontFamily.Monospace, letterSpacing = INDUSTRIAL_TRACKING,
                )
            }
            Spacer(Modifier.height(2.dp))
            Row {
                // Lines up with the date, past the accent dot.
                Spacer(Modifier.width(17.dp))
                WeatherPart(weather, actions, fontSize = 14.sp, singleLine = true, industrial = true)
            }
        }
    }
}

/** Letter spacing for the Industrial style's small monospace capitals. */
private val INDUSTRIAL_TRACKING = 2.sp

private class HeaderParts(
    val time: String,
    val hours: String,
    val minutes: String,
    val longDate: String,
    val shortDate: String,
)

/** English gets "Saturday 14th of November"; other languages their own long form. */
@Composable
private fun longDate(locale: Locale, now: Long): String {
    val pattern = remember(locale) { DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM") }
    return if (locale.language == "en") {
        DateText.english(
            weekday = DateFormat.format("EEEE", now).toString(),
            day = DateFormat.format("d", now).toString().toInt(),
            month = DateFormat.format("MMMM", now).toString(),
        )
    } else {
        DateFormat.format(pattern, now).toString()
    }
}

@Composable
private fun WeatherPart(
    weather: WeatherUi,
    actions: HeaderActions,
    fontSize: TextUnit,
    center: Boolean = false,
    temperatureOnly: Boolean = false,
    singleLine: Boolean = false,
    industrial: Boolean = false,
) {
    val locale = LocalConfiguration.current.locales[0]
    val caps: (String) -> String = { if (industrial) it.uppercase(locale) else it }
    val family = if (industrial) FontFamily.Monospace else null
    val spacing = if (industrial) INDUSTRIAL_TRACKING else TextUnit.Unspecified
    when (weather) {
        WeatherUi.Hidden -> Unit
        WeatherUi.NeedsPermission -> Part(
            text = caps(stringResource(if (temperatureOnly) R.string.weather_label else R.string.weather_enable)),
            onClick = actions.onEnableWeather,
            onClickLabel = R.string.weather_enable,
            actions = actions,
            fontSize = fontSize,
            secondary = true,
            center = center,
            singleLine = singleLine,
            fontFamily = family,
            letterSpacing = spacing,
        )
        is WeatherUi.Ready -> Part(
            text = caps(
                if (temperatureOnly) {
                    stringResource(R.string.weather_temperature, weather.temperature)
                } else {
                    stringResource(R.string.weather_summary, weather.temperature, stringResource(weather.label))
                },
            ),
            onClick = actions.onWeather,
            onClickLabel = R.string.weather_label,
            actions = actions,
            fontSize = fontSize,
            secondary = true,
            center = center,
            singleLine = singleLine,
            fontFamily = family,
            letterSpacing = spacing,
        )
    }
}

@Composable
private fun Part(
    text: String,
    onClick: () -> Unit,
    @StringRes onClickLabel: Int,
    actions: HeaderActions,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Normal,
    secondary: Boolean = false,
    center: Boolean = false,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    lineHeight: TextUnit = TextUnit.Unspecified,
    singleLine: Boolean = false,
    fontFamily: FontFamily? = null,
) {
    val color = LocalContentColor.current
    Text(
        text = text,
        fontSize = fontSize,
        fontFamily = fontFamily,
        fontWeight = weight,
        letterSpacing = letterSpacing,
        lineHeight = lineHeight,
        textAlign = if (center) TextAlign.Center else null,
        color = if (secondary) color.copy(alpha = 0.85f) else color,
        maxLines = if (singleLine) 1 else Int.MAX_VALUE,
        softWrap = !singleLine,
        overflow = if (singleLine) TextOverflow.Ellipsis else TextOverflow.Clip,
        modifier = modifier.headerClick(onClick, onClickLabel, actions),
    )
}

/** Tap runs [onClick]; long-press opens the style picker. combinedClickable already vibrates. */
@Composable
private fun Modifier.headerClick(onClick: () -> Unit, @StringRes label: Int, actions: HeaderActions): Modifier =
    combinedClickable(
        onClickLabel = stringResource(label),
        onLongClickLabel = stringResource(R.string.style_change),
        onLongClick = actions.onLongPress,
        onClick = onClick,
    )

/**
 * Current time in millis, updated on every minute tick, time or zone change, and on resume
 * (ticks aren't delivered while the screen is off).
 */
@Composable
private fun rememberCurrentTime(): Long {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { now = System.currentTimeMillis() }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                now = System.currentTimeMillis()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return now
}
