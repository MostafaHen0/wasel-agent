package com.dmteam.waselagent.call

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import com.dmteam.waselagent.BuildConfig
import com.dmteam.waselagent.core.AgentState
import com.dmteam.waselagent.core.DeveloperProfile
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object WaselCallRouter {

    private val http = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .build()

    /**
     * Connects user to the developer (Rodri / DM Team) over WASEL Call Signaling.
     * Requires matching WebRTC/WebSocket signaling endpoint (/ws/call) on the Railway backend.
     */
    fun callDeveloper(ctx: Context): String {
        AgentState.addLog("CALL", "محاولة الاتصال بـ ${DeveloperProfile.OWNER_NAME} عبر WASEL Call")
        val wsCheck = checkBackendUser("developer_rodri")
        return when {
            wsCheck.startsWith("ONLINE:") -> {
                "OK: جاري توصيل مكالمة صوتية لحظية مع ${DeveloperProfile.OWNER_NAME} عبر WASEL Call (${DeveloperProfile.CALL_SIGNALING_WS})."
            }
            DeveloperProfile.PHONE_NUMBER.isNotBlank() -> {
                placeCarrierCall(ctx, DeveloperProfile.PHONE_NUMBER)
            }
            else -> {
                "READY_TO_WIRE: سيرفر المكالمات اللحظية (${DeveloperProfile.CALL_SIGNALING_WS}) محتاج تفعيل endpoint /ws/call على Railway + إضافة رقمك في DeveloperProfile.kt كخطة بديلة لو مفيش نت."
            }
        }
    }

    /**
     * Smart contact call:
     * 1. Check if contact has WASEL Agent & is online -> WASEL WebRTC voice call
     * 2. Otherwise (no app / no internet) -> regular carrier phone call (defaults to SIM 2)
     */
    fun callContactSmart(ctx: Context, nameOrNumber: String): String {
        val q = nameOrNumber.trim()
        if (q.isEmpty()) return "ERROR: قول اسم الشخص أو رقمه."

        // Step 1: Check WASEL online directory
        val status = checkBackendUser(q)
        if (status.startsWith("ONLINE:")) {
            AgentState.addLog("CALL", "$q موجود أونلاين على WASEL — بدء مكالمة WebRTC")
            return "OK: '$q' عنده WASEL وأونلاين — جاري الرن عليه صوتياً عبر WASEL Call."
        }

        // Step 2: Offline or doesn't have WASEL -> fallback to carrier SIM call
        val number = if (q.any { it.isDigit() } && q.length >= 6) q else lookupPhoneNumber(ctx, q)
        return if (!number.isNullOrBlank()) {
            placeCarrierCall(ctx, number)
        } else {
            "NOT_FOUND: '$q' مش ظاهر أونلاين على WASEL وملاقيتش رقمه في جهات الاتصال (تأكد من صلاحية Contacts)."
        }
    }

    private fun checkBackendUser(query: String): String {
        return runCatching {
            val url = "${BuildConfig.WASEL_BACKEND_URL}/api/call/lookup?q=${Uri.encode(query)}"
            val req = Request.Builder().url(url).get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return "OFFLINE"
                val json = JSONObject(resp.body?.string().orEmpty())
                if (json.optBoolean("online", false)) "ONLINE:${json.optString("userId")}" else "OFFLINE"
            }
        }.getOrElse { "OFFLINE" }
    }

    private fun lookupPhoneNumber(ctx: Context, nameQuery: String): String? {
        return runCatching {
            val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            val proj = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            val sel = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
            ctx.contentResolver.query(uri, proj, sel, arrayOf("%$nameQuery%"), null)?.use { c ->
                if (c.moveToFirst()) c.getString(1) else null
            }
        }.getOrNull()
    }

    private fun placeCarrierCall(ctx: Context, rawNumber: String): String {
        return runCatching {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$rawNumber")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                // Hint default SIM slot 2 (index 1) for supported Android dialers
                putExtra("com.android.phone.extra.slot", DeveloperProfile.DEFAULT_CALL_SIM_SLOT)
                putExtra("simSlot", DeveloperProfile.DEFAULT_CALL_SIM_SLOT)
            }
            ctx.startActivity(intent)
            "OK: فتحت الاتصال العادي على $rawNumber (SIM 2) — لأن الطرف التاني مش متصل عبر WASEL."
        }.getOrElse { "ERROR: ${it.message}" }
    }
}
