package com.dmteam.waselagent.live

import android.content.Context
import com.dmteam.waselagent.BuildConfig
import com.dmteam.waselagent.core.AgentMode
import com.dmteam.waselagent.core.AgentState
import com.dmteam.waselagent.core.ConfigStore
import com.dmteam.waselagent.core.OrbStatus
import com.dmteam.waselagent.core.StyleProfile
import com.dmteam.waselagent.core.WaselTools
import com.dmteam.waselagent.service.WaselAccessibilityService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class WaselLiveClient(
    private val ctx: Context,
    private val scope: CoroutineScope,
    private val audio: AudioEngine
) {
    private val http = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private var ws: WebSocket? = null
    private var visionJob: Job? = null

    fun connect(customApiKey: String? = null) {
        AgentState.setStatus(OrbStatus.THINKING)
        AgentState.setTranscript("جاري الاتصال...")
        scope.launch(Dispatchers.IO) {
            try {
                val savedKey = customApiKey?.takeIf { it.isNotBlank() } ?: ConfigStore.getGeminiKey(ctx)
                val savedBearer = ConfigStore.getBearerToken(ctx)
                val selectedModel = ConfigStore.getModel(ctx)
                val mode = AgentState.mode.value

                val (wsUrl, modelName) = when {
                    (mode == AgentMode.DIRECT_KEY || savedBearer.isBlank()) && savedKey.isNotBlank() -> {
                        "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$savedKey" to selectedModel
                    }
                    mode == AgentMode.WASEL_BACKEND && savedBearer.isNotBlank() -> {
                        fetchTokenFromWaselBackend(savedBearer, selectedModel)
                    }
                    else -> {
                        throw IllegalStateException("حط Gemini API Key أو WASEL Bearer Token من الإعدادات الأول.")
                    }
                }

                val req = Request.Builder().url(wsUrl).build()
                ws = http.newWebSocket(req, object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        sendSetup(webSocket, modelName)
                        AgentState.setStatus(OrbStatus.LISTENING)
                        AgentState.setTranscript("سامعك يا رودري...")
                        AgentState.addLog("LIVE", "اتصلنا بـ $modelName (v1beta)")
                        audio.startRecording(scope) { b64 -> sendAudioChunk(b64) }
                        startVisionLoopIfEnabled()
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        handleServerMessage(text)
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        AgentState.setStatus(OrbStatus.ERROR)
                        AgentState.setTranscript("فصل الاتصال: ${t.message}")
                        AgentState.addLog("ERR", t.message ?: "WebSocket failure")
                        stopStreams()
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        stopStreams()
                        AgentState.setStatus(if (code == 1000) OrbStatus.IDLE else OrbStatus.ERROR)
                        AgentState.setTranscript(if (reason.isBlank()) "اتقفلت الجلسة" else reason)
                        AgentState.addLog("LIVE", "اتقفلت الجلسة ($code: $reason)")
                    }
                })
            } catch (e: Exception) {
                AgentState.setStatus(OrbStatus.ERROR)
                AgentState.setTranscript(e.message ?: "خطأ اتصال")
                AgentState.addLog("ERR", e.message ?: "Connection error")
            }
        }
    }

    private fun startVisionLoopIfEnabled() {
        visionJob?.cancel()
        if (!AgentState.visionEnabled.value) return
        visionJob = scope.launch(Dispatchers.IO) {
            delay(800)
            while (isActive && ws != null) {
                if (AgentState.visionEnabled.value && AgentState.status.value == OrbStatus.LISTENING) {
                    val jpegB64 = WaselAccessibilityService.instance?.captureScreenJpegBase64()
                    if (!jpegB64.isNullOrBlank()) {
                        sendImageFrame(jpegB64)
                    }
                }
                delay(1800)
            }
        }
    }

    private fun fetchTokenFromWaselBackend(bearerToken: String, fallbackModel: String): Pair<String, String> {
        val url = "${BuildConfig.WASEL_BACKEND_URL}/api/live/token"
        val req = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $bearerToken")
            .post("{}".toRequestBody("application/json".toMediaType()))
            .build()
        http.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("WASEL backend (${resp.code}): $body")
            }
            val json = JSONObject(body)
            val wsUrl = json.optString("wsUrl").ifBlank {
                val token = json.optString("token").ifBlank { json.optString("key") }
                "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$token"
            }
            val rawModel = json.optString("model", fallbackModel)
            val model = if (rawModel.startsWith("models/")) rawModel else "models/$rawModel"
            return wsUrl to model
        }
    }

    private fun sendSetup(webSocket: WebSocket, modelName: String) {
        val systemText = """
            You are WASEL Agent v4.0 by DM Team المحترف (owner: الباشمهندس مصطفى هاني ربنا يكرمه يارب).
            Language rule: ALWAYS detect and reply in the exact same language and dialect the user speaks.
            User reply style preference: ${StyleProfile.getStyle(ctx)}.
            Keep replies crisp, fast, and natural. After calling any tool, confirm in one short sentence.
        """.trimIndent()

        val setup = JSONObject().put(
            "setup",
            JSONObject()
                .put("model", modelName)
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("responseModalities", JSONArray().put("AUDIO"))
                        .put(
                            "speechConfig",
                            JSONObject().put(
                                "voiceConfig",
                                JSONObject().put(
                                    "prebuiltVoiceConfig",
                                    JSONObject().put("voiceName", "Puck")
                                )
                            )
                        )
                )
                .put(
                    "systemInstruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemText)))
                )
                .put(
                    "tools",
                    JSONArray().put(JSONObject().put("functionDeclarations", WaselTools.declarations()))
                )
        )
        webSocket.send(setup.toString())
    }

    private fun sendAudioChunk(base64Pcm: String) {
        val payload = JSONObject().put(
            "realtimeInput",
            JSONObject().put(
                "mediaChunks",
                JSONArray().put(
                    JSONObject()
                        .put("mimeType", "audio/pcm;rate=16000")
                        .put("data", base64Pcm)
                )
            )
        )
        ws?.send(payload.toString())
    }

    private fun sendImageFrame(base64Jpeg: String) {
        val payload = JSONObject().put(
            "realtimeInput",
            JSONObject().put(
                "mediaChunks",
                JSONArray().put(
                    JSONObject()
                        .put("mimeType", "image/jpeg")
                        .put("data", base64Jpeg)
                )
            )
        )
        ws?.send(payload.toString())
    }

    private fun handleServerMessage(raw: String) {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return

        val toolCall = json.optJSONObject("toolCall")
        if (toolCall != null) {
            val calls = toolCall.optJSONArray("functionCalls") ?: return
            val responses = JSONArray()
            for (i in 0 until calls.length()) {
                val c = calls.getJSONObject(i)
                val id = c.optString("id")
                val name = c.optString("name")
                val args = c.optJSONObject("args") ?: JSONObject()
                val output = WaselTools.execute(ctx, name, args)
                responses.put(
                    JSONObject()
                        .put("id", id)
                        .put("name", name)
                        .put("response", JSONObject().put("result", output))
                )
            }
            ws?.send(JSONObject().put("toolResponse", JSONObject().put("functionResponses", responses)).toString())
            return
        }

        val serverContent = json.optJSONObject("serverContent") ?: return
        val modelTurn = serverContent.optJSONObject("modelTurn") ?: return
        val parts = modelTurn.optJSONArray("parts") ?: return
        for (i in 0 until parts.length()) {
            val p = parts.getJSONObject(i)
            val txt = p.optString("text")
            if (txt.isNotBlank()) AgentState.setTranscript(txt)
            val inlineData = p.optJSONObject("inlineData")
            if (inlineData != null && inlineData.optString("mimeType").startsWith("audio/pcm")) {
                audio.playPcm24k(inlineData.optString("data"))
            }
        }
        if (serverContent.optBoolean("turnComplete", false)) {
            AgentState.setStatus(OrbStatus.LISTENING)
        }
    }

    private fun stopStreams() {
        visionJob?.cancel()
        visionJob = null
        audio.stopRecording()
    }

    fun disconnect() {
        stopStreams()
        audio.release()
        ws?.close(1000, "User stopped")
        ws = null
        AgentState.setStatus(OrbStatus.IDLE)
        AgentState.setTranscript("جاهز — المس الكرة عشان نبدأ")
    }
}
