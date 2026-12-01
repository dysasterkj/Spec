package com.kjota.spec.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Environment
import android.os.FileObserver
import android.os.IBinder
import com.kjota.spec.data.SpecDb
import java.io.File

class MediaWatcherService : Service() {

    private val observers = ArrayList<FileObserver>()

    private val mediaSubdirs = listOf(
        "WhatsApp Voice Notes",
        "WhatsApp Audio",
        "WhatsApp Images",
        "WhatsApp Video",
        "WhatsApp Animated Gifs"
    )

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundSafe()
        // En cada arranque (incluida cada apertura de la app) re-escanea y copia lo nuevo.
        Thread {
            try {
                scanAll()
                ensureObservers()
            } catch (_: Throwable) {
            }
        }.start()
        return START_STICKY
    }

    private fun startForegroundSafe() {
        val channelId = "spec_watch"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val ch = NotificationChannel(channelId, "Spec", NotificationManager.IMPORTANCE_MIN)
        ch.setShowBadge(false)
        nm.createNotificationChannel(ch)

        val notif: Notification = Notification.Builder(this, channelId)
            .setContentTitle("Spec")
            .setContentText("Guardando multimedia")
            .setSmallIcon(android.R.drawable.ic_menu_save)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, notif)
        }
    }

    private fun scanAll() {
        val base = Environment.getExternalStorageDirectory()
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            val mediaDir = File(base, "Android/media/$pkg/WhatsApp/Media")
            if (mediaDir.exists()) scanExisting(mediaDir, pkg)
        }
    }

    private fun ensureObservers() {
        if (observers.isNotEmpty()) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val base = Environment.getExternalStorageDirectory()
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            val mediaDir = File(base, "Android/media/$pkg/WhatsApp/Media")
            if (!mediaDir.exists()) continue
            val obs = object : FileObserver(mediaDir, CREATE or CLOSE_WRITE or MOVED_TO) {
                override fun onEvent(event: Int, path: String?) {
                    if (path == null) return
                    handleFile(File(mediaDir, path), pkg)
                }
            }
            obs.startWatching()
            observers.add(obs)
        }
    }

    private fun scanExisting(mediaDir: File, pkg: String) {
        // Ultimos 30 dias, carpeta por carpeta (con tope por carpeta) para que las notas de voz
        // no queden fuera aunque haya muchas fotos o videos.
        val cutoff = System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000
        for (sub in mediaSubdirs) {
            val d = File(mediaDir, sub)
            if (!d.exists()) continue
            try {
                d.walkTopDown().maxDepth(3)
                    .filter { it.isFile && it.lastModified() >= cutoff }
                    .sortedByDescending { it.lastModified() }
                    .take(200)
                    .forEach { handleFile(it, pkg) }
            } catch (_: Throwable) {
            }
        }
    }

    private fun handleFile(f: File, pkg: String) {
        try {
            if (!f.isFile || f.length() == 0L) return
            val type = typeOf(f) ?: return
            val dest = copyToPrivate(f, type) ?: return
            SpecDb(applicationContext).insertMedia(pkg, "", dest.absolutePath, type, f.lastModified())
        } catch (_: Throwable) {
        }
    }

    private fun typeOf(f: File): String? {
        val path = f.absolutePath.lowercase()
        val name = f.name.lowercase()
        if (name == ".nomedia" || name.endsWith(".tmp") || name.endsWith(".crypt")) return null
        return when {
            path.contains("voice note") -> "voice"
            name.endsWith(".opus") -> "voice"
            name.endsWith(".ogg") || name.endsWith(".mp3") || name.endsWith(".m4a") ||
                name.endsWith(".aac") || name.endsWith(".wav") -> "audio"
            name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".png") ||
                name.endsWith(".webp") -> "image"
            name.endsWith(".mp4") || name.endsWith(".3gp") || name.endsWith(".mkv") -> "video"
            else -> null
        }
    }

    private fun copyToPrivate(src: File, type: String): File? {
        val dir = File(getExternalFilesDir(null), type)
        if (!dir.exists()) dir.mkdirs()
        val dest = File(dir, src.name)
        if (dest.exists() && dest.length() == src.length()) return dest
        src.inputStream().use { input -> dest.outputStream().use { output -> input.copyTo(output) } }
        return dest
    }

    override fun onDestroy() {
        for (o in observers) o.stopWatching()
        observers.clear()
        super.onDestroy()
    }
}
