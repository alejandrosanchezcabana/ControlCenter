package dev.controlcenter.launcher.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** One store's saved values by key: String, Int, Long, Boolean, Float, Double or Set<String>. */
typealias StoreValues = Map<String, Any>

/** The result of reading a settings file. */
sealed interface BackupRead {
    /** The stores in the file, already narrowed to what [Backup] carries. */
    data class Ok(val stores: Map<String, StoreValues>) : BackupRead

    /** Not a settings file, or a damaged one. */
    data object NotABackup : BackupRead

    /** Written by a newer build in a format this one doesn't know. */
    data object TooNew : BackupRead
}

/**
 * The settings file: which stores and keys it carries, and its JSON form. Every value keeps its
 * type, so a restore writes back exactly what was saved, including keys this build doesn't use
 * yet. Only settings travel: widgets (their ids belong to this install), the news cache and
 * per-device state such as which still wallpaper is light are left out.
 */
object Backup {
    const val FORMAT = "threefold-settings"
    const val VERSION = 1

    /** The largest file read on import; a real one is a few kilobytes. */
    const val MAX_BYTES = 1 shl 20

    /** The stores carried, with the keys carried for each (null: all of them). */
    val STORES: Map<String, Set<String>?> = mapOf(
        "favorites" to null,
        "tags" to null,
        "news" to null,
        "style" to null,
        "wallpaper" to setOf("theme_design"),
    )

    /**
     * The type each key this build reads must have. A file with another type for one of these is
     * refused: the stores cast what they read, so a wrong type would crash the home screen.
     */
    val KNOWN_TYPES: Map<String, Map<String, String>> = mapOf(
        "favorites" to mapOf("keys" to "string", "scenes" to "string", "scenes_unreadable" to "string", "scene_override" to "string"),
        "tags" to mapOf("tags" to "string"),
        "news" to mapOf("feeds" to "string", "disabled" to "string", "catalog_version" to "int"),
        "style" to mapOf("clock" to "string", "look" to "string", "icons" to "string"),
        "wallpaper" to mapOf("theme_design" to "string"),
    )

    fun carries(store: String, key: String): Boolean =
        store in STORES && STORES[store].let { it == null || key in it }

    /** [stores] narrowed to what's carried, as the file's text. */
    fun encode(stores: Map<String, StoreValues>, exportedAt: Long): String {
        val json = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("exportedAt", exportedAt)
        val storesJson = JSONObject()
        for ((store, values) in stores) {
            if (store !in STORES) continue
            val valuesJson = JSONObject()
            for ((key, value) in values) {
                if (!carries(store, key)) continue
                encodeValue(value)?.let { valuesJson.put(key, it) }
            }
            storesJson.put(store, valuesJson)
        }
        return json.put("stores", storesJson).toString(2)
    }

    fun decode(text: String): BackupRead {
        val json = try {
            JSONObject(text)
        } catch (_: JSONException) {
            return BackupRead.NotABackup
        } catch (_: StackOverflowError) {
            // Deeply nested arrays or objects: the parser recurses once per level.
            return BackupRead.NotABackup
        }
        if (json.optString("format") != FORMAT) return BackupRead.NotABackup
        val version = json.optInt("version", 0)
        if (version > VERSION) return BackupRead.TooNew
        if (version < 1) return BackupRead.NotABackup
        val storesJson = json.optJSONObject("stores") ?: return BackupRead.NotABackup
        val stores = buildMap {
            for (store in storesJson.keys()) {
                if (store !in STORES) continue
                val valuesJson = storesJson.optJSONObject(store) ?: return BackupRead.NotABackup
                val values = buildMap {
                    for (key in valuesJson.keys()) {
                        if (!carries(store, key)) continue
                        val entry = valuesJson.optJSONObject(key) ?: return BackupRead.NotABackup
                        val known = KNOWN_TYPES[store]?.get(key)
                        if (known != null && entry.optString("type") != known) return BackupRead.NotABackup
                        put(key, decodeValue(entry) ?: return BackupRead.NotABackup)
                    }
                }
                put(store, values)
            }
        }
        return BackupRead.Ok(stores)
    }

    private fun encodeValue(value: Any): JSONObject? {
        val (type, encoded) = when (value) {
            is String -> "string" to value
            is Int -> "int" to value
            is Long -> "long" to value
            is Boolean -> "boolean" to value
            is Float -> "float" to value.toDouble()
            is Double -> "double" to value
            is Set<*> -> {
                if (value.any { it !is String }) return null
                "stringSet" to JSONArray(value.sortedBy { it as String })
            }
            else -> return null
        }
        return JSONObject().put("type", type).put("value", encoded)
    }

    private fun decodeValue(entry: JSONObject): Any? {
        if (!entry.has("value")) return null
        val value = entry.get("value")
        return when (entry.optString("type")) {
            "string" -> value as? String
            "int" -> (value as? Number)?.takeIf { it.toLong() in Int.MIN_VALUE..Int.MAX_VALUE }?.toInt()
            "long" -> (value as? Number)?.toLong()
            "boolean" -> value as? Boolean
            "float" -> (value as? Number)?.toFloat()
            "double" -> (value as? Number)?.toDouble()
            "stringSet" -> (value as? JSONArray)?.let { array ->
                (0 until array.length()).map { array.opt(it) as? String ?: return null }.toSet()
            }
            else -> null
        }
    }
}
