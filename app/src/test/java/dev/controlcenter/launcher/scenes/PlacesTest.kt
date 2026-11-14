package dev.controlcenter.launcher.scenes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class PlacesTest {

    // About 111 m per 0.001° of latitude.
    private val gym = Place("g", "Gym", 40.0, -3.0, 1000)
    private fun fixAt(meters: Double, accuracy: Float = 20f) = Fix(40.0 + meters / 111_195.0, -3.0, accuracy)
    private val minute = 60_000L

    @Test
    fun `distance is about right`() {
        assertEquals(1000.0, Places.distanceMeters(40.0, -3.0, 40.0 + 1000 / 111_195.0, -3.0), 1.0)
    }

    @Test
    fun `enters at the radius and leaves beyond the exit distance`() {
        val inside = Places.next(null, gym, fixAt(900.0), 0)!!
        assertEquals(PlaceTrack(PlaceMatch.Inside, 0), inside)
        // In the band: keeps Inside, and the good fix restarts the hold.
        val band = Places.next(inside, gym, fixAt(1100.0), 14 * minute)!!
        assertEquals(PlaceTrack(PlaceMatch.Inside, 14 * minute), band)
        assertEquals(PlaceMatch.Inside, Places.match(band, 28 * minute))
        assertEquals(PlaceMatch.Outside, Places.next(band, gym, fixAt(1300.0), 15 * minute)!!.match)
        // A first fix in the band is Outside.
        assertEquals(PlaceMatch.Outside, Places.next(null, gym, fixAt(1100.0), 0)!!.match)
    }

    @Test
    fun `missing and poor fixes keep the match until the hold runs out`() {
        val inside = Places.next(null, gym, fixAt(100.0), 0)
        assertSame(inside, Places.next(inside, gym, null, 5 * minute))
        assertSame(inside, Places.next(inside, gym, fixAt(5000.0, accuracy = 1500f), 5 * minute))
        assertEquals(PlaceMatch.Inside, Places.match(inside, 14 * minute))
        assertEquals(PlaceMatch.Unknown, Places.match(inside, 15 * minute))
        assertEquals(PlaceMatch.Unknown, Places.match(null, 0))
        assertNull(Places.next(null, gym, null, 0))
    }

    @Test
    fun `a band fix after the hold expired is Outside`() {
        val inside = Places.next(null, gym, fixAt(100.0), 0)
        assertEquals(PlaceMatch.Outside, Places.next(inside, gym, fixAt(1100.0), 60 * minute)!!.match)
    }
}
