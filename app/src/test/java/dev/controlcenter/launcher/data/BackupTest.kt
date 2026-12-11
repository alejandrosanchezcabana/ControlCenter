package dev.controlcenter.launcher.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupTest {

    private val stores: Map<String, StoreValues> = mapOf(
        "favorites" to mapOf("scenes" to "{\"groups\":[]}", "scene_override" to "x"),
        "tags" to mapOf("tags" to "0/a\tWork"),
        "news" to mapOf("feeds" to "https://a\nhttps://b", "disabled" to "", "catalog_version" to 3),
        "style" to mapOf("clock" to "Classic", "look" to "Serif"),
        "wallpaper" to mapOf("theme_design" to "Ruler"),
    )

    @Test
    fun everyTypeRoundTrips() {
        val values: StoreValues = mapOf(
            "s" to "text",
            "i" to 7,
            "l" to (1L shl 40),
            "b" to true,
            "f" to 1.5f,
            "d" to 2.25,
            "set" to setOf("b", "a"),
        )
        val read = Backup.decode(Backup.encode(mapOf("style" to values), exportedAt = 1L))
        assertEquals(BackupRead.Ok(mapOf("style" to values)), read)
    }

    @Test
    fun settingsRoundTrip() {
        assertEquals(BackupRead.Ok(stores), Backup.decode(Backup.encode(stores, exportedAt = 1L)))
    }

    @Test
    fun onlyCarriedStoresAndKeysAreWritten() {
        val withExtras = stores + mapOf(
            "widgets" to mapOf("row" to "1,2"),
            "wallpaper" to mapOf("theme_design" to "Ruler", "light_still_id" to 42),
        )
        val json = JSONObject(Backup.encode(withExtras, exportedAt = 1L)).getJSONObject("stores")
        assertEquals(setOf("favorites", "tags", "news", "style", "wallpaper"), json.keys().asSequence().toSet())
        assertEquals(setOf("theme_design"), json.getJSONObject("wallpaper").keys().asSequence().toSet())
    }

    @Test
    fun uncarriedStoresAndKeysInAFileAreIgnored() {
        val file = JSONObject(Backup.encode(stores, exportedAt = 1L))
        val storesJson = file.getJSONObject("stores")
        storesJson.put("widgets", JSONObject().put("row", JSONObject().put("type", "string").put("value", "1")))
        storesJson.getJSONObject("wallpaper").put("light_still_id", JSONObject().put("type", "int").put("value", 42))
        assertEquals(BackupRead.Ok(stores), Backup.decode(file.toString()))
    }

    @Test
    fun otherFilesAreNotBackups() {
        assertEquals(BackupRead.NotABackup, Backup.decode(""))
        assertEquals(BackupRead.NotABackup, Backup.decode("not json"))
        assertEquals(BackupRead.NotABackup, Backup.decode("[1, 2]"))
        assertEquals(BackupRead.NotABackup, Backup.decode("{\"format\":\"other\",\"version\":1,\"stores\":{}}"))
        assertEquals(BackupRead.NotABackup, Backup.decode("{\"format\":\"threefold-settings\",\"version\":1}"))
        assertEquals(BackupRead.NotABackup, Backup.decode("{\"format\":\"threefold-settings\",\"version\":0,\"stores\":{}}"))
    }

    @Test
    fun damagedValuesRejectTheWholeFile() {
        fun withStyleValue(entry: JSONObject): String {
            val file = JSONObject(Backup.encode(stores, exportedAt = 1L))
            file.getJSONObject("stores").getJSONObject("style").put("clock", entry)
            return file.toString()
        }
        assertEquals(BackupRead.NotABackup, Backup.decode(withStyleValue(JSONObject().put("type", "int").put("value", "x"))))
        assertEquals(BackupRead.NotABackup, Backup.decode(withStyleValue(JSONObject().put("type", "bytes").put("value", "x"))))
        assertEquals(BackupRead.NotABackup, Backup.decode(withStyleValue(JSONObject().put("type", "string"))))
        assertEquals(
            BackupRead.NotABackup,
            Backup.decode(withStyleValue(JSONObject().put("type", "int").put("value", Long.MAX_VALUE))),
        )
    }

    @Test
    fun aKnownKeyWithAnotherTypeRejectsTheFile() {
        val file = JSONObject(Backup.encode(stores, exportedAt = 1L))
        file.getJSONObject("stores").getJSONObject("style").put("clock", JSONObject().put("type", "int").put("value", 1))
        assertEquals(BackupRead.NotABackup, Backup.decode(file.toString()))

        val news = JSONObject(Backup.encode(stores, exportedAt = 1L))
        news.getJSONObject("stores").getJSONObject("news")
            .put("catalog_version", JSONObject().put("type", "string").put("value", "3"))
        assertEquals(BackupRead.NotABackup, Backup.decode(news.toString()))
    }

    @Test
    fun deeplyNestedFilesAreNotBackups() {
        // The JVM's org.json stops at a depth limit; Android's overflows the stack instead, which
        // SettingsBackupTest covers on the device.
        val depth = 200_000
        val text = "{\"a\":" + "[".repeat(depth) + "]".repeat(depth) + "}"
        assertEquals(BackupRead.NotABackup, Backup.decode(text))
    }

    @Test
    fun newerFormatIsTooNew() {
        assertEquals(BackupRead.TooNew, Backup.decode("{\"format\":\"threefold-settings\",\"version\":2,\"stores\":{}}"))
    }
}
