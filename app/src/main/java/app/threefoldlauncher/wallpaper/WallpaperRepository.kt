package app.threefoldlauncher.wallpaper

import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.net.Uri
import android.util.Log
import android.view.View
import android.view.Display
import android.widget.Toast
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import app.threefoldlauncher.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.math.max
import kotlin.math.min

/** Where a wallpaper goes: [WallpaperManager.FLAG_SYSTEM], [WallpaperManager.FLAG_LOCK] or both. */
enum class WallpaperTarget(val flags: Int) {
    Home(WallpaperManager.FLAG_SYSTEM),
    Lock(WallpaperManager.FLAG_LOCK),
    Both(WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK),
}

/** Renders and applies wallpapers: the bundled designs, or a picture the user picked. */
class WallpaperRepository(context: Context) {

    private val appContext = context.applicationContext
    private val manager = WallpaperManager.getInstance(appContext)
    private val store = WallpaperStore(appContext)

    /** A small rendering of [design] for the picker, [width] pixels wide in the screen's proportions. */
    suspend fun thumbnail(design: DesignWallpaper, width: Int, night: Boolean): Bitmap = withContext(Dispatchers.Default) {
        val (screenWidth, screenHeight) = screenSize()
        render(design, width, width * screenHeight / screenWidth, night, density() * width / screenWidth)
    }

    /**
     * Sets [design] as a still picture, drawn at the screen's full resolution in the version for the
     * theme that's on now. Returns whether it worked.
     */
    suspend fun apply(design: DesignWallpaper, target: WallpaperTarget): Boolean {
        val night = isNight()
        val bitmap = withContext(Dispatchers.Default) {
            val (width, height) = screenSize()
            render(design, width, height, night, density())
        }
        return set(bitmap, target, light = !night)
    }

    /**
     * Shows [design] on the home screen through [ThemeWallpaperService], so it follows dark and light mode.
     * If that live wallpaper is already on, it just switches design. Otherwise Android's own preview opens,
     * since only the user can turn a live wallpaper on.
     */
    suspend fun followTheme(design: DesignWallpaper) {
        if (!store.setThemeDesign(design)) {
            toast(appContext.getString(R.string.wallpaper_failed))
            return
        }
        val service = ComponentName(appContext, ThemeWallpaperService::class.java)
        if (manager.wallpaperInfo?.component == service) {
            toast(appContext.getString(R.string.wallpaper_set))
            return
        }
        try {
            appContext.startActivity(
                Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                    .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, service)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No live wallpaper preview", e)
            toast(appContext.getString(R.string.wallpaper_failed))
        } catch (e: SecurityException) {
            Log.w(TAG, "Not allowed to open the live wallpaper preview", e)
            toast(appContext.getString(R.string.wallpaper_failed))
        }
    }

    /** Sets the picture at [uri], scaled to cover the screen and centre-cropped. Returns whether it worked. */
    suspend fun apply(uri: Uri, target: WallpaperTarget): Boolean {
        val bitmap = withContext(Dispatchers.IO) {
            val (width, height) = screenSize()
            try {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(appContext.contentResolver, uri)) { decoder, info, _ ->
                    val crop = CoverCrop.of(info.size.width, info.size.height, width, height)
                    decoder.setTargetSize(crop.scaledWidth, crop.scaledHeight)
                    decoder.crop = Rect(crop.left, crop.top, crop.left + width, crop.top + height)
                    // WallpaperManager compresses the bitmap, which hardware bitmaps don't allow.
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } catch (e: IOException) {
                Log.w(TAG, "Couldn't read the picture", e)
                null
            } catch (e: SecurityException) {
                Log.w(TAG, "No longer allowed to read the picture", e)
                null
            } catch (e: IllegalArgumentException) {
                Log.w(TAG, "Unusable picture", e)
                null
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Unusable picture", e)
                null
            }
        }
        if (bitmap == null) {
            toast(appContext.getString(R.string.wallpaper_failed))
            return false
        }
        return set(bitmap, target, light = false)
    }

    /** Opens the system's own wallpaper screen, for other live wallpapers and manual cropping. */
    fun openSystemPicker() {
        try {
            appContext.startActivity(Intent(Intent.ACTION_SET_WALLPAPER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No wallpaper picker", e)
            toast(appContext.getString(R.string.cant_open, appContext.getString(R.string.wallpaper_system_picker)))
        } catch (e: SecurityException) {
            Log.w(TAG, "Wallpaper picker not allowed", e)
            toast(appContext.getString(R.string.cant_open, appContext.getString(R.string.wallpaper_system_picker)))
        }
    }

    /**
     * Sets [bitmap] for [target]. When it goes on the home screen, it also measures it and stores its bands
     * ([WallpaperStore.stillBands]), holding off the header plate meanwhile ([WallpaperBands.measuring]), and
     * remembers whether it's a [light] design version ([WallpaperStore.lightStillId]). Returns whether it worked.
     */
    private suspend fun set(bitmap: Bitmap, target: WallpaperTarget, light: Boolean): Boolean {
        val home = target.flags and WallpaperManager.FLAG_SYSTEM != 0
        val bands = if (home) withContext(Dispatchers.Default) { measure(bitmap) } else null
        if (home) WallpaperBands.measuring.update { it + 1 }
        val done = try {
            val id = withContext(Dispatchers.IO) {
                try {
                    manager.setBitmap(bitmap, null, true, target.flags)
                } catch (e: IOException) {
                    Log.w(TAG, "Couldn't set the wallpaper", e)
                    0
                } catch (e: SecurityException) {
                    Log.w(TAG, "Not allowed to set the wallpaper", e)
                    0
                } finally {
                    bitmap.recycle()
                }
            }
            if (id != 0 && home) {
                store.setLightStillId(if (light) id else null)
                store.setStillBands(id, bands)
            }
            id != 0
        } finally {
            // Also on cancellation or an unexpected error, so the plate is never held off for good.
            if (home) WallpaperBands.measuring.update { it - 1 }
        }
        toast(appContext.getString(if (done) R.string.wallpaper_set else R.string.wallpaper_failed))
        return done
    }

    /** How light [bitmap] (screen-sized) is down its text column, from a small copy. */
    private fun measure(bitmap: Bitmap): WallpaperBands {
        val width = BANDS_WIDTH
        val height = (bitmap.height.toLong() * width / bitmap.width).toInt().coerceAtLeast(1)
        val small = bitmap.scale(width, height)
        val pixels = IntArray(width * height)
        small.getPixels(pixels, 0, width, 0, 0, width, height)
        if (small !== bitmap) small.recycle()
        val rtl = appContext.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
        return WallpaperBands.measure(pixels, width, height, density() * width / bitmap.width, rtl)
    }

    private fun toast(text: String) {
        Toast.makeText(appContext, text, Toast.LENGTH_SHORT).show()
    }

    private fun render(design: DesignWallpaper, width: Int, height: Int, night: Boolean, dp: Float): Bitmap {
        val bitmap = createBitmap(width, height)
        design.draw(Canvas(bitmap), width.toFloat(), height.toFloat(), night, dp)
        return bitmap
    }

    /**
     * Pixels per dp at the panel's full resolution: the current density, scaled up if the screen
     * runs below that resolution now, since designs are drawn at full resolution. From the display's
     * modes, not the window's size, so split screen and the taskbar don't skew it.
     */
    private fun density(): Float {
        val display = appContext.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        val current = min(display.mode.physicalWidth, display.mode.physicalHeight).coerceAtLeast(1)
        return appContext.resources.displayMetrics.density * screenSize().first / current
    }

    private fun isNight(): Boolean =
        appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    /** The screen's portrait width / height, the same shape the thumbnails and wallpapers are drawn in. */
    fun screenAspect(): Float = screenSize().let { (width, height) -> width.toFloat() / height }

    /**
     * The panel's full resolution in portrait: the largest supported mode, not the current one,
     * so a design stays sharp if the screen resolution setting is raised later.
     */
    private fun screenSize(): Pair<Int, Int> {
        val display = appContext.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        val mode = display.supportedModes.maxByOrNull { it.physicalWidth.toLong() * it.physicalHeight } ?: display.mode
        return min(mode.physicalWidth, mode.physicalHeight) to max(mode.physicalWidth, mode.physicalHeight)
    }

    private companion object {
        const val TAG = "WallpaperRepository"

        /** Width of the copy a wallpaper's bands are measured on: plenty for 32 bands, and fast. */
        const val BANDS_WIDTH = 108
    }
}
