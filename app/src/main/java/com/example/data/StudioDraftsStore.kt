package com.example.data

import android.content.Context
import com.example.model.StudioDraft
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

class StudioDraftsStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, "ytok_studio_drafts.json")

    fun loadAll(): List<StudioDraft> {
        if (!file.exists()) return emptyList()
        return try {
            val raw = file.readText()
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        StudioDraft(
                            id = obj.getString("id"),
                            sourceUri = obj.getString("sourceUri"),
                            totalDurationMs = obj.optLong("totalDurationMs", 15_000L),
                            trimStartMs = obj.optLong("trimStartMs", 0L),
                            trimEndMs = obj.optLong("trimEndMs", 15_000L),
                            playbackSpeed = obj.optDouble("playbackSpeed", 1.0).toFloat(),
                            rotationDegrees = obj.optInt("rotationDegrees", 0),
                            filterId = obj.optString("filterId", "ORIGINAL"),
                            overlayText = obj.optString("overlayText", ""),
                            overlayColorHex = obj.optLong("overlayColorHex", 0xFFFF2A6DL),
                            stickerEmoji = obj.optString("stickerEmoji", ""),
                            musicTrackName = obj.optString("musicTrackName", "NONE"),
                            muteOriginalAudio = obj.optBoolean("muteOriginalAudio", false),
                            caption = obj.optString("caption", ""),
                            hashtags = obj.optString("hashtags", ""),
                            category = obj.optString("category", "سينمائي"),
                            savedAtMs = obj.optLong("savedAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }.sortedByDescending { it.savedAtMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun save(draft: StudioDraft): List<StudioDraft> {
        val current = loadAll().filterNot { it.id == draft.id }
        val updated = (listOf(draft) + current).take(20)
        persist(updated)
        return updated
    }

    fun delete(draftId: String): List<StudioDraft> {
        val updated = loadAll().filterNot { it.id == draftId }
        persist(updated)
        return updated
    }

    private fun persist(drafts: List<StudioDraft>) {
        try {
            val arr = JSONArray()
            drafts.forEach { d ->
                arr.put(
                    JSONObject().apply {
                        put("id", d.id)
                        put("sourceUri", d.sourceUri)
                        put("totalDurationMs", d.totalDurationMs)
                        put("trimStartMs", d.trimStartMs)
                        put("trimEndMs", d.trimEndMs)
                        put("playbackSpeed", d.playbackSpeed.toDouble())
                        put("rotationDegrees", d.rotationDegrees)
                        put("filterId", d.filterId)
                        put("overlayText", d.overlayText)
                        put("overlayColorHex", d.overlayColorHex)
                        put("stickerEmoji", d.stickerEmoji)
                        put("musicTrackName", d.musicTrackName)
                        put("muteOriginalAudio", d.muteOriginalAudio)
                        put("caption", d.caption)
                        put("hashtags", d.hashtags)
                        put("category", d.category)
                        put("savedAtMs", d.savedAtMs)
                    }
                )
            }
            file.writeText(arr.toString())
        } catch (_: Exception) {
        }
    }
}
