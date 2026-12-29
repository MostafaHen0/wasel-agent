package com.dmteam.waselagent.service

import android.app.Notification
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.dmteam.waselagent.core.AgentState
import java.util.concurrent.CopyOnWriteArrayList

data class CachedMessage(
    val key: String,
    val app: String,
    val sender: String,
    val text: String,
    val timestamp: Long,
    val replyAction: Notification.Action?
)

class WaselNotificationService : NotificationListenerService() {

    private val supportedApps = mapOf(
        "com.whatsapp" to "WhatsApp",
        "com.whatsapp.w4b" to "WhatsApp Business",
        "org.telegram.messenger" to "Telegram",
        "com.facebook.orca" to "Messenger"
    )

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        AgentState.setNotification(true)
        AgentState.addLog("SYS", "مراقب الرسايل + MediaSession جاهزين")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val appLabel = supportedApps[sbn.packageName] ?: return
        val extras = sbn.notification.extras ?: return
        val sender = extras.getString(Notification.EXTRA_TITLE)?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (sender.isEmpty() || text.isEmpty()) return

        val replyAction = sbn.notification.actions?.firstOrNull { action ->
            action.remoteInputs?.isNotEmpty() == true
        }

        recentMessages.removeAll { it.app == appLabel && it.sender == sender }
        recentMessages.add(
            0,
            CachedMessage(sbn.key, appLabel, sender, text, sbn.postTime, replyAction)
        )
        while (recentMessages.size > 20) {
            recentMessages.removeAt(recentMessages.lastIndex)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) instance = null
        AgentState.setNotification(false)
    }

    fun getActiveMediaController(): MediaController? {
        return runCatching {
            val msm = getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
            val comp = ComponentName(this, WaselNotificationService::class.java)
            val sessions = msm.getActiveSessions(comp)
            sessions.firstOrNull {
                it.playbackState?.state == PlaybackState.STATE_PLAYING
            } ?: sessions.firstOrNull()
        }.getOrNull()
    }

    fun getNowPlayingSummary(): String {
        val mc = getActiveMediaController() ?: return "مفيش أغنية أو فيديو شغال دلوقتي."
        val meta = mc.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "غير معروف"
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: ""
        val state = when (mc.playbackState?.state) {
            PlaybackState.STATE_PLAYING -> "شغال"
            PlaybackState.STATE_PAUSED -> "متوقف مؤقتاً"
            else -> "واقف"
        }
        val artistPart = if (artist.isNotBlank()) " — $artist" else ""
        return "[$state] $title$artistPart (${mc.packageName})"
    }

    fun controlActiveMedia(action: String): String {
        val mc = getActiveMediaController() ?: return "NOT_SESSION"
        val tc = mc.transportControls
        val pos = mc.playbackState?.position ?: 0L
        return when (action.lowercase()) {
            "play" -> { tc.play(); "OK: شغّلت الميديا" }
            "pause" -> { tc.pause(); "OK: وقّفت الميديا" }
            "toggle" -> {
                if (mc.playbackState?.state == PlaybackState.STATE_PLAYING) {
                    tc.pause(); "OK: وقّفت الميديا"
                } else {
                    tc.play(); "OK: كمّلت الميديا"
                }
            }
            "next", "skip" -> { tc.skipToNext(); "OK: شغّلت اللي بعدها" }
            "previous", "prev" -> { tc.skipToPrevious(); "OK: رجعت للي قبلها" }
            "forward", "seek_forward" -> { tc.seekTo(pos + 15_000L); "OK: قدّمت 15 ثانية" }
            "rewind", "seek_back" -> { tc.seekTo((pos - 15_000L).coerceAtLeast(0L)); "OK: رجّعت 15 ثانية" }
            "stop" -> { tc.stop(); "OK: قفلت الميديا" }
            else -> "ERROR: أمر ميديا غير معروف"
        }
    }

    fun getRecentSummary(): String {
        if (recentMessages.isEmpty()) return "مفيش رسايل جديدة دلوقتي."
        return recentMessages.take(6).joinToString("\n") {
            "- [${it.app}] من ${it.sender}: \"${it.text}\""
        }
    }

    fun replyToSender(senderQuery: String, replyText: String): String {
        val lower = senderQuery.lowercase().trim()
        val target = recentMessages.firstOrNull {
            it.sender.lowercase().contains(lower)
        } ?: return "NOT_FOUND: مفيش إشعار جديد من '$senderQuery'"

        val action = target.replyAction ?: return "ERROR: الإشعار مش بيدعم الرد المباشر."
        val remoteInputs = action.remoteInputs ?: return "ERROR: لا يوجد حقل رد."

        val intent = Intent()
        val bundle = Bundle()
        for (input in remoteInputs) {
            bundle.putCharSequence(input.resultKey, replyText)
        }
        RemoteInput.addResultsToIntent(remoteInputs, intent, bundle)
        action.actionIntent.send(this, 0, intent)
        return "OK: بعت الرد على ${target.app} لـ ${target.sender}: '$replyText'"
    }

    companion object {
        @Volatile
        var instance: WaselNotificationService? = null
        val recentMessages = CopyOnWriteArrayList<CachedMessage>()
    }
}
