package com.kjota.spec.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.kjota.spec.data.SpecDb

class SpecNotificationListener : NotificationListenerService() {

    private val packages = setOf("com.whatsapp", "com.whatsapp.w4b")

    override fun onListenerConnected() {
        // Al conectar, captura lo que ya este en la barra de notificaciones.
        try {
            activeNotifications?.forEach { process(it) }
        } catch (_: Throwable) {
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        process(sbn)
    }

    private fun process(sbn: StatusBarNotification) {
        try {
            if (sbn.packageName !in packages) return
            val n = sbn.notification ?: return
            if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
            if (n.flags and Notification.FLAG_FOREGROUND_SERVICE != 0) return

            val extras = n.extras ?: return
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim() ?: return
            if (title.isEmpty()) return

            val lower = title.lowercase()
            if (lower == "whatsapp" || lower == "whatsapp business") return
            if (lower.contains("copia de seguridad") || lower.contains("backing up")) return

            val db = SpecDb(applicationContext)
            val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            if (lines != null && lines.isNotEmpty()) {
                for (line in lines) {
                    val t = line?.toString()?.trim() ?: continue
                    if (t.isNotEmpty()) db.insertMessage(sbn.packageName, title, t, sbn.postTime)
                }
            } else {
                val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim() ?: return
                if (text.isEmpty()) return
                if (text.contains("mensajes nuevos") || text.contains("new messages")) return
                db.insertMessage(sbn.packageName, title, text, sbn.postTime)
            }
        } catch (_: Throwable) {
        }
    }
}
