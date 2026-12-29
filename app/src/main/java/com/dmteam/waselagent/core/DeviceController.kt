package com.dmteam.waselagent.core

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import com.dmteam.waselagent.service.WaselNotificationService

object DeviceController {

    fun adjustVolume(ctx: Context, direction: String, percent: Int? = null): String {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val flag = AudioManager.FLAG_SHOW_UI
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)

        if (percent != null) {
            val clamped = percent.coerceIn(0, 100)
            val target = (max * (clamped / 100f)).toInt()
            am.setStreamVolume(AudioManager.STREAM_MUSIC, target, flag)
            return "OK: خليت صوت الميديا $clamped%"
        }

        return when (direction.lowercase()) {
            "up" -> {
                repeat(2) { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, flag) }
                "OK: عليت الصوت"
            }
            "down" -> {
                repeat(2) { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, flag) }
                "OK: وطيت الصوت"
            }
            "max" -> {
                am.setStreamVolume(AudioManager.STREAM_MUSIC, max, flag)
                "OK: رفعت الصوت للآخر"
            }
            "mute" -> {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, flag)
                "OK: كتمت الصوت"
            }
            "unmute" -> {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, flag)
                "OK: رجعت الصوت"
            }
            else -> "ERROR: اتجاه صوت غير معروف"
        }
    }

    fun setRingerMode(ctx: Context, mode: String): String {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return runCatching {
            when (mode.lowercase()) {
                "silent", "صامت" -> {
                    am.ringerMode = AudioManager.RINGER_MODE_SILENT
                    "OK: خليت الموبايل صامت"
                }
                "vibrate", "هزاز" -> {
                    am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                    "OK: خليت الموبايل هزاز"
                }
                else -> {
                    am.ringerMode = AudioManager.RINGER_MODE_NORMAL
                    "OK: رجعت الموبايل وضع عام"
                }
            }
        }.getOrElse { "ERROR: فعّل صلاحية عدم الإزعاج لتغيير الصامت" }
    }

    fun mediaControl(ctx: Context, action: String): String {
        if (action.lowercase() == "now_playing") {
            return WaselNotificationService.instance?.getNowPlayingSummary()
                ?: "فعّل صلاحية Notification Access عشان أعرف إيه اللي شغال."
        }

        // First try true MediaSession transport controls
        val sessionResult = WaselNotificationService.instance?.controlActiveMedia(action)
        if (sessionResult != null && sessionResult != "NOT_SESSION") {
            return sessionResult
        }

        // Fallback to system media key events
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val keyCode = when (action.lowercase()) {
            "play" -> KeyEvent.KEYCODE_MEDIA_PLAY
            "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE
            "toggle" -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            "next", "skip" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "previous", "prev" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            "stop" -> KeyEvent.KEYCODE_MEDIA_STOP
            "forward", "seek_forward" -> KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
            "rewind", "seek_back" -> KeyEvent.KEYCODE_MEDIA_REWIND
            else -> return "ERROR: أمر ميديا غير معروف"
        }
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        return "OK: نفذت أمر الميديا ($action)"
    }

    fun playMusicSearch(ctx: Context, query: String, app: String = "spotify"): String {
        val target = app.lowercase()
        return runCatching {
            val i = if (target.contains("youtube")) {
                Intent(Intent.ACTION_SEARCH).apply {
                    setPackage("com.google.android.youtube")
                    putExtra("query", query)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                    putExtra(SearchManager.QUERY, query)
                    if (target.contains("spotify")) setPackage("com.spotify.music")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            ctx.startActivity(i)
            "OK: بدوّر وبشغّل '$query' على $app"
        }.getOrElse {
            openUrl(ctx, "https://www.youtube.com/results?search_query=${Uri.encode(query)}")
        }
    }

    fun setBrightness(ctx: Context, percent: Int): String {
        if (!Settings.System.canWrite(ctx)) {
            return "NEED_PERMISSION: اسمح بـ Modify System Settings لتغيير السطوع."
        }
        val clamped = percent.coerceIn(5, 100)
        val value = (clamped / 100f * 255).toInt().coerceIn(10, 255)
        Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
        return "OK: خليت سطوع الشاشة $clamped%"
    }

    fun toggleFlashlight(ctx: Context, state: String): String {
        val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val camId = cm.cameraIdList.firstOrNull { id ->
            cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return "ERROR: مفيش فلاش متاح"

        val turnOn = state.lowercase() in listOf("on", "true", "1", "شغل")
        return runCatching {
            cm.setTorchMode(camId, turnOn)
            if (turnOn) "OK: شغلت الكشاف" else "OK: طفيت الكشاف"
        }.getOrElse { "ERROR: ${it.message}" }
    }

    fun setTimer(ctx: Context, seconds: Int, label: String = "WASEL Timer"): String {
        return runCatching {
            val i = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(i)
            "OK: ظبطت تايمر $seconds ثانية"
        }.getOrElse { "ERROR: ${it.message}" }
    }

    fun setAlarm(ctx: Context, hour: Int, minute: Int, label: String = "WASEL Alarm"): String {
        return runCatching {
            val i = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
                putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(i)
            "OK: ظبطت منبه الساعة $hour:${minute.toString().padStart(2, '0')}"
        }.getOrElse { "ERROR: ${it.message}" }
    }

    fun openMapsSearch(ctx: Context, query: String): String {
        return runCatching {
            val uri = Uri.parse("geo:0,0?q=${Uri.encode(query)}")
            val i = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(i)
            "OK: فتحت الخرائط وبادوّر على '$query'"
        }.getOrElse { "ERROR: ${it.message}" }
    }

    fun getDeviceStatus(ctx: Context): String {
        val bm = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = bm?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = bm?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else -1
        val status = bm?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val vol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val volPct = if (maxVol > 0) (vol * 100 / maxVol) else 0
        val nowPlaying = WaselNotificationService.instance?.getNowPlayingSummary() ?: "غير متاح"

        return "البطارية: $pct% (${if (charging) "بيشحن" else "مش بيشحن"}) | الصوت: $volPct% | الميديا: $nowPlaying"
    }

    fun openUrl(ctx: Context, url: String): String {
        val safeUrl = if (url.startsWith("http")) url else "https://$url"
        return runCatching {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(i)
            "OK: فتحت $safeUrl"
        }.getOrElse { "ERROR: ${it.message}" }
    }
}
