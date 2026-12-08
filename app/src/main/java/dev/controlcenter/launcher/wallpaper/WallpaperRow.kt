package dev.controlcenter.launcher.wallpaper

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.controlcenter.launcher.R
import dev.controlcenter.launcher.style.LocalLook
import dev.controlcenter.launcher.style.cased

/** What the wallpaper row can do; the work happens in the view model. */
class WallpaperActions(
    val thumbnail: suspend (DesignWallpaper, widthPx: Int, night: Boolean) -> ImageBitmap,
    val onDesign: (DesignWallpaper, WallpaperTarget) -> Unit,
    val onFollowTheme: (DesignWallpaper) -> Unit,
    val onPhoto: (Uri, WallpaperTarget) -> Unit,
    val onMore: () -> Unit,
)

/**
 * A row of wallpaper tiles: a photo of your own, the bundled designs, then the system picker.
 * Tapping a tile asks where it goes (home, lock or both). A design can also follow the theme
 * on the home screen, switching between its dark and light versions.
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
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "photo") {
            TargetTile(label = R.string.wallpaper_photo, onTarget = { target ->
                photoTarget = target
                pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { TileMark("+") }
        }
        items(DesignWallpaper.entries, key = { it.name }) { design ->
            TargetTile(
                label = design.label,
                onTarget = { actions.onDesign(design, it) },
                onFollowTheme = { actions.onFollowTheme(design) },
            ) {
                DesignThumbnail(design, actions)
            }
        }
        item(key = "more") {
            Tile(label = R.string.wallpaper_system, onClick = actions.onMore) { TileMark("→") }
        }
    }
}

/** A tile whose tap opens a home / lock / both menu, led by "follow theme" when [onFollowTheme] is given. */
@Composable
private fun TargetTile(
    label: Int,
    onTarget: (WallpaperTarget) -> Unit,
    onFollowTheme: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        Tile(label = label, onClick = { menuOpen = true }, content = content)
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
            for ((target, text) in TARGETS) {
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
private fun Tile(label: Int, onClick: () -> Unit, content: @Composable () -> Unit) {
    val hairline = LocalContentColor.current.copy(alpha = 0.3f)
    val window = LocalWindowInfo.current.containerSize
    val aspect = if (window.width > 0 && window.height > 0) window.width.toFloat() / window.height else FALLBACK_ASPECT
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

/** Thumbnails keep this phone's screen proportions; this is only used before the window is measured. */
private const val FALLBACK_ASPECT = 9f / 19.5f

/** Near-square, like menus and sheets (docs/DESIGN.md). */
private val TILE_SHAPE = RoundedCornerShape(2.dp)
