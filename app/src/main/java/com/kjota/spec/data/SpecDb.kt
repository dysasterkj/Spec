package com.kjota.spec.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class SpecDb(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE messages (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "pkg TEXT, sender TEXT, author TEXT, text TEXT, ts INTEGER)"
        )
        db.execSQL(
            "CREATE TABLE media (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "pkg TEXT, sender TEXT, path TEXT UNIQUE, type TEXT, ts INTEGER)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            // Rehacemos solo mensajes (agrega columna author y limpia el formato viejo); la multimedia se conserva.
            db.execSQL("DROP TABLE IF EXISTS messages")
            db.execSQL(
                "CREATE TABLE messages (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "pkg TEXT, sender TEXT, author TEXT, text TEXT, ts INTEGER)"
            )
        }
    }

    fun insertMessage(pkg: String, sender: String, author: String, text: String, ts: Long) {
        val db = writableDatabase
        // Dedupe exacto: WhatsApp reenvia el historial en cada notificacion, pero cada mensaje real conserva su hora.
        val c = db.rawQuery(
            "SELECT id FROM messages WHERE sender=? AND text=? AND ts=?",
            arrayOf(sender, text, ts.toString())
        )
        val dup = c.moveToFirst()
        c.close()
        if (dup) return
        val v = ContentValues().apply {
            put("pkg", pkg); put("sender", sender); put("author", author); put("text", text); put("ts", ts)
        }
        db.insert("messages", null, v)
    }

    fun deleteMessages(ids: List<Long>) {
        if (ids.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (id in ids) db.delete("messages", "id=?", arrayOf(id.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun insertMedia(pkg: String, sender: String, path: String, type: String, ts: Long) {
        val v = ContentValues().apply {
            put("pkg", pkg); put("sender", sender); put("path", path); put("type", type); put("ts", ts)
        }
        writableDatabase.insertWithOnConflict("media", null, v, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun recentMessages(limit: Int = 2000): List<Message> {
        val list = ArrayList<Message>()
        val c = readableDatabase.rawQuery(
            "SELECT id,pkg,sender,author,text,ts FROM messages ORDER BY ts DESC LIMIT ?",
            arrayOf(limit.toString())
        )
        while (c.moveToNext()) {
            list.add(
                Message(
                    c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "",
                    c.getString(3) ?: "", c.getString(4) ?: "", c.getLong(5)
                )
            )
        }
        c.close()
        return list
    }

    fun messagesBySender(sender: String): List<Message> {
        val list = ArrayList<Message>()
        val c = readableDatabase.rawQuery(
            "SELECT id,pkg,sender,author,text,ts FROM messages WHERE sender=? ORDER BY ts ASC",
            arrayOf(sender)
        )
        while (c.moveToNext()) {
            list.add(
                Message(
                    c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "",
                    c.getString(3) ?: "", c.getString(4) ?: "", c.getLong(5)
                )
            )
        }
        c.close()
        return list
    }

    fun media(type: String?): List<MediaItem> {
        val list = ArrayList<MediaItem>()
        val sql: String
        val args: Array<String>?
        if (type == null) {
            sql = "SELECT id,pkg,sender,path,type,ts FROM media ORDER BY ts DESC"
            args = null
        } else {
            sql = "SELECT id,pkg,sender,path,type,ts FROM media WHERE type=? ORDER BY ts DESC"
            args = arrayOf(type)
        }
        val c = readableDatabase.rawQuery(sql, args)
        while (c.moveToNext()) {
            list.add(
                MediaItem(
                    c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "",
                    c.getString(3) ?: "", c.getString(4) ?: "", c.getLong(5)
                )
            )
        }
        c.close()
        return list
    }

    companion object {
        const val DB_NAME = "spec.db"
        const val DB_VERSION = 2
    }
}
