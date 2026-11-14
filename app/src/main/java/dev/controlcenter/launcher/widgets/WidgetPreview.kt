package dev.controlcenter.launcher.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.util.Log
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * What a widget looks like before adding it, best source first: the provider's generated
 * preview (live-looking, Android 15+), its preview layout, its preview image, its icon.
 */
@Composable
fun WidgetPreview(info: AppWidgetProviderInfo, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val remoteViews = remember(info) { previewRemoteViews(context, info) }
    var layoutFailed by remember(info) { mutableStateOf(false) }

    if (remoteViews != null && !layoutFailed) {
        AndroidView(
            factory = { ctx ->
                FrameLayout(ctx).apply {
                    try {
                        addView(remoteViews.apply(ctx, this))
                    } catch (e: Exception) {
                        // Another app's layout: anything can go wrong inflating it.
                        Log.w(TAG, "Preview layout failed for ${info.provider}", e)
                        layoutFailed = true
                    }
                }
            },
            modifier = modifier,
        )
        return
    }

    val dpi = LocalConfiguration.current.densityDpi
    val image: ImageBitmap? by produceState<ImageBitmap?>(null, info, dpi) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                (info.loadPreviewImage(context, dpi) ?: info.loadIcon(context, dpi))?.toBitmap()?.asImageBitmap()
            }.getOrNull()
        }
    }
    image?.let { Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Fit, modifier = modifier) }
}

private fun previewRemoteViews(context: Context, info: AppWidgetProviderInfo): RemoteViews? {
    val home = AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN
    if (info.generatedPreviewCategories and home != 0) {
        runCatching { AppWidgetManager.getInstance(context).getWidgetPreview(info.provider, info.profile, home) }
            .onFailure { Log.w(TAG, "Generated preview unavailable for ${info.provider}", it) }
            .getOrNull()
            ?.let { return it }
    }
    return info.previewLayout.takeIf { it != 0 }?.let { RemoteViews(info.provider.packageName, it) }
}

private const val TAG = "WidgetPreview"
