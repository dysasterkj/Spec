package com.kjota.spec.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.kjota.spec.data.SpecDb

class SpecNotificationListener : NotificationListenerService() {

    private val packages = setOf("com.whatsapp", "com.whatsapp.w4b")
    private val countSuffix = Regex("\\s*\\(\\d+\\s+(mensajes|messages)\\)\\s*:?\\s*$")

    override fun onListenerConnected() {
        try {
            activeNotifications?.forEach { process(it) }
        } catch (_: Throwable) {
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        process(sbn)
    }

    // Normaliza el titulo a un solo nombre de chat: quita "(N mensajes):" y el "Grupo: ~ Remitente".
    private fun chatName(raw: String): String {
        var s = raw.trim().replace(countSuffix, "")
        val idx = s.indexOf(": ~")
        if (idx > 0) s = s.substring(0, idx)
        return s.trimEnd(':', ' ').trim()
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

            // Camino preferido: MessagingStyle trae cada mensaje con su autor y su hora real.
            val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
            if (style != null && style.messages.isNotEmpty()) {
                val convTitle = style.conversationTitle?.toString()?.trim()
                val chat = if (!convTitle.isNullOrEmpty()) chatName(convTitle) else chatName(title)
                for (m in style.messages) {
                    val text = m.text?.toString()?.trim() ?: continue
                    if (text.isEmpty()) continue
                    var author = m.person?.name?.toString()?.trim() ?: ""
                    if (author == chat) author = ""
                    db.insertMessage(sbn.packageName, chat, author, text, m.timestamp)
                }
                return
            }

            // Respaldo: notificacion clasica sin MessagingStyle.
            val chat = chatName(title)
            val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            if (lines != null && lines.isNotEmpty()) {
                for (line in lines) {
                    val t = line?.toString()?.trim() ?: continue
                    if (t.isNotEmpty()) db.insertMessage(sbn.packageName, chat, "", t, sbn.postTime)
                }
            } else {
                val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim() ?: return
                if (text.isEmpty()) return
                if (text.contains("mensajes nuevos") || text.contains("new messages")) return
                db.insertMessage(sbn.packageName, chat, "", text, sbn.postTime)
            }
        } catch (_: Throwable) {
        }
    }
}
