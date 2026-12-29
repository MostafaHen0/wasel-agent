package com.dmteam.waselagent.core

import android.content.Context

object StyleProfile {
    private const val PREF = "wasel_style_profile"
    private const val KEY_STYLE = "reply_style"
    private const val DEFAULT_STYLE = "ردود مصرية قاهرية خفيفة وطبيعية ومختصرة زي الكلام مع صحابك، من غير رسميات."

    fun getStyle(ctx: Context): String =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY_STYLE, DEFAULT_STYLE) ?: DEFAULT_STYLE

    fun setStyle(ctx: Context, style: String) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY_STYLE, style.trim().ifBlank { DEFAULT_STYLE }).apply()
    }
}
