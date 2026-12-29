package com.dmteam.waselagent.core

import android.content.Context
import com.dmteam.waselagent.service.WaselAccessibilityService
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MemoryItem(
    val timestamp: String,
    val note: String,
    val screenText: String
)

object ScreenMemoryStore {
    private const val PREF = "wasel_screen_memory"
    private const val KEY_ITEMS = "items_json"

    fun saveCurrentScreen(ctx: Context, note: String = ""): String {
        val screen = WaselAccessibilityService.instance?.readScreenElements(maxItems = 40)
            ?: return "ERROR: فعّل صلاحية Accessibility عشان أقرأ الشاشة وأحفظها."
        if (screen.startsWith("BLOCKED:")) return screen

        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val entry = JSONObject()
            .put("timestamp", stamp)
            .put("note", note.ifBlank { "لقطة محفوظة" })
            .put("screenText", screen.take(900))

        val prefs = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(prefs.getString(KEY_ITEMS, "[]")) }.getOrElse { JSONArray() }
        val updated = JSONArray().put(entry)
        for (i in 0 until arr.length().coerceAtMost(49)) {
            updated.put(arr.getJSONObject(i))
        }
        prefs.edit().putString(KEY_ITEMS, updated.toString()).apply()
        return "OK: حفظت الشاشة في ذاكرة WASEL (${stamp}) باسم '${entry.optString("note")}'"
    }

    fun search(ctx: Context, query: String): String {
        val items = listAll(ctx)
        if (items.isEmpty()) return "الذاكرة فاضية لسه — قول 'احفظ ده' وإنت فاتح أي شاشة."
        val q = query.trim().lowercase()
        val matches = if (q.isEmpty()) items.take(5) else items.filter {
            it.note.lowercase().contains(q) || it.screenText.lowercase().contains(q)
        }.take(5)
        if (matches.isEmpty()) return "ملاقيتش حاجة في الذاكرة فيها '$query'."
        return matches.joinToString("\n\n") {
            "[${it.timestamp}] ${it.note}:\n${it.screenText.take(180)}"
        }
    }

    fun listAll(ctx: Context): List<MemoryItem> {
        val prefs = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(prefs.getString(KEY_ITEMS, "[]")) }.getOrElse { return emptyList() }
        val out = mutableListOf<MemoryItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(MemoryItem(o.optString("timestamp"), o.optString("note"), o.optString("screenText")))
        }
        return out
    }
}
