package dev.controlcenter.launcher

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.app.role.RoleManager
import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.controlcenter.launcher.home.HomeScreen
import dev.controlcenter.launcher.home.HomeViewModel
import dev.controlcenter.launcher.home.LocalNotifiedApps
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.controlcenter.launcher.wallpaper.WallpaperStore
import kotlinx.coroutines.launch
import dev.controlcenter.launcher.notifications.NotificationDots
import dev.controlcenter.launcher.news.NewsViewModel
import dev.controlcenter.launcher.ui.theme.ControlCenterTheme
import dev.controlcenter.launcher.widgets.AddStep
import dev.controlcenter.launcher.widgets.WidgetsViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: HomeViewModel by viewModels()
    private val widgets: WidgetsViewModel by viewModels()
    private val news: NewsViewModel by viewModels()

    private val bindWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        handle(widgets.onBindResult(it.resultCode == RESULT_OK))
    }
    private val roleManager by lazy { getSystemService(RoleManager::class.java) }
    private var isDefaultHome by mutableStateOf(true)
    private var roleRequestedAt = 0L

    private val wallpaperManager by lazy { WallpaperManager.getInstance(this) }
    private var lightWallpaper by mutableStateOf(false)
    private var wallpaperColors: WallpaperColors? = null
    private var lightStillId: Int? = null
    private val wallpaperColorsListener = WallpaperManager.OnColorsChangedListener { colors, which ->
        if (which and WallpaperManager.FLAG_SYSTEM != 0) {
            wallpaperColors = colors
            updateTextColour()
        }
    }

    private val requestHomeRole = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refreshDefaultHome()
        // After repeated denials the role dialog is no longer shown and the result comes back
        // at once. Only then open the system setting; a normal Cancel just stays here.
        val answeredInstantly = SystemClock.elapsedRealtime() - roleRequestedAt < DIALOG_NOT_SHOWN_MS
        if (!isDefaultHome && answeredInstantly) openHomeSettings()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Listen first, then read: a theme switch recreates this activity while the theme-following
        // wallpaper reports its new colours, and a change between a read and a later registration would be lost.
        wallpaperManager.addOnColorsChangedListener(wallpaperColorsListener, Handler(Looper.getMainLooper()))
        wallpaperColors = wallpaperManager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        updateTextColour()
        lifecycleScope.launch {
            WallpaperStore(this@MainActivity).lightStillId.collect {
                lightStillId = it
                updateTextColour()
            }
        }
        setContent {
            ControlCenterTheme(lightWallpaper = lightWallpaper) {
                val notified by NotificationDots.apps.collectAsStateWithLifecycle()
                // No access, no dots: a stale set from before access was revoked is ignored.
                CompositionLocalProvider(LocalNotifiedApps provides if (viewModel.dotsAllowed) notified else emptySet()) {
                    HomeScreen(
                        viewModel = viewModel,
                        widgets = widgets,
                        news = news,
                        isDefaultHome = isDefaultHome,
                        onSetDefaultHome = ::requestDefaultHome,
                        onHomeSettings = ::openHomeSettings,
                        onAddWidget = { target, info -> handle(widgets.startAdd(target, info)) },
                        onWidgetSettings = ::openWidgetSettings,
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        wallpaperManager.removeOnColorsChangedListener(wallpaperColorsListener)
        super.onDestroy()
    }

    /**
     * Dark text and bar icons on a light home wallpaper, light otherwise. No scrim either way.
     * - **Android's hint:** the wallpaper's own colours say whether it suits dark text. Live wallpapers may
     *   report no colours; those keep light text.
     * - **The launcher's own designs:** a light design version the launcher set is light while it's still the
     *   one showing, even when Android's guess misses it.
     */
    private fun updateTextColour() {
        val hinted = wallpaperColors?.let { it.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0 } ?: false
        val ownLight = lightStillId?.let { it == currentWallpaperId() } ?: false
        val light = hinted || ownLight
        lightWallpaper = light
        val transparent = android.graphics.Color.TRANSPARENT
        val bars = if (light) SystemBarStyle.light(transparent, transparent) else SystemBarStyle.dark(transparent)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
    }

    private fun currentWallpaperId(): Int? = try {
        wallpaperManager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
    } catch (e: SecurityException) {
        Log.w(TAG, "Can't read the wallpaper id", e)
        null
    }

    override fun onStart() {
        super.onStart()
        // Widgets only update while the host listens.
        runCatching { widgets.repository.host.startListening() }
            .onFailure { Log.w(TAG, "Widget host couldn't start listening", it) }
        // Also picks up notification access granted while the launcher was hidden.
        viewModel.startMedia()
        viewModel.startScenes()
    }

    override fun onStop() {
        super.onStop()
        val _ = runCatching { widgets.repository.host.stopListening() }
        viewModel.stopMedia()
        viewModel.stopScenes()
    }

    override fun onResume() {
        super.onResume()
        refreshDefaultHome()
        // Cheap and conflated; also catches HOME role changes, which decide Private Space visibility.
        viewModel.refreshApps()
        viewModel.refreshWeather()
        // Notification access may have just been granted or revoked in Settings.
        viewModel.refreshDotsAllowed()
    }

    /** Home pressed while the launcher is already open: go back to favorites. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            viewModel.reset()
        }
    }

    /** Runs the next step of adding a widget: bind permission, then its configuration screen. */
    private fun handle(step: AddStep) {
        when (step) {
            is AddStep.Bind -> try {
                bindWidget.launch(step.intent)
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "No widget bind dialog", e)
                widgets.onBindResult(false)
            } catch (e: SecurityException) {
                Log.w(TAG, "Widget bind dialog not allowed", e)
                widgets.onBindResult(false)
            }
            is AddStep.Configure -> try {
                // The host API only offers the legacy result path; see onActivityResult.
                widgets.repository.host.startAppWidgetConfigureActivityForResult(
                    this, step.id, 0, REQUEST_CONFIGURE_WIDGET, null,
                )
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "Widget configure screen missing", e)
                widgets.onConfigureFailed()
            } catch (e: SecurityException) {
                Log.w(TAG, "Widget configure screen not allowed", e)
                widgets.onConfigureFailed()
            }
            AddStep.Done -> Unit
        }
    }

    /** Opens a placed widget's own settings screen; nothing to do with the result. */
    private fun openWidgetSettings(id: Int) {
        val repository = widgets.repository
        val settings = repository.info(id)?.let(repository::settingsActivity) ?: return
        try {
            if (settings.standard) {
                repository.host.startAppWidgetConfigureActivityForResult(this, id, 0, REQUEST_WIDGET_SETTINGS, null)
            } else {
                // Vendor (Samsung) settings screens are exported and take the widget id like a configure screen.
                startActivity(
                    Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                        .setComponent(settings.activity)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id),
                )
            }
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Widget settings screen missing", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "Widget settings screen not allowed", e)
        }
    }

    @Deprecated("Needed for AppWidgetHost.startAppWidgetConfigureActivityForResult")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_WIDGET) widgets.onConfigureResult(resultCode == RESULT_OK)
    }

    private fun requestDefaultHome() {
        roleRequestedAt = SystemClock.elapsedRealtime()
        try {
            requestHomeRole.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No home role dialog", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "Home role dialog not allowed", e)
        }
    }

    private fun openHomeSettings() {
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No home settings screen", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "Home settings screen not allowed", e)
        }
    }

    private fun refreshDefaultHome() {
        isDefaultHome = !roleManager.isRoleAvailable(RoleManager.ROLE_HOME) || roleManager.isRoleHeld(RoleManager.ROLE_HOME)
    }

    private companion object {
        const val TAG = "MainActivity"
        const val DIALOG_NOT_SHOWN_MS = 500L
        const val REQUEST_CONFIGURE_WIDGET = 0x5743
        const val REQUEST_WIDGET_SETTINGS = 0x5744
    }
}
