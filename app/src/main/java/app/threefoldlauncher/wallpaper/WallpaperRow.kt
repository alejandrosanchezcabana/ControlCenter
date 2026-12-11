package app.threefoldlauncher.wallpaper

import android.content.ActivityNotFoundException
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.threefoldlauncher.R
import app.threefoldlauncher.style.LocalLook
import app.threefoldlauncher.style.cased
import app.threefoldlauncher.ui.TestTags

/** What the wallpaper row can do; the work happens in the view model. */
class WallpaperActions(
    val thumbnail: suspend (DesignWallpaper, widthPx: Int, night: Boolean) -> ImageBitmap,
    /** The screen's portrait width / height, the shape of every tile (and of the thumbnails drawn for it). */
    val screenAspect: Float,
    val onDesign: (DesignWallpaper, WallpaperTarget) -> Unit,
    val onFollowTheme: (DesignWallpaper) -> Unit,
    val onPhoto: (Uri, WallpaperTarget) -> Unit,
    val onMore: () -> Unit,
)

/**
 * A row of wallpaper tiles: a photo of your own, the bundled designs, then the system picker.
 * Tapping a tile asks where it goes (home, lock or both). A design can also follow the theme
 * on the home screen, switching between its dark and light versions. The bold designs come
 * after a hairline, and follow the theme only: they need the live wallpaper to know where the
 * favorites end.
 */
@Composable
fun WallpaperRow(actions: WallpaperActions, modifier: Modifier = Modifier) {
    // The target chosen before the photo picker opens. Saved, with the sheet's open state in HomeScreen,
    // so a result that arrives after the activity was recreated still lands.
    var photoTarget by rememberSaveable { mutableStateOf(WallpaperTarget.Both) }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) actions.onPhoto(uri, photoTarget)
    }

    LazyRow(
        modifier = modifier.testTag(TestTags.WALLPAPER_ROW),
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "photo") {
            TargetTile(label = R.string.wallpaper_photo, aspect = actions.screenAspect, onTarget = { target ->
                photoTarget = target
                try {
                    pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                } catch (e: ActivityNotFoundException) {
                    Log.w(TAG, "No photo picker", e)
                } catch (e: SecurityException) {
                    Log.w(TAG, "Photo picker not allowed", e)
                }
            }) { TileMark("+") }
        }
        val (quiet, bold) = DesignWallpaper.entries.partition { !it.bold }
        items(quiet, key = { it.name }) { design ->
            TargetTile(
                label = design.label,
                aspect = actions.screenAspect,
                onTarget = { actions.onDesign(design, it) },
                onFollowTheme = { actions.onFollowTheme(design) },
            ) {
                DesignThumbnail(design, actions)
            }
        }
        item(key = "bold") { GroupRule(actions.screenAspect) }
        items(bold, key = { it.name }) { design ->
            TargetTile(
                label = design.label,
                aspect = actions.screenAspect,
                onTarget = null,
                onFollowTheme = { actions.onFollowTheme(design) },
            ) {
                DesignThumbnail(design, actions)
            }
        }
        item(key = "more") {
            Tile(label = R.string.wallpaper_system, aspect = actions.screenAspect, onClick = actions.onMore) { TileMark("→") }
        }
    }
}

/**
 * A tile whose tap opens a menu: "follow theme" when [onFollowTheme] is given, then home / lock / both
 * when [onTarget] is.
 */
@Composable
private fun TargetTile(
    label: Int,
    aspect: Float,
    onTarget: ((WallpaperTarget) -> Unit)?,
    onFollowTheme: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        Tile(label = label, aspect = aspect, onClick = { menuOpen = true }, content = content)
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            if (onFollowTheme != null) {
                DropdownMenuItem(
                    text = {
                        Text(cased(stringResource(R.string.wallpaper_follow_theme)), letterSpacing = LocalLook.current.letterSpacing)
                    },
                    onClick = {
                        menuOpen = false
                        onFollowTheme()
                    },
                )
            }
            if (onTarget != null) for ((target, text) in TARGETS) {
                DropdownMenuItem(
                    text = { Text(cased(stringResource(text)), letterSpacing = LocalLook.current.letterSpacing) },
                    onClick = {
                        menuOpen = false
                        onTarget(target)
                    },
                )
            }
        }
    }
}

@Composable
private fun Tile(label: Int, aspect: Float, onClick: () -> Unit, content: @Composable () -> Unit) {
    val hairline = LocalContentColor.current.copy(alpha = 0.3f)
    Column(Modifier.width(TILE_WIDTH).clickable(onClick = onClick)) {
        Box(
            Modifier
                .aspectRatio(aspect)
                .clip(TILE_SHAPE)
                .border(1.dp, hairline, TILE_SHAPE),
            contentAlignment = Alignment.Center,
        ) { content() }
        Text(
            text = cased(stringResource(label)),
            fontSize = 11.sp,
            letterSpacing = LocalLook.current.letterSpacing,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/** A hairline between groups of tiles, as tall as a tile's picture. */
@Composable
private fun GroupRule(aspect: Float) {
    Box(
        Modifier
            .width(1.dp)
            .height(TILE_WIDTH / aspect)
            .background(LocalContentColor.current.copy(alpha = 0.3f)),
    )
}

/** A single glyph inside a tile that has no picture; the label underneath says what it is. */
@Composable
private fun TileMark(mark: String) {
    Text(text = mark, fontSize = 20.sp, color = LocalContentColor.current.copy(alpha = 0.7f))
}

@Composable
private fun DesignThumbnail(design: DesignWallpaper, actions: WallpaperActions) {
    val widthPx = with(LocalDensity.current) { TILE_WIDTH.roundToPx() }
    // The version a still wallpaper would get now, so the picture matches what tapping it sets.
    val night = isSystemInDarkTheme()
    val thumbnail by produceState<ImageBitmap?>(null, design, widthPx, night) {
        value = actions.thumbnail(design, widthPx, night)
    }
    thumbnail?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
}

private val TARGETS = listOf(
    WallpaperTarget.Home to R.string.wallpaper_target_home,
    WallpaperTarget.Lock to R.string.wallpaper_target_lock,
    WallpaperTarget.Both to R.string.wallpaper_target_both,
)

private val TILE_WIDTH = 64.dp

/** Near-square, like menus and sheets (docs/DESIGN.md). */
private val TILE_SHAPE = RoundedCornerShape(2.dp)

private const val TAG = "WallpaperRow"
