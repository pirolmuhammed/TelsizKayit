package com.telsiz.kayit

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Contact(
    val callsign: String,
    val name: String = "",
    val city: String = "",
    val qth: String = "",
    val region: String = "",
    val phone: String = "",
    val email: String = "",
    val lastDate: String = "",
    val freqMode: String = "",
    val note: String = ""
)

/** Yeni bilgilerden dolu olanları alır, boş olanlar için eski değeri korur. */
fun Contact.mergeWith(n: Contact): Contact = Contact(
    callsign,
    n.name.ifBlank { name },
    n.city.ifBlank { city },
    n.qth.ifBlank { qth },
    n.region.ifBlank { region },
    n.phone.ifBlank { phone },
    n.email.ifBlank { email },
    n.lastDate.ifBlank { lastDate },
    n.freqMode.ifBlank { freqMode },
    n.note.ifBlank { note }
)

class Db(context: Context) : SQLiteOpenHelper(context, "telsiz.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE contacts (
                callsign TEXT PRIMARY KEY NOT NULL,
                name TEXT NOT NULL DEFAULT '',
                city TEXT NOT NULL DEFAULT '',
                qth TEXT NOT NULL DEFAULT '',
                region TEXT NOT NULL DEFAULT '',
                phone TEXT NOT NULL DEFAULT '',
                email TEXT NOT NULL DEFAULT '',
                last_date TEXT NOT NULL DEFAULT '',
                freq_mode TEXT NOT NULL DEFAULT '',
                note TEXT NOT NULL DEFAULT ''
            )"""
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    private fun read(c: Cursor): Contact = Contact(
        callsign = c.getString(c.getColumnIndexOrThrow("callsign")),
        name = c.getString(c.getColumnIndexOrThrow("name")),
        city = c.getString(c.getColumnIndexOrThrow("city")),
        qth = c.getString(c.getColumnIndexOrThrow("qth")),
        region = c.getString(c.getColumnIndexOrThrow("region")),
        phone = c.getString(c.getColumnIndexOrThrow("phone")),
        email = c.getString(c.getColumnIndexOrThrow("email")),
        lastDate = c.getString(c.getColumnIndexOrThrow("last_date")),
        freqMode = c.getString(c.getColumnIndexOrThrow("freq_mode")),
        note = c.getString(c.getColumnIndexOrThrow("note"))
    )

    fun all(): List<Contact> {
        val out = mutableListOf<Contact>()
        readableDatabase.query("contacts", null, null, null, null, null, "callsign COLLATE NOCASE").use { c ->
            while (c.moveToNext()) out.add(read(c))
        }
        return out
    }

    fun get(callsign: String): Contact? {
        readableDatabase.query(
            "contacts", null, "callsign = ? COLLATE NOCASE", arrayOf(callsign), null, null, null
        ).use { c ->
            return if (c.moveToFirst()) read(c) else null
        }
    }

    fun upsert(c: Contact) {
        val v = ContentValues().apply {
            put("callsign", c.callsign)
            put("name", c.name)
            put("city", c.city)
            put("qth", c.qth)
            put("region", c.region)
            put("phone", c.phone)
            put("email", c.email)
            put("last_date", c.lastDate)
            put("freq_mode", c.freqMode)
            put("note", c.note)
        }
        writableDatabase.insertWithOnConflict("contacts", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun delete(callsign: String) {
        writableDatabase.delete("contacts", "callsign = ? COLLATE NOCASE", arrayOf(callsign))
    }
}
