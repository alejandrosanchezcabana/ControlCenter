package dev.controlcenter.launcher.home

import android.content.Intent
import android.view.KeyEvent
import androidx.annotation.StringRes
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.controlcenter.launcher.MainActivity
import dev.controlcenter.launcher.R
import dev.controlcenter.launcher.apps.AppIndex
import dev.controlcenter.launcher.ui.TestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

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

    private fun waitFor(matcher: SemanticsMatcher) =
        compose.waitUntilAtLeastOneExists(matcher, timeoutMillis = TIMEOUT_MS)

    private fun waitGone(matcher: SemanticsMatcher) =
        compose.waitUntilDoesNotExist(matcher, timeoutMillis = TIMEOUT_MS)

    private val search: SemanticsNodeInteraction get() = compose.onNode(hasTestTag(TestTags.SEARCH_FIELD))

    private val favoritesHint get() = hasText(string(R.string.favorites_empty), ignoreCase = true)

    private fun searchFor(query: String) {
        search.performTextClearance()
        search.performTextInput(query)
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
            if (runCatching { compose.waitUntilDoesNotExist(inSheet, timeoutMillis = 2_000) }.isSuccess) return
        }
        waitGone(inSheet)
    }

    @Test
    fun freshInstallShowsTheFavoritesHintAndSearch() {
        waitFor(favoritesHint)
        search.assertIsDisplayed()
        compose.onNode(hasTestTag(TestTags.ALPHABET_RAIL)).assertIsDisplayed()
    }

    @Test
    fun searchFindsAnAppAndClearingGoesBackToFavorites() {
        waitFor(favoritesHint)
        searchFor("sett")
        waitFor(item(SETTINGS))
        waitGone(favoritesHint)

        searchFor("zzqqxx")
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
        searchFor("sett")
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
        compose.onNode(item(string(R.string.menu_favorites))).performClick()
        waitFor(item(string(R.string.scenes_always)))
        val always = item(string(R.string.scenes_always)) and isToggleable()
        compose.onNode(always).performClick()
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
    fun aTagFindsItsAppsFromSearch() {
        waitFor(favoritesHint)
        searchFor("sett")
        longPress(item(SETTINGS))
        compose.onNode(item(string(R.string.menu_tags))).performClick()
        val newTag = hasSetTextAction() and !hasTestTag(TestTags.SEARCH_FIELD)
        waitFor(newTag)
        compose.onNode(newTag).performTextInput(TAG)
        compose.onNode(item(string(R.string.tags_add))).performClick()
        // The new tag is listed, ticked, in the sheet.
        val sheetRow = item(TAG) and isToggleable()
        waitFor(sheetRow and isOn())
        closeSheet(sheetRow)

        searchFor(TAG.lowercase())
        // The tag is a result (and a chip on the app's row); either opens it, listing its apps.
        waitFor(item(TAG))
        compose.onAllNodes(item(TAG)).onFirst().performClick()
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
        waitFor(serif)
        compose.onNode(serif).performClick()
        // Saved, then read back from storage.
        waitFor(serif and isSelected())
        closeSheet(serif)

        compose.activityRule.scenario.recreate()
        longPress(changeStyle)
        waitFor(serif and isSelected())
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
        const val SHEET_BACK_PRESSES = 3
        const val SETTINGS = "Settings"
        const val TAG = "Tools"
    }
}
