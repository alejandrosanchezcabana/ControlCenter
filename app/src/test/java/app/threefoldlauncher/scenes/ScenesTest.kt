package app.threefoldlauncher.scenes

import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.TUESDAY
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScenesTest {

    private val weekdays = setOf(MONDAY, TUESDAY, java.time.DayOfWeek.WEDNESDAY, java.time.DayOfWeek.THURSDAY, FRIDAY)
    private val work = Scene("work", "Work", listOf("outlook", "teams"), listOf(TimeWindow(weekdays, time(9), time(18))))
    private val gym = Scene("gym", "Gym", listOf("boardsesh", "teams"))
    private val config = SceneConfig(listOf(Always(listOf("whatsapp", "phone")), work, gym))

    // Mon 16 Nov 2026 is a Monday.
    private fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 11, day, hour, minute)
    private fun time(hour: Int, minute: Int = 0) = LocalTime.of(hour, minute)
    private val zone = ZoneId.of("Europe/Madrid")
    private fun millis(at: LocalDateTime) = at.atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `time windows including midnight and all day`() {
        val workday = TimeWindow(weekdays, time(9), time(18))
        assertTrue(workday.contains(at(16, 9)))
        assertFalse(workday.contains(at(16, 18)))
        assertFalse(workday.contains(at(21, 10))) // Saturday

        val late = TimeWindow(setOf(FRIDAY), time(22), time(2))
        assertTrue(late.contains(at(20, 23)))
        assertTrue(late.contains(at(21, 1, 59))) // early Saturday belongs to Friday's window
        assertFalse(late.contains(at(21, 2)))
        assertFalse(late.contains(at(20, 1))) // early Friday would be Thursday's

        val saturday = TimeWindow(setOf(SATURDAY), LocalTime.MIDNIGHT, LocalTime.MIDNIGHT)
        assertTrue(saturday.allDay)
        assertTrue(saturday.contains(at(21, 0)))
        assertTrue(saturday.contains(at(21, 23, 59)))
        assertFalse(saturday.contains(at(22, 0)))
    }

    @Test
    fun `rule-less scenes are off and precedence follows group order`() {
        val states = Scenes.states(config, at(16, 10))
        assertEquals(SceneState.On, states["work"])
        assertEquals(SceneState.Off, states["gym"])
        assertEquals(
            listOf("whatsapp", "phone", "outlook", "teams"),
            Scenes.favorites(config, states, null).map { it.key },
        )
        // Gym above Work: teams is shown once, under the higher group.
        val reordered = Scenes.moveGroup(config, "gym", -5) // clamped at the top
        assertEquals(listOf("gym", ALWAYS_ID, "work"), reordered.groups.map { it.id })
        val both = mapOf("work" to SceneState.On, "gym" to SceneState.On)
        assertEquals(
            listOf(ShownFavorite("boardsesh", "gym"), ShownFavorite("teams", "gym"), ShownFavorite("whatsapp", ALWAYS_ID),
                ShownFavorite("phone", ALWAYS_ID), ShownFavorite("outlook", "work")),
            Scenes.favorites(reordered, both, null),
        )
        // An override shows Always plus that scene only.
        assertEquals(
            listOf("whatsapp", "phone", "boardsesh", "teams"),
            Scenes.favorites(config, states, "gym").map { it.key },
        )
    }

    @Test
    fun `always never shares an app with a scene`() {
        val moved = Scenes.setAlways(config, "teams", on = true)
        assertEquals(listOf("whatsapp", "phone", "teams"), moved.always.apps)
        assertEquals(listOf("outlook"), moved.scene("work")!!.apps)
        assertEquals(listOf("boardsesh"), moved.scene("gym")!!.apps)
        assertEquals(moved, Scenes.setInScene(moved, "gym", "teams", on = true))
        val travel = Scenes.addScene(moved, "x", " Travel ", "teams").scene("x")!!
        assertEquals("Travel", travel.name)
        assertTrue(travel.apps.isEmpty())
        assertEquals(listOf("phone", "teams"), Scenes.setAlways(moved, "whatsapp", on = false).always.apps)
    }

    @Test
    fun `apps move within their group`() {
        val moved = Scenes.moveApp(config, "work", "teams", -1, visible = setOf("outlook", "teams"))
        assertEquals(listOf("teams", "outlook"), moved.scene("work")!!.apps)
        assertEquals(config.always, moved.always)
        assertEquals(config, Scenes.moveApp(config, ALWAYS_ID, "phone", 1, visible = setOf("whatsapp", "phone")))
    }

    @Test
    fun `override ends on a real change, its scene going, or at 4am`() {
        val setAt = at(14, 20) // Saturday evening, work off
        val override = SceneOverride("gym", millis(setAt), Scenes.states(config, setAt))
        val saturday = Scenes.states(config, at(14, 23))
        assertTrue(Scenes.checkOverride(override, config, saturday, at(14, 23).atZone(zone)) is OverrideCheck.Continue)
        // 04:00 the next day ends it, even with nothing changed.
        assertEquals(OverrideCheck.Ended, Scenes.checkOverride(override, config, saturday, at(15, 4).atZone(zone)))
        // Work coming on ends it.
        val monday = at(16, 9)
        val early = SceneOverride("gym", millis(at(16, 5)), Scenes.states(config, at(16, 5)))
        assertEquals(OverrideCheck.Ended, Scenes.checkOverride(early, config, Scenes.states(config, monday), monday.atZone(zone)))
        // Deleting its scene ends it.
        assertEquals(
            OverrideCheck.Ended,
            Scenes.checkOverride(override, Scenes.deleteScene(config, "gym"), saturday, at(14, 23).atZone(zone)),
        )
    }

    @Test
    fun `unknown and missing scenes take their first known state as baseline`() {
        val now = at(16, 10).atZone(zone)
        // Work was unknown (e.g. its rules were just edited) and gym missing (added during the override).
        val override = SceneOverride("gym", millis(at(16, 8)), mapOf("work" to SceneState.Unknown))
        val first = Scenes.checkOverride(override, config, Scenes.states(config, at(16, 10)), now)
        assertTrue(first is OverrideCheck.Continue)
        val baseline = (first as OverrideCheck.Continue).override
        assertEquals(mapOf("work" to SceneState.On, "gym" to SceneState.Off), baseline.snapshot)
        // From then on, a change ends it.
        val evening = at(16, 18)
        assertEquals(OverrideCheck.Ended, Scenes.checkOverride(baseline, config, Scenes.states(config, evening), evening.atZone(zone)))
        // A scene unknown now is ignored.
        val unknown = Scenes.states(config, evening) + ("work" to SceneState.Unknown)
        assertTrue(Scenes.checkOverride(baseline, config, unknown, evening.atZone(zone)) is OverrideCheck.Continue)
    }

    @Test
    fun `override end and next boundary`() {
        assertEquals(at(15, 4), Scenes.overrideEnd(millis(at(14, 20)), zone).toLocalDateTime())
        assertEquals(at(14, 4), Scenes.overrideEnd(millis(at(14, 3)), zone).toLocalDateTime())
        assertEquals(at(16, 9), Scenes.nextBoundary(config, at(14, 20)))
        assertEquals(at(16, 18), Scenes.nextBoundary(config, at(16, 9)))
        assertNull(Scenes.nextBoundary(Scenes.migrate(listOf("a")), at(16, 9)))
    }

    @Test
    fun `storage round trips, migrates and rejects what it can't read`() {
        assertEquals(config, Scenes.decode(Scenes.encode(config)))
        assertEquals(SceneConfig(listOf(Always(listOf("a", "b")))), Scenes.migrate(listOf("a", "b", "a")))
        assertNull(Scenes.decode("{nope"))
        assertNull(Scenes.decode("""{"version":2,"groups":[]}"""))
        assertNull(Scenes.decode("""{"version":1,"groups":[]}""")) // no Always
        val override = SceneOverride("gym", 42, mapOf("work" to SceneState.On, "gym" to SceneState.Unknown))
        assertEquals(override, Scenes.decodeOverride(Scenes.encodeOverride(override)))
        assertNull(Scenes.decodeOverride("[]"))
    }

    @Test
    fun `day summaries use runs`() {
        val name: (java.time.DayOfWeek) -> String = { it.name.take(3).lowercase().replaceFirstChar(Char::uppercase) }
        assertEquals("Mon–Fri", SceneText.days(weekdays, name))
        assertEquals("Mon, Wed, Fri", SceneText.days(setOf(MONDAY, java.time.DayOfWeek.WEDNESDAY, FRIDAY), name))
        assertEquals("Sat, Sun", SceneText.days(setOf(SATURDAY, java.time.DayOfWeek.SUNDAY), name))
        assertEquals("", SceneText.days(emptySet(), name))
    }

    @Test
    fun `android auto rule is three-valued and ANDs with times`() {
        val driving = Scene("drive", "Driving", listOf("waze"), androidAuto = true)
        val commute = Scene("commute", "Commute", listOf("podcasts"), listOf(TimeWindow(weekdays, time(8), time(10))), androidAuto = true)
        val cfg = SceneConfig(listOf(Always(emptyList()), driving, commute))
        val monday9 = at(16, 9)
        assertEquals(
            mapOf("drive" to SceneState.Unknown, "commute" to SceneState.Unknown),
            Scenes.states(cfg, monday9, Signals(androidAuto = null)),
        )
        assertEquals(
            mapOf("drive" to SceneState.On, "commute" to SceneState.On),
            Scenes.states(cfg, monday9, Signals(androidAuto = true)),
        )
        assertEquals(
            mapOf("drive" to SceneState.Off, "commute" to SceneState.Off),
            Scenes.states(cfg, monday9, Signals(androidAuto = false)),
        )
        // Outside its times, commute is known Off even while the car is unknown.
        assertEquals(SceneState.Off, Scenes.states(cfg, at(16, 12), Signals())["commute"])
        assertEquals(cfg, Scenes.decode(Scenes.encode(cfg)))
        // Configs saved before the rule existed read as no Android Auto rule.
        val old = """{"version":1,"groups":[{"type":"always","apps":[]},{"type":"scene","id":"s","name":"S","apps":[],"times":[]}]}"""
        assertEquals(false, Scenes.decode(old)!!.scene("s")!!.androidAuto)
    }

    @Test
    fun `places OR together and stay unknown until known`() {
        val a = Place("a", "Gym A", 40.0, -3.0, 1000)
        val b = Place("b", "Gym B", 41.0, -3.0, 1000)
        val gyms = Scene("gyms", "Gym", listOf("boardsesh"), places = listOf(a, b))
        val cfg = SceneConfig(listOf(Always(emptyList()), gyms))
        val now = at(16, 19)
        fun state(vararg m: Pair<String, PlaceMatch>) = Scenes.states(cfg, now, Signals(places = mapOf(*m)))["gyms"]
        assertEquals(SceneState.On, state("a" to PlaceMatch.Inside)) // b unknown, a matches
        assertEquals(SceneState.Unknown, state("a" to PlaceMatch.Outside))
        assertEquals(SceneState.Off, state("a" to PlaceMatch.Outside, "b" to PlaceMatch.Outside))
        assertEquals(cfg, Scenes.decode(Scenes.encode(cfg)))
    }

    @Test
    fun `a paused scene is off whatever its rules, and keeps them`() {
        val place = Place("p", "Office", 40.0, -3.0, 500)
        val paused = Scenes.setPaused(Scenes.setPlaces(config, "work", listOf(place)), "work", paused = true)
        assertTrue(paused.scene("work")!!.paused)
        assertEquals(listOf(TimeWindow(weekdays, time(9), time(18))), paused.scene("work")!!.times)
        val monday10 = at(16, 10)
        val inside = Signals(places = mapOf("p" to PlaceMatch.Inside))
        assertEquals(SceneState.Off, Scenes.states(paused, monday10, inside)["work"])
        assertEquals(listOf("whatsapp", "phone"), Scenes.favorites(paused, Scenes.states(paused, monday10, inside), null).map { it.key })
        // Still reachable by hand.
        assertEquals(
            listOf("whatsapp", "phone", "outlook", "teams"),
            Scenes.favorites(paused, Scenes.states(paused, monday10, inside), "work").map { it.key },
        )
        // No clock wake-ups or location reads for it.
        assertNull(Scenes.nextBoundary(paused, monday10))
        assertTrue(paused.livePlaces(monday10.toLocalDate()).isEmpty())
        // Resuming brings its rules back.
        val resumed = Scenes.setPaused(paused, "work", paused = false)
        assertEquals(SceneState.On, Scenes.states(resumed, monday10, inside)["work"])
        assertEquals(listOf(place), resumed.livePlaces(monday10.toLocalDate()))
        // Stored, and configs saved before pausing existed read as not paused.
        assertEquals(paused, Scenes.decode(Scenes.encode(paused)))
        val old = """{"version":1,"groups":[{"type":"always","apps":[]},{"type":"scene","id":"s","name":"S","apps":[],"times":[]}]}"""
        assertFalse(Scenes.decode(old)!!.scene("s")!!.paused)
    }

    @Test
    fun `a pause until a date ends as that day starts`() {
        val place = Place("p", "Office", 40.0, -3.0, 500)
        // Paused on Monday 16 until Monday 23.
        val paused = Scenes.setPaused(Scenes.setPlaces(config, "work", listOf(place)), "work", paused = true, until = at(23, 0).toLocalDate())
        val inside = Signals(places = mapOf("p" to PlaceMatch.Inside))
        assertEquals(SceneState.Off, Scenes.states(paused, at(16, 10), inside)["work"])
        assertEquals(SceneState.Off, Scenes.states(paused, at(20, 23, 59), inside)["work"]) // Friday night
        assertEquals(SceneState.On, Scenes.states(paused, at(23, 10), inside)["work"])
        assertTrue(paused.livePlaces(at(22, 23).toLocalDate()).isEmpty())
        assertEquals(listOf(place), paused.livePlaces(at(23, 0).toLocalDate()))
        // Paused windows don't wake the clock, but its return does; then its windows count again.
        assertEquals(at(23, 0), Scenes.nextBoundary(paused, at(16, 10)))
        assertEquals(at(23, 9), Scenes.nextBoundary(paused, at(23, 0)))
        // An earlier window of a scene that isn't paused still comes first.
        val gymTonight = Scenes.setTimes(paused, "gym", listOf(TimeWindow(setOf(MONDAY), time(19), time(21))))
        assertEquals(at(16, 19), Scenes.nextBoundary(gymTonight, at(16, 10)))
        // Resuming drops the date; pausing again without one is until turned off.
        val resumed = Scenes.setPaused(paused, "work", paused = false, until = at(23, 0).toLocalDate())
        assertNull(resumed.scene("work")!!.pausedUntil)
        assertNull(Scenes.setPaused(paused, "work", paused = true).scene("work")!!.pausedUntil)
        // Stored, and a pause saved without a date reads as until turned off.
        assertEquals(paused, Scenes.decode(Scenes.encode(paused)))
        val old = """{"version":1,"groups":[{"type":"always","apps":[]},{"type":"scene","id":"s","name":"S","apps":[],"times":[],"paused":true}]}"""
        val decoded = Scenes.decode(old)!!.scene("s")!!
        assertTrue(decoded.paused)
        assertNull(decoded.pausedUntil)
        assertTrue(decoded.pausedOn(at(16, 10).toLocalDate().plusYears(10)))
    }

    @Test
    fun `forget drops matching apps from Always and every scene`() {
        val config = SceneConfig(listOf(Always(listOf("0/a/.A", "0/b/.B")), Scene("s", "S", listOf("0/a/.Other", "10/a/.A"))))
        val pruned = Scenes.forget(config, app.threefoldlauncher.apps.AppKeys.ofPackage(0, "a"))
        assertEquals(listOf("0/b/.B"), pruned.always.apps)
        assertEquals(listOf("10/a/.A"), pruned.scene("s")?.apps)
    }
}
