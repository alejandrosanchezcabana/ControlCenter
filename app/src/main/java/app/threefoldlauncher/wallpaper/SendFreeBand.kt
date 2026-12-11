package app.threefoldlauncher.wallpaper

import android.app.WallpaperManager
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull

/**
 * Tells the live wallpaper behind this window where the home screen's free band is ([FreeBand]), whenever
 * it changes and each time the launcher comes back to the front (the wallpaper may have restarted
 * meanwhile). [band] returns null to hold the last one, while the layout is moving. Any wallpaper can
 * receive it; only [ThemeWallpaperService] reads it.
 */
@OptIn(FlowPreview::class)
@Composable
fun SendFreeBand(band: () -> FreeBand?) {
    val view = LocalView.current
    val manager = LocalContext.current.getSystemService(WallpaperManager::class.java)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentBand by rememberUpdatedState(band)
    LaunchedEffect(view, manager, lifecycle) {
        if (manager == null) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            snapshotFlow { currentBand() }
                .filterNotNull()
                .distinctUntilChanged()
                // Rows animate in and out; send where they settle, not every frame.
                .debounce(BAND_SETTLE_MS)
                .collect { settled ->
                    val token = view.windowToken ?: return@collect
                    try {
                        manager.sendWallpaperCommand(token, FreeBand.COMMAND, 0, 0, 0, settled.toBundle())
                    } catch (e: IllegalArgumentException) {
                        Log.w(TAG, "Window gone before the band was sent", e)
                    }
                }
        }
    }
}

private const val BAND_SETTLE_MS = 150L
private const val TAG = "SendFreeBand"
