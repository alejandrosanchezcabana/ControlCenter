package dev.controlcenter.launcher.wallpaper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverCropTest {

    @Test
    fun `landscape photo is scaled to the screen height and centred horizontally`() {
        val crop = CoverCrop.of(4000, 3000, 1440, 3120)
        assertEquals(CoverCrop(4160, 3120, 1360, 0), crop)
    }

    @Test
    fun `tall photo is scaled to the screen width and centred vertically`() {
        val crop = CoverCrop.of(1000, 4000, 1440, 3120)
        assertEquals(CoverCrop(1440, 5760, 0, 1320), crop)
    }

    @Test
    fun `same aspect ratio needs no crop`() {
        assertEquals(CoverCrop(1440, 3120, 0, 0), CoverCrop.of(720, 1560, 1440, 3120))
    }

    @Test
    fun `scaled picture always covers the screen`() {
        for ((w, h) in listOf(3 to 7, 4032 to 3024, 1081 to 2399, 1 to 1, 5000 to 17)) {
            val crop = CoverCrop.of(w, h, 1440, 3120)
            assertTrue("$w×$h", crop.scaledWidth >= crop.left + 1440 && crop.scaledHeight >= crop.top + 3120)
        }
    }
}
