package dev.controlcenter.launcher.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.controlcenter.launcher.news.FeedStore
import dev.controlcenter.launcher.scenes.SceneStore
import dev.controlcenter.launcher.scenes.Scenes
import dev.controlcenter.launcher.style.ClockStyle
import dev.controlcenter.launcher.style.LookStyle
import dev.controlcenter.launcher.style.StyleStore
import dev.controlcenter.launcher.tags.TagStore
import dev.controlcenter.launcher.wallpaper.DesignWallpaper
import dev.controlcenter.launcher.wallpaper.WallpaperStore
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Export, change everything, import: every carried setting comes back, and what isn't carried
 * (the light wallpaper id) is left as it is. The orchestrator clears the app's data before each test.
 */
@RunWith(AndroidJUnit4::class)
class SettingsBackupTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun importBringsBackWhatWasExported() = runTest {
        val scenes = SceneStore(context)
        val tags = TagStore(context)
        val feeds = FeedStore(context)
        val style = StyleStore(context)
        val wallpaper = WallpaperStore(context)

        scenes.edit { Scenes.setPaused(Scenes.addScene(Scenes.setAlways(it, "0/a", true), "s1", "Work", firstApp = "0/b"), "s1", true) }
        tags.add("0/a", "Work")
        feeds.add("https://example.com/feed.xml")
        style.setClock(ClockStyle.Classic)
        style.setLook(LookStyle.Serif)
        val design = DesignWallpaper.entries.first { it != DesignWallpaper.Horizon }
        wallpaper.setThemeDesign(design)

        val savedScenes = scenes.stored.first().config
        val savedTags = tags.tags.first()
        val savedFeeds = feeds.feeds.first()
        val savedStyle = style.settings.first()

        val backup = SettingsBackup(context)
        val file = ByteArrayOutputStream().also { backup.export(it) }.toByteArray()

        // Change every store, including a key the file must not touch.
        scenes.edit { Scenes.setAlways(it, "0/c", true) }
        tags.delete("Work")
        feeds.remove("https://example.com/feed.xml")
        style.setClock(ClockStyle.Industrial)
        wallpaper.setThemeDesign(DesignWallpaper.Horizon)
        wallpaper.setLightStillId(42)

        val read = backup.read(ByteArrayInputStream(file))
        assertTrue(read is BackupRead.Ok)
        backup.restore(read as BackupRead.Ok)

        assertEquals(savedScenes, SceneStore(context).stored.first().config)
        assertEquals(savedTags, TagStore(context).tags.first())
        assertEquals(savedFeeds, FeedStore(context).feeds.first())
        assertEquals(savedStyle, StyleStore(context).settings.first())
        assertEquals(design, WallpaperStore(context).themeDesign.first())
        assertEquals(42, WallpaperStore(context).lightStillId.first())
    }

    @Test
    fun anotherFileChangesNothing() = runTest {
        val style = StyleStore(context)
        style.setClock(ClockStyle.Classic)
        val backup = SettingsBackup(context)
        assertEquals(BackupRead.NotABackup, backup.read(ByteArrayInputStream("hello".toByteArray())))
        assertEquals(ClockStyle.Classic, style.settings.first().clock)
    }
}
