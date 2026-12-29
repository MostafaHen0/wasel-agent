package com.dmteam.waselagent.core

import android.content.Context

object ConfigStore {
    private const val PREF = "wasel_config_v4"
    private const val KEY_GEMINI = "gemini_api_key"
    private const val KEY_BEARER = "wasel_bearer_token"
    private const val KEY_MODEL = "live_model"

    const val MODEL_LIVE_1 = "models/gemini-live-1"
    const val MODEL_GEMINI_4_LIVE = "models/gemini-4-live"
    const val MODEL_25_FLASH_NATIVE = "models/gemini-2.5-flash-native-audio-preview-12-2025"

    fun getGeminiKey(ctx: Context): String =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_GEMINI, "") ?: ""

    fun setGeminiKey(ctx: Context, key: String) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_GEMINI, key.trim()).apply()
    }

    fun getBearerToken(ctx: Context): String =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_BEARER, "") ?: ""

    fun setBearerToken(ctx: Context, token: String) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_BEARER, token.trim()).apply()
    }

    fun getModel(ctx: Context): String =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY_MODEL, MODEL_LIVE_1) ?: MODEL_LIVE_1

    fun setModel(ctx: Context, model: String) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_MODEL, model).apply()
    }
}
