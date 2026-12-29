package com.dmteam.waselagent.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.dmteam.waselagent.core.AgentState
import com.dmteam.waselagent.core.SafetyGate
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class WaselAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        AgentState.setAccessibility(true)
        AgentState.addLog("SYS", "Accessibility + Vision Screenshot جاهزين")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Lightweight passive hook
    }

    override fun onInterrupt() {
        AgentState.addLog("SYS", "تم إيقاف Accessibility مؤقتاً")
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) instance = null
        AgentState.setAccessibility(false)
    }

    /**
     * Silent screenshot via AccessibilityService (Android 11+) — NO MediaProjection popup!
     * Returns Base64 JPEG (scaled to max 720px width for fast, low-cost Gemini Live vision).
     */
    fun captureScreenJpegBase64(): String? {
        val pkg = rootInActiveWindow?.packageName?.toString()
        if (SafetyGate.isBlockedPackage(pkg)) return null
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null

        val latch = CountDownLatch(1)
        val resultRef = AtomicReference<String?>(null)

        takeScreenshot(
            Display.DEFAULT_DISPLAY,
            mainExecutor,
            object : TakeScreenshotCallback {
                override fun onSuccess(screenshot: ScreenshotResult) {
                    runCatching {
                        val hwBmp = Bitmap.wrapHardwareBuffer(
                            screenshot.hardwareBuffer,
                            screenshot.colorSpace
                        )
                        screenshot.hardwareBuffer.close()
                        if (hwBmp != null) {
                            val swBmp = hwBmp.copy(Bitmap.Config.ARGB_8888, false)
                            hwBmp.recycle()
                            val targetW = 720.coerceAtMost(swBmp.width)
                            val targetH = (swBmp.height * (targetW.toFloat() / swBmp.width)).toInt()
                            val scaled = Bitmap.createScaledBitmap(swBmp, targetW, targetH, true)
                            swBmp.recycle()
                            val out = ByteArrayOutputStream()
                            scaled.compress(Bitmap.CompressFormat.JPEG, 65, out)
                            scaled.recycle()
                            resultRef.set(Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP))
                        }
                    }
                    latch.countDown()
                }

                override fun onFailure(errorCode: Int) {
                    latch.countDown()
                }
            }
        )

        latch.await(2, TimeUnit.SECONDS)
        return resultRef.get()
    }

    fun readScreenElements(maxItems: Int = 55): String {
        val root = rootInActiveWindow ?: return "ERROR: No active screen"
        val pkg = root.packageName?.toString()
        if (SafetyGate.isBlockedPackage(pkg)) {
            return "BLOCKED: شاشة حساسة أو بنكية — القراءة متوقفة للحماية."
        }

        val items = mutableListOf<String>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)

        while (queue.isNotEmpty() && items.size < maxItems) {
            val node = queue.removeFirst()
            if (node.isPassword) continue

            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val label = if (text.isNotEmpty()) text else desc

            if (label.isNotEmpty() && (node.isClickable || node.isEditable || node.isCheckable)) {
                val rect = Rect()
                node.getBoundsInScreen(rect)
                val kind = when {
                    node.isEditable -> "INPUT"
                    node.isClickable -> "BTN"
                    else -> "ITEM"
                }
                items.add("[$kind] \"$label\" @(${rect.centerX()},${rect.centerY()})")
            } else if (label.isNotEmpty() && label.length <= 90) {
                items.add("[TEXT] \"$label\"")
            }

            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        return if (items.isEmpty()) {
            "App: $pkg — لا توجد عناصر نصية واضحة."
        } else {
            "App: $pkg\n" + items.joinToString("\n")
        }
    }

    fun tapByText(query: String, forceApproved: Boolean = false): String {
        val root = rootInActiveWindow ?: return "ERROR: No active window"
        val pkg = root.packageName?.toString()
        if (SafetyGate.isBlockedPackage(pkg)) {
            return "BLOCKED: ممنوع الضغط جوه التطبيقات البنكية أو المحافظ."
        }

        val lower = query.lowercase().trim()
        val match = findNode(root) { node ->
            val t = node.text?.toString()?.lowercase().orEmpty()
            val d = node.contentDescription?.toString()?.lowercase().orEmpty()
            t.contains(lower) || d.contains(lower)
        } ?: return "NOT_FOUND: ملاقيتش زرار أو عنصر فيه '$query'"

        val matchedLabel = match.text?.toString() ?: match.contentDescription?.toString() ?: query
        if (!forceApproved && SafetyGate.requiresConfirmation(matchedLabel)) {
            return "CONFIRM_REQUIRED:$matchedLabel"
        }

        val rect = Rect()
        match.getBoundsInScreen(rect)
        AgentState.emitRipple(rect.centerX().toFloat(), rect.centerY().toFloat())

        var clickable: AccessibilityNodeInfo? = match
        while (clickable != null && !clickable.isClickable) {
            clickable = clickable.parent
        }

        if (clickable != null && clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return "OK: تم الضغط على '$matchedLabel'"
        }

        return tapAt(rect.centerX().toFloat(), rect.centerY().toFloat())
    }

    fun tapAt(x: Float, y: Float): String {
        val pkg = rootInActiveWindow?.packageName?.toString()
        if (SafetyGate.isBlockedPackage(pkg)) return "BLOCKED: شاشة حساسة."
        AgentState.emitRipple(x, y)
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 70))
            .build()
        val ok = dispatchGesture(gesture, null, null)
        return if (ok) "OK: لمسة عند (${x.toInt()}, ${y.toInt()})" else "ERROR: فشل تنفيذ اللمسة"
    }

    fun typeText(text: String): String {
        val root = rootInActiveWindow ?: return "ERROR: No active window"
        val pkg = root.packageName?.toString()
        if (SafetyGate.isBlockedPackage(pkg)) return "BLOCKED: شاشة حساسة."

        val input = findNode(root) { it.isEditable && it.isFocused }
            ?: findNode(root) { it.isEditable }
            ?: return "NOT_FOUND: مفيش حقل كتابة مفتوح حالياً"

        if (input.isPassword) return "BLOCKED: ممنوع الكتابة في حقول الباسورد."

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val ok = input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        return if (ok) "OK: كتبت '$text'" else "ERROR: مقدرتش أكتب في الحقل"
    }

    fun scroll(direction: String): String {
        val dm = resources.displayMetrics
        val w = dm.widthPixels.toFloat()
        val h = dm.heightPixels.toFloat()
        val (sx, sy, ex, ey) = when (direction.lowercase()) {
            "up" -> listOf(w / 2f, h * 0.28f, w / 2f, h * 0.78f)
            "left" -> listOf(w * 0.82f, h / 2f, w * 0.18f, h / 2f)
            "right" -> listOf(w * 0.18f, h / 2f, w * 0.82f, h / 2f)
            else -> listOf(w / 2f, h * 0.78f, w / 2f, h * 0.28f)
        }
        AgentState.emitRipple(sx, sy)
        val path = Path().apply {
            moveTo(sx, sy)
            lineTo(ex, ey)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 240))
            .build()
        val ok = dispatchGesture(gesture, null, null)
        return if (ok) "OK: تمرير $direction" else "ERROR: فشل التمرير"
    }

    fun goHome(): String =
        if (performGlobalAction(GLOBAL_ACTION_HOME)) "OK: الشاشة الرئيسية" else "ERROR: فشل"

    fun goBack(): String =
        if (performGlobalAction(GLOBAL_ACTION_BACK)) "OK: رجوع خطوة" else "ERROR: فشل"

    fun openApp(appQuery: String): String {
        val pm = packageManager
        val lower = appQuery.lowercase().trim()
        val aliases = mapOf(
            "واتس" to "whatsapp",
            "واتساب" to "whatsapp",
            "يوتيوب" to "youtube",
            "سبوتيفاي" to "spotify",
            "طلبات" to "talabat",
            "انستجرام" to "instagram",
            "انستا" to "instagram",
            "فيس" to "facebook",
            "فيسبوك" to "facebook",
            "تيك توك" to "tiktok",
            "تليجرام" to "telegram",
            "ماسنجر" to "orca",
            "كاميرا" to "camera",
            "الاعدادات" to "settings",
            "الإعدادات" to "settings",
            "خرائط" to "maps",
            "مابس" to "maps",
            "كروم" to "chrome",
            "جيميني" to "bard"
        )
        val normalized = aliases[lower] ?: lower

        val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = pm.queryIntentActivities(launcherIntent, 0)
        val target = apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase()
            val pkg = info.activityInfo.packageName.lowercase()
            label.contains(normalized) || pkg.contains(normalized)
        } ?: return "NOT_FOUND: ملاقيتش تطبيق باسم '$appQuery'"

        val pkgName = target.activityInfo.packageName
        val launch = pm.getLaunchIntentForPackage(pkgName) ?: return "ERROR: مقدرتش أفتح $pkgName"
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(launch)
        return "OK: فتحت ${target.loadLabel(pm)}"
    }

    private fun findNode(
        root: AccessibilityNodeInfo,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (predicate(node)) return node
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    companion object {
        @Volatile
        var instance: WaselAccessibilityService? = null
    }
}
