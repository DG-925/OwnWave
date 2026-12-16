package com.ownwave.app.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Saves / restores everything personal (playlists, likes, play counts, stats, custom order,
 * lyrics fixes and settings) as one JSON file the user keeps wherever they like.
 */
object Backup {
    private val prefFiles = listOf("history", "settings", "song_order", "effects", "library", "playback", "lyrics", "updates", "online_art")

    suspend fun export(context: Context, target: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject().put("app", "Own Wave").put("version", 1)
            val prefs = JSONObject()
            for (name in prefFiles) {
                val all = context.getSharedPreferences(name, Context.MODE_PRIVATE).all
                val o = JSONObject()
                all.forEach { (k, v) ->
                    val typed = when (v) {
                        is Boolean -> JSONObject().put("t", "b").put("v", v)
                        is Int -> JSONObject().put("t", "i").put("v", v)
                        is Long -> JSONObject().put("t", "l").put("v", v)
                        is Float -> JSONObject().put("t", "f").put("v", v.toDouble())
                        is String -> JSONObject().put("t", "s").put("v", v)
                        is Set<*> -> JSONObject().put("t", "set").put("v", JSONArray(v.map { it.toString() }))
                        else -> null
                    }
                    if (typed != null) o.put(k, typed)
                }
                prefs.put(name, o)
            }
            root.put("prefs", prefs)
            File(context.filesDir, "playlists.json").takeIf { it.exists() }?.let { root.put("playlists", JSONArray(it.readText())) }
            context.contentResolver.openOutputStream(target, "wt")!!.use { it.write(root.toString(1).toByteArray()) }
            Unit
        }
    }

    suspend fun restore(context: Context, source: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val text = context.contentResolver.openInputStream(source)!!.use { it.readBytes().decodeToString() }
            val root = JSONObject(text)
            require(root.optString("app") == "Own Wave") { "That isn't an Own Wave backup" }
            val prefs = root.getJSONObject("prefs")
            for (name in prefs.keys()) {
                if (name !in prefFiles) continue
                val o = prefs.getJSONObject(name)
                val ed = context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
                for (k in o.keys()) {
                    val e = o.getJSONObject(k)
                    when (e.getString("t")) {
                        "b" -> ed.putBoolean(k, e.getBoolean("v"))
                        "i" -> ed.putInt(k, e.getInt("v"))
                        "l" -> ed.putLong(k, e.getLong("v"))
                        "f" -> ed.putFloat(k, e.getDouble("v").toFloat())
                        "s" -> ed.putString(k, e.getString("v"))
                        "set" -> ed.putStringSet(k, e.getJSONArray("v").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() })
                    }
                }
                ed.commit()
            }
            root.optJSONArray("playlists")?.let { File(context.filesDir, "playlists.json").writeText(it.toString()) }
            Unit
        }
    }
}
