package dev.controlcenter.launcher.clock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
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
        weekday = DateFormat.format("EEEE", now).toString(),
        dayMonth = dayMonth(locale, now),
        hour = DateFormat.format("H", now).toString().toInt(),
        shortDate = DateFormat.format(
            remember(locale) { DateFormat.getBestDateTimePattern(locale, "EEEEdMMM") },
            now,
        ).toString(),
    )
    val padded = modifier.padding(horizontal = 24.dp, vertical = 16.dp)

    when (style) {
        ClockStyle.Classic -> Column(padded) {
            Part(parts.time, actions.onClock, R.string.clock_label, actions, fontSize = 64.sp, weight = FontWeight.Light)
            Part(parts.longDate, actions.onCalendar, R.string.calendar_label, actions, fontSize = 18.sp, alpha = SECONDARY_ALPHA)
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
            Part(parts.longDate, actions.onCalendar, R.string.calendar_label, actions, fontSize = 18.sp, alpha = SECONDARY_ALPHA)
            WeatherPart(weather, actions, fontSize = 18.sp)
        }
        ClockStyle.Centered -> Column(padded.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Part(parts.time, actions.onClock, R.string.clock_label, actions, fontSize = 56.sp, weight = FontWeight.ExtraLight)
            Part(parts.longDate, actions.onCalendar, R.string.calendar_label, actions, fontSize = 16.sp, alpha = SECONDARY_ALPHA, center = true)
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
                fontSize = 16.sp, alpha = SECONDARY_ALPHA, singleLine = true,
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
                    parts.longDate.uppercase(locale), actions.onCalendar, R.string.calendar_label, actions,
                    fontSize = 14.sp, alpha = SECONDARY_ALPHA, singleLine = true,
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
        ClockStyle.Transit -> Column(padded) {
            Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                DotMatrixText(
                    parts.time, Modifier.headerClick(actions.onClock, R.string.clock_label, actions),
                    pitch = 6.dp, accentColon = true,
                )
                Spacer(Modifier.width(14.dp))
                Box(
                    Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(LocalContentColor.current.copy(alpha = 0.3f)),
                )
                Spacer(Modifier.width(13.dp))
                Readout(parts, weather, actions, locale, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            TickRule()
        }
        ClockStyle.Hud -> Column(padded) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DotMatrixText(
                    parts.time,
                    Modifier
                        .headerClick(actions.onClock, R.string.clock_label, actions)
                        .viewfinder(LocalContentColor.current.copy(alpha = 0.5f))
                        .padding(8.dp),
                    pitch = 6.dp, square = true,
                )
                Spacer(Modifier.width(16.dp))
                Readout(parts, weather, actions, locale, Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            DayBar(parts.hour, Modifier.clearAndSetSemantics {})
            Spacer(Modifier.height(6.dp))
            DayBarLabels(locale)
        }
        ClockStyle.Board -> Column(padded) {
            Row {
                DotMatrixText(
                    parts.time, Modifier.headerClick(actions.onClock, R.string.clock_label, actions),
                    pitch = BOARD_PITCH, accentColon = true,
                )
                // The leader joins time and temperature; with no temperature there's nothing to join.
                if (weather is WeatherUi.Ready) {
                    DotLeader(BOARD_PITCH, Modifier.weight(1f))
                    DotMatrixText(
                        stringResource(R.string.weather_temperature, weather.temperature),
                        Modifier.headerClick(actions.onWeather, R.string.weather_label, actions),
                        pitch = BOARD_PITCH,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Part(
                    parts.longDate.uppercase(locale), actions.onCalendar, R.string.calendar_label, actions,
                    fontSize = READOUT_SIZE, alpha = SECONDARY_ALPHA, singleLine = true, lineHeight = READOUT_LINE,
                    fontFamily = FontFamily.Monospace, letterSpacing = INDUSTRIAL_TRACKING,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                WeatherPart(
                    weather, actions, fontSize = READOUT_SIZE, singleLine = true, industrial = true,
                    alpha = READOUT_WEATHER_ALPHA, conditionOnly = true, lineHeight = READOUT_LINE,
                )
            }
        }
    }
}

private val BOARD_PITCH = 5.dp

/** Weekday, date and weather on three short lines, for the Transit and HUD styles. */
@Composable
private fun Readout(
    parts: HeaderParts,
    weather: WeatherUi,
    actions: HeaderActions,
    locale: Locale,
    modifier: Modifier = Modifier,
) {
    val color = LocalContentColor.current
    Column(modifier) {
        // Weekday and date are one calendar target, one TalkBack stop.
        Column(Modifier.headerClick(actions.onCalendar, R.string.calendar_label, actions)) {
            listOf(parts.weekday, parts.dayMonth).forEach { line ->
                Text(
                    text = line.uppercase(locale),
                    fontSize = READOUT_SIZE,
                    lineHeight = READOUT_LINE,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = INDUSTRIAL_TRACKING,
                    color = color.copy(alpha = color.alpha * SECONDARY_ALPHA),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        WeatherPart(
            weather, actions, fontSize = READOUT_SIZE, singleLine = true, industrial = true,
            alpha = READOUT_WEATHER_ALPHA, lineHeight = READOUT_LINE,
        )
    }
}

/** 00, 06, 12, 18 and 24 under a [DayBar], each at the start of its hour (24 at the end). */
@Composable
private fun DayBarLabels(locale: Locale) {
    val color = LocalContentColor.current.copy(alpha = 0.6f)
    val gap = with(LocalDensity.current) { DAY_BAR_GAP.toPx() }
    val hours = listOf(0, 6, 12, 18, 24)
    Layout(
        content = {
            hours.forEach { hour ->
                Text(
                    String.format(locale, "%02d", hour),
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp,
                    color = color,
                    maxLines = 1,
                )
            }
        },
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0)) }
        val width = constraints.maxWidth
        layout(width, placeables.maxOf { it.height }) {
            placeables.forEachIndexed { i, placeable ->
                val start = dayBarOffset(hours[i], width.toFloat(), gap).toInt()
                // place, not placeRelative: the bar runs left to right in every language.
                placeable.place(start.coerceAtMost(width - placeable.width), 0)
            }
        }
    }
}

/** Letter spacing for the Industrial style's small monospace capitals. */
private val INDUSTRIAL_TRACKING = 2.sp

/** Opacity of secondary header text (date, weather). */
private const val SECONDARY_ALPHA = 0.85f

/** Opacity of the weather line in the urban styles' readouts, one step below the date. */
private const val READOUT_WEATHER_ALPHA = 0.6f

private val READOUT_SIZE = 12.sp
private val READOUT_LINE = 14.sp

private class HeaderParts(
    val time: String,
    val hours: String,
    val minutes: String,
    val longDate: String,
    val shortDate: String,
    val weekday: String,
    /** The date without its weekday: "14th of November" in English. */
    val dayMonth: String,
    /** Hour of the day, 0-23, whatever the 12/24-hour setting. */
    val hour: Int,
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

/** English gets "14th of November"; other languages their own day-and-month form. */
@Composable
private fun dayMonth(locale: Locale, now: Long): String {
    val pattern = remember(locale) { DateFormat.getBestDateTimePattern(locale, "dMMMM") }
    return if (locale.language == "en") {
        DateText.englishDayMonth(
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
    alpha: Float = SECONDARY_ALPHA,
    lineHeight: TextUnit = TextUnit.Unspecified,
    /** Only the condition ("Cloudy"), for styles that draw the temperature themselves. */
    conditionOnly: Boolean = false,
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
            alpha = alpha,
            center = center,
            singleLine = singleLine,
            fontFamily = family,
            letterSpacing = spacing,
            lineHeight = lineHeight,
        )
        is WeatherUi.Ready -> Part(
            text = caps(
                if (temperatureOnly) {
                    stringResource(R.string.weather_temperature, weather.temperature)
                } else if (conditionOnly) {
                    stringResource(weather.label)
                } else {
                    stringResource(R.string.weather_summary, weather.temperature, stringResource(weather.label))
                },
            ),
            onClick = actions.onWeather,
            onClickLabel = R.string.weather_label,
            actions = actions,
            fontSize = fontSize,
            alpha = alpha,
            center = center,
            singleLine = singleLine,
            fontFamily = family,
            letterSpacing = spacing,
            lineHeight = lineHeight,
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
    alpha: Float = 1f,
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
        color = color.copy(alpha = color.alpha * alpha),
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
