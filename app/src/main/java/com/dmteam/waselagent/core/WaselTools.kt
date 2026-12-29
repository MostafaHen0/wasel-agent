package com.dmteam.waselagent.core

import android.content.Context
import com.dmteam.waselagent.service.WaselAccessibilityService
import com.dmteam.waselagent.call.WaselCallRouter
import com.dmteam.waselagent.service.WaselNotificationService
import org.json.JSONArray
import org.json.JSONObject

object WaselTools {

    fun declarations(): JSONArray = JSONArray().apply {
        put(tool("open_app", "Open any installed Android app immediately by Arabic or English name.",
            mapOf("app_name" to "App name e.g. spotify, youtube, talabat, whatsapp, يوتيوب, طلبات")))
        put(tool("read_screen", "Read visible clickable buttons, inputs, and text on screen.", emptyMap()))
        put(tool("tap_text", "Tap a button or element matching visible text.",
            mapOf("text" to "Visible label or button text")))
        put(tool("tap_coordinates", "Tap exact (x, y) pixel coordinates on screen.",
            mapOf("x" to "X pixel coordinate", "y" to "Y pixel coordinate")))
        put(tool("type_text", "Type text into the focused or visible editable input field.",
            mapOf("text" to "Text to type")))
        put(tool("scroll", "Scroll current screen.",
            mapOf("direction" to "One of: down, up, left, right")))
        put(tool("go_home", "Go to home screen.", emptyMap()))
        put(tool("go_back", "Press back button.", emptyMap()))
        put(tool("media_control", "Control active music/video playback or check what is playing.",
            mapOf("action" to "One of: play, pause, toggle, next, previous, forward, rewind, stop, now_playing")))
        put(tool("play_music_search", "Search and play a song, playlist, or video on Spotify or YouTube.",
            mapOf("query" to "Song, artist, or video name", "app" to "spotify or youtube")))
        put(tool("adjust_volume", "Change media volume by direction or exact percentage.",
            mapOf("direction" to "up, down, max, mute, unmute", "percent" to "Optional 0-100 volume level"),
            optional = listOf("direction", "percent")))
        put(tool("set_ringer_mode", "Change phone ringer mode.",
            mapOf("mode" to "normal, vibrate, or silent")))
        put(tool("set_brightness", "Set screen brightness percentage (5-100).",
            mapOf("percent" to "Brightness percentage")))
        put(tool("toggle_flashlight", "Turn phone flashlight on or off.",
            mapOf("state" to "on or off")))
        put(tool("set_timer", "Start a countdown timer.",
            mapOf("seconds" to "Duration in seconds", "label" to "Optional label"),
            optional = listOf("label")))
        put(tool("set_alarm", "Set an alarm clock.",
            mapOf("hour" to "0-23", "minute" to "0-59", "label" to "Optional label"),
            optional = listOf("label")))
        put(tool("open_maps_search", "Search for a place in Google Maps.",
            mapOf("query" to "Place name or address")))
        put(tool("get_device_status", "Get battery level, charging state, volume %, and now playing media.", emptyMap()))
        put(tool("open_url", "Open a website URL in the browser.",
            mapOf("url" to "Website URL")))
        put(tool("save_screen_memory", "Save the current screen text and note to WASEL Screen Memory.", mapOf("note" to "Short label for what is saved")))
        put(tool("search_screen_memory", "Search saved screen memories by keyword.", mapOf("query" to "Search term")))
        put(tool("run_macro", "Run a multi-step voice macro routine.", mapOf("preset" to "One of: study, gym, sleep, drive, work")))
        put(tool("trigger_sos", "Trigger emergency SOS SMS with current GPS location and flashlight pulse.", emptyMap()))
        put(tool("call_developer", "Call the developer (Rodri / DM Team) directly through WASEL Call when user asks to talk to the developer.", emptyMap()))
        put(tool("call_contact_smart", "Call a friend via WASEL Call if they have the app online, otherwise fall back to regular SIM 2 phone call.", mapOf("name_or_number" to "Friend name or phone number")))
        put(tool("get_recent_notifications", "Read latest unread WhatsApp/Telegram/Messenger messages.", emptyMap()))
        put(tool("reply_message", "Reply directly to a recent WhatsApp/Telegram/Messenger notification.",
            mapOf("sender" to "Sender name", "message" to "Exact reply text")))
    }

    fun execute(ctx: Context, name: String, args: JSONObject): String {
        val acc = WaselAccessibilityService.instance
        val notif = WaselNotificationService.instance
        AgentState.setStatus(OrbStatus.ACTING)
        AgentState.addLog("TOOL", "$name($args)")

        val result = when (name) {
            "open_app" -> acc?.openApp(args.optString("app_name")) ?: "ERROR: فعّل صلاحية Accessibility الأول."
            "read_screen" -> acc?.readScreenElements() ?: "ERROR: فعّل صلاحية Accessibility الأول."
            "tap_text" -> {
                val target = args.optString("text")
                val res = acc?.tapByText(target) ?: "ERROR: فعّل صلاحية Accessibility الأول."
                if (res.startsWith("CONFIRM_REQUIRED:")) {
                    val label = res.removePrefix("CONFIRM_REQUIRED:")
                    AgentState.requestConfirmation(
                        PendingConfirmation(
                            title = "تأكيد إجراء حساس",
                            detail = "WASEL عايز يضغط على: \"$label\"",
                            onApprove = { acc?.tapByText(label, forceApproved = true) ?: "ERROR" }
                        )
                    )
                    "WAITING_USER_CONFIRMATION: عرضت تأكيد على الشاشة قبل الضغط على '$label'."
                } else res
            }
            "tap_coordinates" -> {
                val x = args.optString("x").toFloatOrNull() ?: return "ERROR: invalid x"
                val y = args.optString("y").toFloatOrNull() ?: return "ERROR: invalid y"
                acc?.tapAt(x, y) ?: "ERROR: فعّل صلاحية Accessibility الأول."
            }
            "type_text" -> acc?.typeText(args.optString("text")) ?: "ERROR: فعّل صلاحية Accessibility الأول."
            "scroll" -> acc?.scroll(args.optString("direction", "down")) ?: "ERROR: فعّل صلاحية Accessibility الأول."
            "go_home" -> acc?.goHome() ?: "ERROR: فعّل صلاحية Accessibility الأول."
            "go_back" -> acc?.goBack() ?: "ERROR: فعّل صلاحية Accessibility الأول."
            "media_control" -> DeviceController.mediaControl(ctx, args.optString("action", "toggle"))
            "play_music_search" -> DeviceController.playMusicSearch(
                ctx, args.optString("query"), args.optString("app", "spotify")
            )
            "adjust_volume" -> {
                val pct = args.optString("percent").toIntOrNull()
                DeviceController.adjustVolume(ctx, args.optString("direction", "up"), pct)
            }
            "set_ringer_mode" -> DeviceController.setRingerMode(ctx, args.optString("mode", "normal"))
            "set_brightness" -> DeviceController.setBrightness(ctx, args.optString("percent").toIntOrNull() ?: 60)
            "toggle_flashlight" -> DeviceController.toggleFlashlight(ctx, args.optString("state", "on"))
            "set_timer" -> DeviceController.setTimer(
                ctx, args.optString("seconds").toIntOrNull() ?: 60, args.optString("label", "WASEL Timer")
            )
            "set_alarm" -> DeviceController.setAlarm(
                ctx,
                args.optString("hour").toIntOrNull() ?: 7,
                args.optString("minute").toIntOrNull() ?: 0,
                args.optString("label", "WASEL Alarm")
            )
            "open_maps_search" -> DeviceController.openMapsSearch(ctx, args.optString("query"))
            "get_device_status" -> DeviceController.getDeviceStatus(ctx)
            "open_url" -> DeviceController.openUrl(ctx, args.optString("url"))
            "save_screen_memory" -> ScreenMemoryStore.saveCurrentScreen(ctx, args.optString("note"))
            "search_screen_memory" -> ScreenMemoryStore.search(ctx, args.optString("query"))
            "run_macro" -> VoiceMacros.run(ctx, args.optString("preset"))
            "trigger_sos" -> SosEmergencyManager.trigger(ctx)
            "call_developer" -> WaselCallRouter.callDeveloper(ctx)
            "call_contact_smart" -> WaselCallRouter.callContactSmart(ctx, args.optString("name_or_number"))
            "get_recent_notifications" -> notif?.getRecentSummary() ?: "ERROR: فعّل Notification Access الأول."
            "reply_message", "reply_whatsapp" -> {
                val sender = args.optString("sender")
                val msg = args.optString("message")
                AgentState.requestConfirmation(
                    PendingConfirmation(
                        title = "تأكيد إرسال رد",
                        detail = "إلى: $sender\nالرسالة: $msg",
                        onApprove = { notif?.replyToSender(sender, msg) ?: "ERROR: Notification Access مقفول" }
                    )
                )
                "WAITING_USER_CONFIRMATION: عرضت تأكيد إرسال الرد لـ $sender قبل ما أبعت."
            }
            else -> "ERROR: Unknown tool $name"
        }

        AgentState.addLog("RES", result)
        return result
    }

    private fun tool(
        name: String,
        description: String,
        params: Map<String, String>,
        optional: List<String> = emptyList()
    ): JSONObject {
        val props = JSONObject()
        val req = JSONArray()
        params.forEach { (k, desc) ->
            props.put(k, JSONObject().put("type", "STRING").put("description", desc))
            if (k !in optional) req.put(k)
        }
        return JSONObject().apply {
            put("name", name)
            put("description", description)
            put("parameters", JSONObject().put("type", "OBJECT").put("properties", props).put("required", req))
        }
    }
}
