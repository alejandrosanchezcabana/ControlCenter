package dev.controlcenter.launcher.clock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.controlcenter.launcher.R

/** What the header shows for weather. */
sealed interface WeatherUi {
    data object Hidden : WeatherUi
    data object NeedsPermission : WeatherUi
    data class Ready(val temperature: Int, val label: Int) : WeatherUi
}

/**
 * Big clock (tap: clock app), the date (tap: calendar) and the current weather
 * (tap: weather app). Replaces Google's At a Glance.
 */
@Composable
fun ClockHeader(
    weather: WeatherUi,
    onClock: () -> Unit,
    onCalendar: () -> Unit,
    onWeather: () -> Unit,
    onEnableWeather: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val now = rememberCurrentTime()
    val locale = LocalConfiguration.current.locales[0]
    val timePattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
    // English gets "Saturday 14th of November"; other languages their own long form.
    val datePattern = remember(locale) { DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM") }
    val dateText = if (locale.language == "en") {
        DateText.english(
            weekday = DateFormat.format("EEEE", now).toString(),
            day = DateFormat.format("d", now).toString().toInt(),
            month = DateFormat.format("MMMM", now).toString(),
        )
    } else {
        DateFormat.format(datePattern, now).toString()
    }
    val secondary = LocalContentColor.current.copy(alpha = 0.85f)

    Column(modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
        Text(
            text = DateFormat.format(timePattern, now).toString(),
            fontSize = 64.sp,
            fontWeight = FontWeight.Light,
            modifier = Modifier.clickable(onClickLabel = stringResource(R.string.clock_label), onClick = onClock),
        )
        // Date and weather on separate lines: the long English date leaves no room for both.
        Text(
            text = dateText,
            fontSize = 18.sp,
            color = secondary,
            modifier = Modifier.clickable(onClickLabel = stringResource(R.string.calendar_label), onClick = onCalendar),
        )
        when (weather) {
            WeatherUi.Hidden -> Unit
            WeatherUi.NeedsPermission -> WeatherText(stringResource(R.string.weather_enable), onEnableWeather)
            is WeatherUi.Ready -> WeatherText(
                stringResource(R.string.weather_summary, weather.temperature, stringResource(weather.label)),
                onWeather,
            )
        }
    }
}

@Composable
private fun WeatherText(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        fontSize = 18.sp,
        color = LocalContentColor.current.copy(alpha = 0.85f),
        modifier = Modifier.clickable(onClickLabel = stringResource(R.string.weather_label), onClick = onClick),
    )
}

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
