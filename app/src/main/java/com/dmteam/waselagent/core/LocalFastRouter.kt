package com.dmteam.waselagent.core

import android.content.Context
import org.json.JSONObject

object LocalFastRouter {

    fun tryExecute(ctx: Context, raw: String): String? {
        val text = raw.trim().lowercase()
        if (text.isEmpty()) return null

        // 1. Secret SOS trigger check (user-configured)
        val secret = SosEmergencyManager.getSecretWord(ctx)
        if (secret.isNotBlank() && text.contains(secret)) {
            return WaselTools.execute(ctx, "trigger_sos", JSONObject())
        }

        // 2. Smart Screen Memory
        if (text.startsWith("احفظ ده") || text.startsWith("احفظ الشاشة") || text.startsWith("save screen")) {
            val note = text.removePrefix("احفظ ده").removePrefix("احفظ الشاشة").removePrefix("save screen").trim()
            return WaselTools.execute(ctx, "save_screen_memory", JSONObject().put("note", note))
        }
        if (text.contains("في الذاكرة") || text.contains("اللي حفظته") || text.startsWith("ذاكرة ")) {
            val q = text.replace("في الذاكرة", "").replace("اللي حفظته", "").removePrefix("ذاكرة ").trim()
            return WaselTools.execute(ctx, "search_screen_memory", JSONObject().put("query", q))
        }

        // 3. Voice Macros (1-sentence chains)
        for (preset in listOf("المذاكرة", "مذاكرة", "الجيم", "جيم", "النوم", "الطريق", "الشغل", "study", "gym", "sleep", "drive", "work")) {
            if (text.contains("وضع $preset") || text == preset) {
                return WaselTools.execute(ctx, "run_macro", JSONObject().put("preset", preset))
            }
        }

        // 4. Instant Screen Digest / Live Translate (delegates with screen text to Gemini Live)
        if (text.contains("لخصلي ده") || text.contains("لخص الشاشة") || text.contains("summarize screen")) {
            return WaselTools.execute(ctx, "read_screen", JSONObject())
        }

        // 5. Developer / smart contact calling
        if (text.contains("اكلم المطور") || text.contains("أكلم المطور") || text.contains("كلم المطور") || text.contains("call developer")) {
            return WaselTools.execute(ctx, "call_developer", JSONObject())
        }
        for (p in listOf("اتصل ب ", "اتصل بـ ", "رن على ", "رن علي ", "عايز اتواصل ب ", "عايز اكلم ", "call ")) {
            if (text.startsWith(p)) {
                val target = text.removePrefix(p).trim()
                if (target.isNotEmpty() && !target.contains("المطور")) {
                    return WaselTools.execute(ctx, "call_contact_smart", JSONObject().put("name_or_number", target))
                }
            }
        }

        // 6. Now playing
        if (text.contains("ايه اللي شغال") || text.contains("إيه اللي شغال") || text.contains("اسم الاغنية") || text.contains("now playing")) {
            return WaselTools.execute(ctx, "media_control", JSONObject().put("action", "now_playing"))
        }

        // 7. Spotify / YouTube quick search & play
        if ((text.contains("على سبوتيفاي") || text.contains("علي سبوتيفاي")) && (text.startsWith("شغل ") || text.startsWith("دور على "))) {
            val q = text.replace("على سبوتيفاي", "").replace("علي سبوتيفاي", "")
                .removePrefix("شغل ").removePrefix("دور على ").trim()
            if (q.isNotEmpty()) {
                return WaselTools.execute(ctx, "play_music_search", JSONObject().put("query", q).put("app", "spotify"))
            }
        }
        if ((text.contains("على يوتيوب") || text.contains("علي يوتيوب")) && (text.startsWith("شغل ") || text.startsWith("افتح ") || text.startsWith("دور على "))) {
            val q = text.replace("على يوتيوب", "").replace("علي يوتيوب", "")
                .removePrefix("شغل ").removePrefix("افتح ").removePrefix("دور على ").trim()
            if (q.isNotEmpty()) {
                return WaselTools.execute(ctx, "play_music_search", JSONObject().put("query", q).put("app", "youtube"))
            }
        }

        // 8. Direct app opening
        val openPrefixes = listOf("افتح ", "افتحلي ", "شغل ", "شغلي ", "open ")
        for (p in openPrefixes) {
            if (text.startsWith(p)) {
                val target = text.removePrefix(p).trim()
                if (target.isNotEmpty() && !target.contains("ودور") && !target.contains("واطلب") && !target.contains("الكشاف")) {
                    return WaselTools.execute(ctx, "open_app", JSONObject().put("app_name", target))
                }
            }
        }

        // 9. Media transport controls
        when {
            text in listOf("وقف الأغنية", "وقف الاغنية", "بوز", "pause", "وقف") ->
                return WaselTools.execute(ctx, "media_control", JSONObject().put("action", "pause"))
            text in listOf("كمل الأغنية", "كمل", "resume", "play") ->
                return WaselTools.execute(ctx, "media_control", JSONObject().put("action", "play"))
            text in listOf("الأغنية اللي بعدها", "اللي بعدها", "سكيب", "next", "skip") ->
                return WaselTools.execute(ctx, "media_control", JSONObject().put("action", "next"))
            text in listOf("الأغنية اللي قبلها", "السابقة", "previous", "prev") ->
                return WaselTools.execute(ctx, "media_control", JSONObject().put("action", "previous"))
            text.contains("قدم") || text.contains("forward") ->
                return WaselTools.execute(ctx, "media_control", JSONObject().put("action", "forward"))
            text.contains("رجع 15") || text.contains("rewind") ->
                return WaselTools.execute(ctx, "media_control", JSONObject().put("action", "rewind"))
        }

        // 10. Volume & ringer controls (FIXED double-escaped regex!)
        val pctMatch = Regex("(\\d{1,3})\\s*%?").find(text)
        if ((text.contains("الصوت") || text.contains("volume")) && pctMatch != null) {
            val pct = pctMatch.groupValues[1].toIntOrNull()
            if (pct != null) {
                return WaselTools.execute(ctx, "adjust_volume", JSONObject().put("percent", pct.toString()))
            }
        }
        when {
            text.contains("الصوت على الآخر") || text.contains("اعلى صوت") ->
                return WaselTools.execute(ctx, "adjust_volume", JSONObject().put("direction", "max"))
            text.contains("علي الصوت") || text.contains("زود الصوت") || text == "volume up" ->
                return WaselTools.execute(ctx, "adjust_volume", JSONObject().put("direction", "up"))
            text.contains("وطي الصوت") || text.contains("قلل الصوت") || text == "volume down" ->
                return WaselTools.execute(ctx, "adjust_volume", JSONObject().put("direction", "down"))
            text.contains("اكتم الصوت") || text == "كتم" || text == "mute" ->
                return WaselTools.execute(ctx, "adjust_volume", JSONObject().put("direction", "mute"))
            text.contains("صامت") || text == "silent" ->
                return WaselTools.execute(ctx, "set_ringer_mode", JSONObject().put("mode", "silent"))
            text.contains("هزاز") || text == "vibrate" ->
                return WaselTools.execute(ctx, "set_ringer_mode", JSONObject().put("mode", "vibrate"))
            text == "عام" || text.contains("وضع عام") ->
                return WaselTools.execute(ctx, "set_ringer_mode", JSONObject().put("mode", "normal"))
        }

        // 11. Brightness
        if (text.contains("سطوع") || text.contains("الاضاءة") || text.contains("الإضاءة")) {
            val p = pctMatch?.groupValues?.get(1)?.toIntOrNull() ?: 60
            return WaselTools.execute(ctx, "set_brightness", JSONObject().put("percent", p.toString()))
        }

        // 12. Flashlight
        if (text.contains("شغل الكشاف") || text.contains("افتح الكشاف") || text == "flashlight on") {
            return WaselTools.execute(ctx, "toggle_flashlight", JSONObject().put("state", "on"))
        }
        if (text.contains("اقفل الكشاف") || text.contains("طفي الكشاف") || text == "flashlight off") {
            return WaselTools.execute(ctx, "toggle_flashlight", JSONObject().put("state", "off"))
        }

        // 13. Battery / Device status
        if (text.contains("البطارية") || text.contains("حالة الجهاز") || text.contains("battery")) {
            return WaselTools.execute(ctx, "get_device_status", JSONObject())
        }

        // 14. Quick Timer
        if (text.contains("تايمر") || text.contains("timer")) {
            val n = pctMatch?.groupValues?.get(1)?.toIntOrNull() ?: 5
            val seconds = if (text.contains("ثانية") || text.contains("sec")) n else n * 60
            return WaselTools.execute(ctx, "set_timer", JSONObject().put("seconds", seconds.toString()))
        }

        // 15. Navigation & scrolling
        when {
            text in listOf("ارجع", "رجوع", "back") -> return WaselTools.execute(ctx, "go_back", JSONObject())
            text in listOf("الرئيسية", "الهوم", "home") -> return WaselTools.execute(ctx, "go_home", JSONObject())
            text in listOf("انزل", "اسكرول لتحت", "scroll down") -> return WaselTools.execute(ctx, "scroll", JSONObject().put("direction", "down"))
            text in listOf("اطلع", "اسكرول لفوق", "scroll up") -> return WaselTools.execute(ctx, "scroll", JSONObject().put("direction", "up"))
        }

        // 16. Quick tap
        if (text.startsWith("اضغط ") || text.startsWith("دوس ")) {
            val target = text.removePrefix("اضغط ").removePrefix("دوس ").trim()
            if (target.isNotEmpty()) return WaselTools.execute(ctx, "tap_text", JSONObject().put("text", target))
        }

        // 17. Notifications check
        if (text.contains("ايه الرسايل") || text.contains("اقرأ الرسايل") || text.contains("رسايل الواتس")) {
            return WaselTools.execute(ctx, "get_recent_notifications", JSONObject())
        }

        return null
    }
}
