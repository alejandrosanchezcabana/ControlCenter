package dev.controlcenter.launcher.wallpaper

import kotlin.math.ceil
import kotlin.math.max

/**
 * How to fill a [targetWidth] × [targetHeight] screen with a [sourceWidth] × [sourceHeight] picture
 * without stretching it: scale it to [scaledWidth] × [scaledHeight] so it covers the screen, then
 * keep the centred [targetWidth] × [targetHeight] window starting at ([left], [top]).
 */
data class CoverCrop(val scaledWidth: Int, val scaledHeight: Int, val left: Int, val top: Int) {
    companion object {
        fun of(sourceWidth: Int, sourceHeight: Int, targetWidth: Int, targetHeight: Int): CoverCrop {
            require(sourceWidth > 0 && sourceHeight > 0 && targetWidth > 0 && targetHeight > 0)
            val scale = max(targetWidth.toDouble() / sourceWidth, targetHeight.toDouble() / sourceHeight)
            // Rounding up keeps the scaled picture at least as big as the screen on both sides.
            val width = max(targetWidth, ceil(sourceWidth * scale - 1e-6).toInt())
            val height = max(targetHeight, ceil(sourceHeight * scale - 1e-6).toInt())
            return CoverCrop(width, height, (width - targetWidth) / 2, (height - targetHeight) / 2)
        }
    }
}
