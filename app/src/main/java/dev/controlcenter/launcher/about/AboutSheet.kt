package dev.controlcenter.launcher.about

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.controlcenter.launcher.BuildConfig
import dev.controlcenter.launcher.R
import dev.controlcenter.launcher.style.LocalLook
import dev.controlcenter.launcher.style.cased
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val REPO_URL = "https://github.com/alejandrosanchezcabana/ControlCenter"
private const val OPEN_METEO_URL = "https://open-meteo.com/"

/** Libraries in the app, all Apache License 2.0. */
private val LIBRARIES = listOf(
    "AndroidX and Jetpack Compose (The Android Open Source Project)",
    "Kotlin, kotlinx.coroutines and JetBrains annotations (JetBrains)",
    "Coil (Coil Contributors)",
    "OkHttp and Okio (Square)",
    "Guava ListenableFuture and Error Prone annotations (Google)",
    "JSpecify (The JSpecify Authors)",
)

/**
 * Which build is installed, whether the launcher is the default home and when news and weather last
 * loaded, plus credits and open-source licenses (a second view in the same sheet).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSheet(
    newsLoadedAt: Long?,
    weatherLoadedAt: Long?,
    isDefaultHome: Boolean,
    onSetDefaultHome: () -> Unit,
    onHomeSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    var showLicenses by rememberSaveable { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        // Each view starts at its top: the licenses link sits at the bottom of the overview.
        val scroll = key(showLicenses) { rememberScrollState() }
        Column(
            Modifier
                .verticalScroll(scroll)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            if (showLicenses) {
                Licenses(onBack = { showLicenses = false })
            } else {
                Overview(newsLoadedAt, weatherLoadedAt, isDefaultHome, onSetDefaultHome, onHomeSettings) {
                    showLicenses = true
                }
            }
        }
    }
}

@Composable
private fun Overview(
    newsLoadedAt: Long?,
    weatherLoadedAt: Long?,
    isDefaultHome: Boolean,
    onSetDefaultHome: () -> Unit,
    onHomeSettings: () -> Unit,
    onLicenses: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val openUrl = { url: String ->
        // AndroidUriHandler turns a missing browser into IllegalArgumentException.
        try {
            uriHandler.openUri(url)
        } catch (_: IllegalArgumentException) {
        }
    }
    Title(stringResource(R.string.about_title))
    Value(
        stringResource(R.string.about_version),
        stringResource(R.string.about_version_value, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE.toString()),
    )
    Value(
        stringResource(R.string.about_built_from),
        stringResource(R.string.about_built_from_value, BuildConfig.GIT_COMMIT, commitDate(BuildConfig.GIT_COMMIT_TIME)),
    )

    Header(stringResource(R.string.about_status))
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Label(stringResource(R.string.about_default_home))
            Body(cased(stringResource(if (isDefaultHome) R.string.about_yes else R.string.about_no)))
        }
        TextButton(onClick = if (isDefaultHome) onHomeSettings else onSetDefaultHome) {
            Text(
                cased(stringResource(if (isDefaultHome) R.string.about_change else R.string.about_set)),
                letterSpacing = LocalLook.current.letterSpacing,
            )
        }
    }
    Value(stringResource(R.string.about_news_loaded), ago(newsLoadedAt, stringResource(R.string.about_never)))
    Value(
        stringResource(R.string.about_weather_loaded),
        ago(weatherLoadedAt, stringResource(R.string.about_not_since_start)),
    )

    Header(stringResource(R.string.about_credits))
    Link(stringResource(R.string.about_weather_credit)) { openUrl(OPEN_METEO_URL) }
    Note(stringResource(R.string.about_news_credit))
    Link(stringResource(R.string.about_source)) { openUrl(REPO_URL) }
    Link(stringResource(R.string.about_licenses), onClick = onLicenses)
}

@Composable
private fun Licenses(onBack: () -> Unit) {
    val resources = LocalResources.current
    val licenseText by produceState<String?>(null, resources) {
        value = withContext(Dispatchers.IO) {
            resources.openRawResource(R.raw.apache_license_2_0).bufferedReader().use { it.readText() }
        }
    }
    TextButton(onClick = onBack, modifier = Modifier.padding(horizontal = 12.dp)) {
        Text("‹ " + cased(stringResource(R.string.about_title)), letterSpacing = LocalLook.current.letterSpacing)
    }
    Title(stringResource(R.string.about_licenses))
    Note(stringResource(R.string.about_licenses_intro))
    LIBRARIES.forEach { Note("• $it") }
    Note(stringResource(R.string.about_mpl_note))
    licenseText?.let {
        Text(
            text = it.trimIndent().trim(),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
        )
    }
}

/** "5 minutes ago" style ("Just now" under a minute, not "0 minutes ago"), or [none] when it hasn't happened. */
@Composable
private fun ago(time: Long?, none: String): String {
    if (time == null) return none
    val now = System.currentTimeMillis()
    if (now - time < DateUtils.MINUTE_IN_MILLIS) return stringResource(R.string.about_just_now)
    return DateUtils.getRelativeTimeSpanString(time, now, DateUtils.MINUTE_IN_MILLIS).toString()
}

@Composable
private fun commitDate(epochSeconds: Long): String {
    if (epochSeconds <= 0) return "?"
    val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(LocalConfiguration.current.locales[0])
    return Instant.ofEpochSecond(epochSeconds).atZone(ZoneId.systemDefault()).format(formatter)
}

@Composable
private fun Title(text: String) {
    Text(
        text = cased(text),
        style = MaterialTheme.typography.titleMedium,
        letterSpacing = LocalLook.current.letterSpacing,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )
}

@Composable
private fun Header(text: String) {
    Text(
        text = cased(text),
        style = MaterialTheme.typography.labelLarge,
        letterSpacing = LocalLook.current.letterSpacing,
        color = LocalContentColor.current.copy(alpha = 0.6f),
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun Label(text: String) {
    Text(
        text = cased(text),
        style = MaterialTheme.typography.bodySmall,
        letterSpacing = LocalLook.current.letterSpacing,
        color = LocalContentColor.current.copy(alpha = 0.6f),
    )
}

@Composable
private fun Body(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyLarge, letterSpacing = LocalLook.current.letterSpacing)
}

/** A label with its value under it. */
@Composable
private fun Value(label: String, value: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp)) {
        Label(label)
        Body(cased(value))
    }
}

@Composable
private fun Link(text: String, onClick: () -> Unit) {
    Text(
        text = cased(text) + "  ›",
        style = MaterialTheme.typography.bodyLarge,
        letterSpacing = LocalLook.current.letterSpacing,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
    )
}

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = LocalContentColor.current.copy(alpha = 0.6f),
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
    )
}
