package com.dmteam.waselagent.core

object VoiceMacros {
    fun run(ctx: android.content.Context, preset: String): String {
        val p = preset.lowercase().trim()
        val steps = mutableListOf<String>()

        when {
            p.contains("study") || p.contains("مذاكر") || p.contains("ذاكر") -> {
                steps.add(DeviceController.setRingerMode(ctx, "silent"))
                steps.add(DeviceController.setBrightness(ctx, 45))
                steps.add(DeviceController.setTimer(ctx, 25 * 60, "Pomodoro - WASEL"))
                steps.add(DeviceController.playMusicSearch(ctx, "lofi study beats", "spotify"))
                return "OK: فعلت وضع المذاكرة (صامت + سطوع 45% + تايمر 25 دقيقة + موسيقى هادية)."
            }
            p.contains("gym") || p.contains("جيم") || p.contains("تمرين") -> {
                steps.add(DeviceController.adjustVolume(ctx, "max", 90))
                steps.add(DeviceController.setBrightness(ctx, 80))
                steps.add(DeviceController.playMusicSearch(ctx, "workout pump up", "spotify"))
                return "OK: فعلت وضع الجيم (صوت 90% + سطوع 80% + بلاي ليست التمرين)."
            }
            p.contains("sleep") || p.contains("نوم") || p.contains("نام") -> {
                steps.add(DeviceController.setRingerMode(ctx, "silent"))
                steps.add(DeviceController.setBrightness(ctx, 10))
                steps.add(DeviceController.toggleFlashlight(ctx, "off"))
                steps.add(DeviceController.mediaControl(ctx, "pause"))
                return "OK: فعلت وضع النوم (صامت + سطوع 10% + قفل الكشاف والميديا)."
            }
            p.contains("drive") || p.contains("طريق") || p.contains("سواقة") -> {
                steps.add(DeviceController.setRingerMode(ctx, "normal"))
                steps.add(DeviceController.adjustVolume(ctx, "up", 85))
                steps.add(DeviceController.openMapsSearch(ctx, ""))
                return "OK: فعلت وضع الطريق (عام + صوت 85% + فتح الخرائط)."
            }
            p.contains("work") || p.contains("شغل") || p.contains("تركيز") -> {
                steps.add(DeviceController.setRingerMode(ctx, "vibrate"))
                steps.add(DeviceController.setBrightness(ctx, 70))
                steps.add(DeviceController.setTimer(ctx, 50 * 60, "Focus - WASEL"))
                return "OK: فعلت وضع الشغل والتركيز (هزاز + سطوع 70% + تايمر 50 دقيقة)."
            }
            else -> return "NOT_FOUND: الأوضاع الجاهزة هي: المذاكرة، الجيم، النوم، الطريق، الشغل."
        }
    }
}
