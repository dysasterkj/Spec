package com.kjota.spec.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.kjota.spec.BuildConfig
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object Updater {

    private const val API = "https://api.github.com/repos/dysasterkj/Spec/releases/latest"
    private const val APK_URL = "https://github.com/dysasterkj/Spec/releases/latest/download/spec.apk"

    data class Result(val updateAvailable: Boolean, val remoteVersion: String?, val error: String?)

    fun check(): Result {
        return try {
            val conn = URL(API).openConnection() as HttpURLConnection
            conn.connectTimeout = 15000
            conn.readTimeout = 15000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "Spec-App")
            val code = conn.responseCode
            if (code != 200) return Result(false, null, "HTTP $code")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val remote = json.optString("body").trim().ifEmpty { json.optString("name").trim() }
            val available = remote.isNotEmpty() && remote != BuildConfig.VERSION_NAME
            Result(available, remote, null)
        } catch (e: Throwable) {
            Result(false, null, e.message ?: "error")
        }
    }

    fun downloadApk(context: Context, onProgress: (Int) -> Unit = {}): File? {
        return try {
            val conn = URL(APK_URL).openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = true
            conn.connectTimeout = 20000
            conn.readTimeout = 60000
            conn.setRequestProperty("User-Agent", "Spec-App")
            if (conn.responseCode != 200) return null
            val total = conn.contentLengthLong
            val dir = File(context.cacheDir, "apk")
            if (!dir.exists()) dir.mkdirs()
            val out = File(dir, "spec-update.apk")
            conn.inputStream.use { input ->
                out.outputStream().use { o ->
                    val buf = ByteArray(16 * 1024)
                    var done = 0L
                    var lastPct = -1
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        o.write(buf, 0, read)
                        done += read
                        if (total > 0) {
                            val pct = ((done * 100) / total).toInt()
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct)
                            }
                        }
                    }
                }
            }
            onProgress(100)
            out
        } catch (e: Throwable) {
            null
        }
    }

    fun install(context: Context, apk: File) {
        val uri: Uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }
}
