package com.dmteam.waselagent.core

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.net.Uri
import android.os.Handler
import android.os.Looper

object SosEmergencyManager {
    private const val PREF = "wasel_sos_config"
    private const val KEY_WORD = "secret_word"
    private const val KEY_PHONE = "sos_phone"

    fun getSecretWord(ctx: Context): String =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY_WORD, "") ?: ""

    fun getEmergencyPhone(ctx: Context): String =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY_PHONE, "") ?: ""

    fun saveConfig(ctx: Context, secretWord: String, phone: String) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_WORD, secretWord.trim().lowercase())
            .putString(KEY_PHONE, phone.trim())
            .apply()
    }

    @SuppressLint("MissingPermission")
    fun trigger(ctx: Context): String {
        val phone = getEmergencyPhone(ctx)
        val locText = runCatching {
            val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (loc != null) "https://maps.google.com/?q=${loc.latitude},${loc.longitude}" else "الموقع غير متاح حالياً"
        }.getOrElse { "الموقع غير متاح حالياً" }

        // Short visual flashlight alert pulse
        DeviceController.toggleFlashlight(ctx, "on")
        Handler(Looper.getMainLooper()).postDelayed({
            DeviceController.toggleFlashlight(ctx, "off")
        }, 1200L)

        val msg = "تنبيه طوارئ من WASEL — محتاج مساعدة. موقعي: $locText"
        val smsUri = if (phone.isNotBlank()) Uri.parse("smsto:$phone") else Uri.parse("smsto:")
        val intent = Intent(Intent.ACTION_SENDTO, smsUri).apply {
            putExtra("sms_body", msg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { ctx.startActivity(intent) }

        return if (phone.isNotBlank()) {
            "OK: فتحت رسالة طوارئ لـ $phone مع موقعك الحالي + شغلت تنبيه الفلاش."
        } else {
            "OK: فتحت رسالة طوارئ بموقعك الحالي + تنبيه الفلاش (ضيف رقم الطوارئ من إعدادات v3.0)."
        }
    }
}
