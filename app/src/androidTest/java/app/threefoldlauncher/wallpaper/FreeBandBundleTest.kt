package app.threefoldlauncher.wallpaper

import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** The band survives the trip through a wallpaper command's extras (a real [Bundle], so on a device). */
@RunWith(AndroidJUnit4::class)
class FreeBandBundleTest {
    @Test
    fun roundTrips() {
        val band = FreeBand(top = 700f, bottom = 1400f, left = 12f, right = 980f)
        assertEquals(band, FreeBand.from(band.toBundle()))
    }

    @Test
    fun otherExtrasAreNoBand() {
        assertNull(FreeBand.from(null))
        assertNull(FreeBand.from(Bundle().apply { putFloat("top", 1f) }))
    }
}
