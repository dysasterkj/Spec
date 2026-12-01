package com.kjota.spec

import android.app.Application
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

class SpecApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                val sw = StringWriter()
                e.printStackTrace(PrintWriter(sw))
                val f = File(getExternalFilesDir(null), "crash.txt")
                f.writeText("ts=" + System.currentTimeMillis() + "\n\n" + sw.toString())
            } catch (_: Throwable) {
            }
            prev?.uncaughtException(t, e)
        }
    }
}
