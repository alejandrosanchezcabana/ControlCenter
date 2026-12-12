package app.threefoldlauncher.home

import android.content.Intent
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.findViewTreeCompositionContext
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.threefoldlauncher.MainActivity
import app.threefoldlauncher.R
import app.threefoldlauncher.apps.AppIndex
import app.threefoldlauncher.ui.TestTags
import app.threefoldlauncher.wallpaper.DesignWallpaper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

/**
 * The home screen as a user drives it, on a fresh install (the orchestrator clears the app's data
 * before each test). Uses the Settings app, which every emulator image has. Text is matched
 * ignoring case, since the default Industrial look shows it in capitals.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class HomeScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun string(@StringRes id: Int): String = compose.activity.getString(id)

    /** A tappable row or menu item showing [text]; leaves out the search field showing the same text. */
    private fun item(text: String) = hasText(text, ignoreCase = true) and hasClickAction() and !hasSetTextAction()

    /**
     * How many nodes match, or null while the launcher isn't resumed. Compose only looks in resumed
     * activities: when the launcher pauses, it drops its hierarchy and every lookup throws "No compose
     * hierarchies found". The launcher pauses for a moment whenever an intent reaches it while it's
     * open (pause, onNewIntent, resume), and on a busy, freshly booted emulator a lookup can land in
     * that moment (#157).
     */
    private fun count(matcher: SemanticsMatcher): Int? =
        try {
            compose.onAllNodes(matcher).fetchSemanticsNodes().size
        } catch (e: IllegalStateException) {
            if (e.isNoHierarchies()) null else throw e
        }

    private fun waitFor(matcher: SemanticsMatcher) = waitForCount(matcher, "exists", TIMEOUT_MS) { it > 0 }

    /** Waits until no node matches; a moment with no hierarchy at all doesn't count as gone. */
    private fun waitGone(matcher: SemanticsMatcher, timeoutMillis: Long = TIMEOUT_MS) =
        waitForCount(matcher, "is gone", timeoutMillis) { it == 0 }

    /**
     * Waits until [done] holds for the number of nodes matching [matcher]. If it times out while the
     * launcher isn't resumed, the failure says so: then another app or dialog is in front, which
     * would otherwise read as the node simply not showing up.
     */
    private fun waitForCount(matcher: SemanticsMatcher, what: String, timeoutMillis: Long, done: (Int) -> Boolean) {
        var paused = false
        try {
            compose.waitUntil("${matcher.description} $what", timeoutMillis) {
                val found = count(matcher)
                paused = found == null
                found != null && done(found)
            }
        } catch (e: ComposeTimeoutException) {
            if (!paused) throw e
            throw AssertionError("${e.message}, and the launcher wasn't resumed at the end: something else is in front", e)
        }
    }

    private fun tap(matcher: SemanticsMatcher, first: Boolean = false) {
        waitFor(matcher)
        val node = if (first) compose.onAllNodes(matcher).onFirst() else compose.onNode(matcher)
        node.performClick()
    }

    private val search: SemanticsNodeInteraction get() = compose.onNode(hasTestTag(TestTags.SEARCH_FIELD))

    private val favoritesHint get() = hasText(string(R.string.favorites_empty), ignoreCase = true)

    /** Types [query] into the search field, which keeps focus and the keyboard, as a user's typing does. */
    private fun typeInSearch(query: String) {
        search.performTextClearance()
        search.performTextInput(query)
    }

    /**
     * Types [query] into the search field, then takes focus off it (see [leaveSearchField]), for a
     * test that goes on to press a result.
     */
    private fun searchFor(query: String) {
        typeInSearch(query)
        leaveSearchField()
    }

    /**
     * Takes focus off the search field, as the launcher itself does when a tag or a rail letter is
     * picked, and waits until the keyboard is down. Results sit just above the keyboard, and on a
     * busy, freshly booted emulator it can show up a second or more after typing: the results then
     * move up under a press already in progress, which cancels it, so a long-press opens no menu
     * (#157). Hiding the keyboard isn't enough, since one still on its way would come up later; with
     * no text field focused, nothing is left to show one.
     */
    private fun leaveSearchField() {
        compose.runOnUiThread { compose.activity.currentFocus?.clearFocus() }
        compose.waitUntil("the search field lets go of focus and the keyboard is down", TIMEOUT_MS) {
            count(hasTestTag(TestTags.SEARCH_FIELD) and isFocused()) == 0 && !keyboardShown()
        }
    }

    private fun keyboardShown(): Boolean {
        val view = compose.activity.window.decorView
        return compose.runOnUiThread { ViewCompat.getRootWindowInsets(view)?.isVisible(WindowInsetsCompat.Type.ime()) == true }
    }

    private fun longPress(matcher: SemanticsMatcher) {
        waitFor(matcher)
        compose.onAllNodes(matcher).onFirst().performTouchInput { longClick() }
    }

    /** A real Back key: it goes to the focused window, so it also closes bottom sheets (their own dialogs). */
    private fun back() {
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()
    }

    /**
     * Presses Back until [inSheet], a node only the open sheet has, is gone. The first press may only
     * hide the keyboard, after typing into the sheet.
     */
    private fun closeSheet(inSheet: SemanticsMatcher) {
        repeat(SHEET_BACK_PRESSES) {
            back()
            if (runCatching { waitGone(inSheet, timeoutMillis = 2_000) }.isSuccess) return
        }
        waitGone(inSheet)
    }

    @Test
    fun freshInstallShowsTheFavoritesHintAndSearch() {
        waitFor(favoritesHint)
        search.assertIsDisplayed()
        compose.onNode(hasTestTag(TestTags.ALPHABET_RAIL)).assertIsDisplayed()
    }

    /**
     * Regression test for #160: under the test rule, the launcher's coroutines come back to the main
     * thread after work elsewhere, as they do in the app. The old rule resumed them on the worker
     * thread instead, so an icon that finished loading could lay out the screen there while the main
     * thread drew it, and the launcher crashed with "performMeasureAndLayout called during measure
     * layout". That race itself can't be triggered on demand; this pins down the thread it needs.
     */
    @Test
    fun launcherCoroutinesComeBackToTheMainThread() {
        waitFor(favoritesHint)
        val composition = compose.runOnUiThread {
            compose.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0).findViewTreeCompositionContext()
        }
        checkNotNull(composition) { "the launcher's content has no composition" }
        val resumedOn = AtomicReference<Thread>()
        compose.runOnUiThread {
            CoroutineScope(composition.effectCoroutineContext).launch(start = CoroutineStart.UNDISPATCHED) {
                // Long enough that this coroutine has suspended first: an instant block would let it carry on
                // where it is without resuming at all.
                withContext(Dispatchers.Default) { Thread.sleep(WORKER_MS) }
                resumedOn.set(Thread.currentThread())
            }
        }
        // Started undispatched, the coroutine is on the worker by now. Let it come back while the test
        // drives no frames, like an icon finishing on its own: the old rule only steered a coroutine
        // back to the main thread when it resumed during a test frame, so a wait that runs frames
        // meanwhile (waitUntil) could hide the bug. The new rule holds it until the wait below.
        SystemClock.sleep(WORKER_MS * 10)
        compose.waitUntil("the coroutine is back from the worker thread", TIMEOUT_MS) { resumedOn.get() != null }
        assertEquals(Looper.getMainLooper().thread, resumedOn.get())
    }

    /**
     * Regression test for #157: a wait that runs while the launcher is paused keeps waiting for it to
     * resume, instead of failing at once with "No compose hierarchies found".
     */
    @Test
    fun waitingCarriesOnWhileTheLauncherIsPaused() {
        waitFor(favoritesHint)
        val scenario = compose.activityRule.scenario
        scenario.moveToState(Lifecycle.State.STARTED)
        check(count(favoritesHint) == null) { "Compose still finds the launcher's hierarchy while it's paused" }

        // An exception on this thread would crash the instrumentation, so it's rethrown here instead.
        var resumeFailure: Throwable? = null
        val resume = thread {
            try {
                SystemClock.sleep(PAUSE_MS)
                scenario.moveToState(Lifecycle.State.RESUMED)
            } catch (e: Throwable) {
                resumeFailure = e
            }
        }
        try {
            waitFor(favoritesHint)
        } finally {
            resume.join()
            resumeFailure?.let { throw it }
        }
    }

    /**
     * Regression test for #157: [searchFor] leaves no keyboard up or on its way, so nothing moves the
     * results under a later press. It pins down what the helper promises; the race itself depends on
     * how slowly the keyboard starts and can't be reproduced on demand.
     */
    @Test
    fun searchLeavesNoKeyboardToMoveTheResults() {
        waitFor(favoritesHint)
        searchFor("sett")
        waitFor(item(SETTINGS))
        val settings = compose.onAllNodes(item(SETTINGS)).onFirst()
        val before = settings.fetchSemanticsNode().boundsInRoot

        // A fixed wait on purpose: time for a keyboard still on its way to show up and move the row.
        SystemClock.sleep(KEYBOARD_GRACE_MS)
        compose.waitForIdle()
        check(!keyboardShown()) { "The keyboard came up after typing" }
        check(settings.fetchSemanticsNode().boundsInRoot == before) { "The result moved after typing" }
    }

    @Test
    fun searchFindsAnAppAndClearingGoesBackToFavorites() {
        waitFor(favoritesHint)
        typeInSearch("sett")
        waitFor(item(SETTINGS))
        waitGone(favoritesHint)

        typeInSearch("zzqqxx")
        waitFor(hasText(string(R.string.no_results), ignoreCase = true))

        search.performTextClearance()
        waitFor(favoritesHint)
    }

    @Test
    fun railOpensAllAppsAtTheLetterAndBackReturns() {
        waitFor(favoritesHint)
        val rail = compose.onNode(hasTestTag(TestTags.ALPHABET_RAIL))
        rail.performTouchInput {
            // Middle of S's slot; letters share the rail's height equally.
            val slot = height.toFloat() / AppIndex.RAIL.size
            click(Offset(centerX, slot * (AppIndex.RAIL.indexOf('S') + 0.5f)))
        }
        waitFor(item(SETTINGS))
        compose.onAllNodes(item(SETTINGS)).onFirst().assertIsDisplayed()
        waitGone(favoritesHint)

        back()
        waitFor(favoritesHint)
    }

    @Test
    fun homeIntentResetsToFavorites() {
        waitFor(favoritesHint)
        typeInSearch("sett")
        waitFor(item(SETTINGS))

        val home = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .setClass(compose.activity, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        compose.activity.startActivity(home)
        waitFor(favoritesHint)
    }

    @Test
    fun pagesSwipeToNewsAndWidgetsAndBackReturnsToMain() {
        waitFor(favoritesHint)
        val pager = compose.onNode(hasTestTag(TestTags.HOME_PAGER))
        val newsTitle = hasText(string(R.string.news_title), ignoreCase = true)

        pager.performTouchInput { swipeRight() }
        compose.waitForIdle()
        compose.onAllNodes(newsTitle).onFirst().assertIsDisplayed()
        search.assertIsNotDisplayed()
        back()
        search.assertIsDisplayed()

        // Not from the right edge: that's the A-Z rail, which keeps the touch.
        pager.performTouchInput { swipeLeft(startX = width * 0.7f, endX = 0f) }
        compose.waitForIdle()
        search.assertIsNotDisplayed()
        compose.onAllNodes(newsTitle).onFirst().assertIsNotDisplayed()
        back()
        search.assertIsDisplayed()
    }

    @Test
    fun addingAFavoriteShowsItAndKeepsItAfterRecreation() {
        waitFor(favoritesHint)
        searchFor("sett")
        longPress(item(SETTINGS))
        tap(item(string(R.string.menu_favorites)))
        val always = item(string(R.string.scenes_always)) and isToggleable()
        tap(always)
        waitFor(always and isOn())
        closeSheet(always)
        search.performTextClearance()

        waitFor(item(SETTINGS))
        waitGone(favoritesHint)

        compose.activityRule.scenario.recreate()
        waitFor(item(SETTINGS))
        waitGone(favoritesHint)
    }

    @Test
    fun scenesExplainThemselvesAndOneCanBePaused() {
        waitFor(favoritesHint)
        searchFor("sett")
        longPress(item(SETTINGS))
        tap(item(string(R.string.menu_favorites)))
        val newScene = hasSetTextAction() and !hasTestTag(TestTags.SEARCH_FIELD)
        waitFor(newScene)
        compose.onNode(newScene).performTextInput(SCENE)
        tap(item(string(R.string.scenes_add)))
        val sceneRow = item(SCENE) and isToggleable()
        waitFor(sceneRow and isOn())
        closeSheet(sceneRow)
        search.performTextClearance()
        // Clearing focuses the search field; a keyboard still coming up would move the line under the tap.
        leaveSearchField()

        // No scene is on, so the scene line names Default; it opens the picker, then the settings.
        val sceneLine = item(string(R.string.scenes_always))
        tap(sceneLine)
        waitFor(hasText(string(R.string.scenes_manual_note)))
        tap(item(string(R.string.scenes_edit)))
        waitFor(hasText(string(R.string.scenes_intro)))
        waitFor(hasText(string(R.string.scenes_always_note), ignoreCase = true))
        tap(item(SCENE))
        waitFor(hasText(string(R.string.scenes_rules_note)))
        val paused = item(string(R.string.scenes_paused)) and isToggleable()
        tap(paused)
        waitFor(paused and isOn())
        waitFor(hasText(string(R.string.scenes_paused_note)))
        // Until turned off at first; the picker starts a week from today, so Save pauses it for a week.
        val noEnd = item(string(R.string.scenes_paused_no_end))
        waitFor(noEnd and isSelected())
        tap(item(string(R.string.scenes_paused_until_date)))
        tap(hasTestTag(TestTags.PAUSE_DATE_SAVE))
        waitGone(item(string(R.string.scenes_paused_until_date)))
        waitFor(noEnd and !isSelected())
        closeSheet(paused)

        // Saved: still paused after the activity is recreated.
        compose.activityRule.scenario.recreate()
        // The line shows once the stored scenes are read; the new activity may focus search again.
        waitFor(sceneLine)
        leaveSearchField()
        tap(sceneLine)
        tap(item(string(R.string.scenes_edit)))
        tap(item(SCENE))
        waitFor(paused and isOn())
        waitFor(noEnd and !isSelected())
    }

    @Test
    fun aTagFindsItsAppsFromSearch() {
        waitFor(favoritesHint)
        searchFor("sett")
        longPress(item(SETTINGS))
        tap(item(string(R.string.menu_tags)))
        val newTag = hasSetTextAction() and !hasTestTag(TestTags.SEARCH_FIELD)
        waitFor(newTag)
        compose.onNode(newTag).performTextInput(TAG)
        tap(item(string(R.string.tags_add)))
        // The new tag is listed, ticked, in the sheet.
        val sheetRow = item(TAG) and isToggleable()
        waitFor(sheetRow and isOn())
        closeSheet(sheetRow)

        searchFor(TAG.lowercase())
        // The tag is a result (and a chip on the app's row); either opens it, listing its apps.
        tap(item(TAG), first = true)
        val header = hasText("# $TAG", ignoreCase = true)
        waitFor(header)
        waitFor(item(SETTINGS))

        back() // Closes the tag, back to the results.
        waitGone(header)
        waitFor(item(TAG))
    }

    @Test
    fun styleChangesApplyAndSurviveRecreation() {
        waitFor(favoritesHint)
        val changeStyle = SemanticsMatcher("long-click label is Change style") {
            it.config.getOrElseNullable(SemanticsActions.OnLongClick) { null }?.label == string(R.string.style_change)
        }
        longPress(changeStyle)
        val serif = item(string(R.string.look_serif))
        tap(serif)
        // Saved, then read back from storage.
        waitFor(serif and isSelected())
        closeSheet(serif)

        compose.activityRule.scenario.recreate()
        longPress(changeStyle)
        waitFor(serif and isSelected())
    }

    @Test
    fun boldWallpapersOnlyFollowTheTheme() {
        waitFor(favoritesHint)
        val changeStyle = SemanticsMatcher("long-click label is Change style") {
            it.config.getOrElseNullable(SemanticsActions.OnLongClick) { null }?.label == string(R.string.style_change)
        }
        longPress(changeStyle)
        val followTheme = item(string(R.string.wallpaper_follow_theme))
        val homeScreen = item(string(R.string.wallpaper_target_home))

        // A quiet design can also be set as a still picture...
        openMenu(DesignWallpaper.Horizon, followTheme)
        waitFor(homeScreen)
        back()
        waitGone(followTheme)

        // ...but a bold one needs the live wallpaper to know where the favorites end.
        openMenu(DesignWallpaper.Signal, followTheme)
        waitForCount(homeScreen, "is absent", MENU_WAIT_MS) { it == 0 }
    }

    /**
     * Scrolls the sheet to the wallpaper row and the row to [design]: on a small screen the row is below the
     * fold, and a tile off to the side isn't composed. Then taps it until its menu, recognised by [shows],
     * opens: a tap while the sheet still moves can miss.
     */
    private fun openMenu(design: DesignWallpaper, shows: SemanticsMatcher) {
        val row = hasTestTag(TestTags.WALLPAPER_ROW)
        waitFor(row)
        compose.onNode(row).performScrollTo().performScrollToKey(design.name)
        val tile = item(string(design.label))
        waitFor(tile)
        repeat(MENU_TRIES) {
            compose.onAllNodes(tile).onFirst().performScrollTo().performClick()
            if (runCatching { waitForCount(shows, "exists", MENU_WAIT_MS) { it > 0 } }.isSuccess) return
        }
        waitFor(shows)
    }

    private companion object {
        fun Throwable.isNoHierarchies(): Boolean =
            generateSequence(this) { it.cause }.any { it.message?.startsWith(NO_HIERARCHIES) == true }

        const val NO_HIERARCHIES = "No compose hierarchies found"
        const val TIMEOUT_MS = 10_000L
        const val SHEET_BACK_PRESSES = 3
        const val MENU_TRIES = 3
        const val MENU_WAIT_MS = 3_000L
        /** How long the regression test keeps the launcher paused: well within [TIMEOUT_MS]. */
        const val PAUSE_MS = 1_000L
        /** How long the regression test gives a late keyboard to show up. */
        const val KEYBOARD_GRACE_MS = 3_000L
        const val WORKER_MS = 50L
        const val SETTINGS = "Settings"
        const val TAG = "Tools"
        const val SCENE = "Trip"
    }
}
