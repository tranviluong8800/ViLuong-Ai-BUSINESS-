package com.example.viluongassistant

import android.app.Notification
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import android.os.Handler
import android.os.Looper
import java.util.Locale

class AllNotifService : NotificationListenerService(), TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastSpokenKey = ""
    private var lastSpokenTime = 0L

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val res = tts?.setLanguage(Locale("vi", "VN"))
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.language = Locale.getDefault()
            }
            ttsReady = true
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return

        // Bỏ qua chính thông báo trạng thái của app để không lặp vô tận
        if (sbn.packageName == packageName) return
        if (sbn.notification.flags and Notification.FLAG_ONGOING_EVENT != 0) return

        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val content = if (bigText.isNotEmpty()) bigText else text

        if (title.isEmpty() && content.isEmpty()) return

        val appLabel = getAppLabel(sbn.packageName)
        val spokenText = when {
            title.isNotEmpty() && content.isNotEmpty() -> "Thông báo từ $appLabel, $title: $content"
            title.isNotEmpty() -> "Thông báo từ $appLabel: $title"
            else -> "Thông báo từ $appLabel: $content"
        }

        val dedupKey = "${sbn.packageName}|$spokenText"
        val now = System.currentTimeMillis()
        if (dedupKey == lastSpokenKey && now - lastSpokenTime < 4000L) return
        lastSpokenKey = dedupKey
        lastSpokenTime = now

        mainHandler.post {
            speakOut(spokenText)
        }
    }

    private fun speakOut(message: String) {
        if (ttsReady) {
            tts?.speak(message, TextToSpeech.QUEUE_ADD, null, "notif_${System.currentTimeMillis()}")
        }
    }

    private fun getAppLabel(pkg: String): String {
        return try {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            pkg
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
