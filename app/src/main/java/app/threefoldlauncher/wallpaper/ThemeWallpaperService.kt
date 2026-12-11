package app.threefoldlauncher.wallpaper

import android.app.WallpaperColors
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.service.wallpaper.WallpaperService
import android.util.Log
import android.view.SurfaceHolder
import android.view.View
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * A live wallpaper that shows one bundled design (chosen in the style sheet, kept in [WallpaperStore])
 * in its dark version in dark mode and its light version in light mode, switching as the theme changes.
 * It tells Android which version is showing, so launcher text and bar icons flip with it.
 * The launcher sends it the home screen's free band ([FreeBand.COMMAND]), where bold designs draw their shape.
 */
class ThemeWallpaperService : WallpaperService() {

    private val engines = mutableSetOf<ThemeEngine>()

    override fun onCreateEngine(): Engine = ThemeEngine()

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        engines.forEach { it.themeChanged() }
    }

    private fun isNight(): Boolean =
        resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    inner class ThemeEngine : Engine() {
        private val scope = MainScope()
        private var design: DesignWallpaper? = null
        private var night = isNight()

        /** The latest band the launcher sent; null until it sends one, as in Android's preview. */
        private var band: FreeBand? = null

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            engines += this
            scope.launch {
                WallpaperStore(this@ThemeWallpaperService).themeDesign.collect {
                    design = it
                    notifyColorsChanged()
                    draw()
                }
            }
        }

        override fun onDestroy() {
            engines -= this
            scope.cancel()
            super.onDestroy()
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            draw()
        }

        override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) {
            super.onSurfaceRedrawNeeded(holder)
            draw()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            // The theme may have changed while another wallpaper or app covered this one.
            if (visible) themeChanged()
        }

        override fun onCommand(action: String?, x: Int, y: Int, z: Int, extras: Bundle?, resultRequested: Boolean): Bundle? {
            if (action == FreeBand.COMMAND) {
                val sent = FreeBand.from(extras)
                if (sent != null && sent != band) {
                    band = sent
                    // Only bold designs use the band; the others look the same wherever the favorites end.
                    if (design?.bold == true) draw()
                }
            }
            return null
        }

        override fun onComputeColors(): WallpaperColors? {
            val palette = design?.palette(night) ?: return null
            val hints = if (night) WallpaperColors.HINT_SUPPORTS_DARK_THEME else WallpaperColors.HINT_SUPPORTS_DARK_TEXT
            return WallpaperColors(
                Color.valueOf(palette.ground),
                palette.fills.firstOrNull()?.let(Color::valueOf),
                null,
                hints,
            )
        }

        fun themeChanged() {
            val now = isNight()
            if (now == night) return
            night = now
            notifyColorsChanged()
            draw()
        }

        private fun draw() {
            val current = design ?: return
            val holder = surfaceHolder
            val frame = holder.surfaceFrame
            if (frame.isEmpty) return
            val canvas = try {
                holder.lockHardwareCanvas()
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Surface not ready", e)
                null
            } ?: return
            try {
                val width = frame.width().toFloat()
                val height = frame.height().toFloat()
                // A band from the other orientation doesn't fit; the typical one stands in until the
                // launcher's new band and the resized surface both arrive, in either order.
                val rtl = resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
                current.draw(canvas, width, height, night, resources.displayMetrics.density, band?.takeIf { it.fits(width, height) }, rtl)
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }
    }

    private companion object {
        const val TAG = "ThemeWallpaper"
    }
}
