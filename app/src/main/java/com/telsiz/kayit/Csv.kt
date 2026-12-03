package com.telsiz.kayit

object Csv {
    private val header = listOf(
        "Çağrı İşareti", "Ad Soyad", "İl", "QTH", "Bölge",
        "Telefon", "E-posta", "Son Görüşme", "Frekans / Mod", "Not"
    )

    private fun esc(s: String): String =
        if (s.contains(';') || s.contains(',') || s.contains('"') || s.contains('\n') || s.contains('\r'))
            "\"" + s.replace("\"", "\"\"") + "\""
        else s

    /** Excel (Türkçe) için ; ayraçlı, UTF-8 BOM'lu CSV üretir. */
    fun export(list: List<Contact>): String {
        val sb = StringBuilder("\uFEFF")
        sb.append(header.joinToString(";")).append("\r\n")
        for (c in list) {
            sb.append(
                listOf(
                    c.callsign, c.name, c.city, c.qth, c.region,
                    c.phone, c.email, c.lastDate, c.freqMode, c.note
                ).joinToString(";") { esc(it) }
            ).append("\r\n")
        }
        return sb.toString()
    }

    fun parse(text: String): List<List<String>> {
        val t = text.removePrefix("\uFEFF")
        val firstLine = t.lineSequence().firstOrNull() ?: ""
        val d = if (firstLine.count { it == ';' } >= firstLine.count { it == ',' }) ';' else ','
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < t.length) {
            val ch = t[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < t.length && t[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cur.append(ch)
                }
            } else {
                when {
                    ch == '"' -> inQuotes = true
                    ch == d -> {
                        row.add(cur.toString())
                        cur.clear()
                    }
                    ch == '\n' -> {
                        row.add(cur.toString())
                        cur.clear()
                        rows.add(row)
                        row = mutableListOf()
                    }
                    ch == '\r' -> {}
                    else -> cur.append(ch)
                }
            }
            i++
        }
        if (cur.isNotEmpty() || row.isNotEmpty()) {
            row.add(cur.toString())
            rows.add(row)
        }
        return rows
    }

    /** Dönen değer: (yeni eklenen, güncellenen) kayıt sayısı. */
    fun importInto(db: Db, text: String): Pair<Int, Int> {
        var rows = parse(text).filter { r -> r.any { it.isNotBlank() } }
        if (rows.isNotEmpty() && rows[0].getOrNull(0)?.contains("ağrı", ignoreCase = true) == true) {
            rows = rows.drop(1)
        }
        var added = 0
        var updated = 0
        for (r in rows) {
            val cs = (r.getOrNull(0) ?: "").trim().uppercase()
            if (cs.isEmpty()) continue
            fun cell(i: Int): String = (r.getOrNull(i) ?: "").trim()
            val c = Contact(cs, cell(1), cell(2), cell(3), cell(4), cell(5), cell(6), cell(7), cell(8), cell(9))
            val ex = db.get(cs)
            if (ex == null) {
                db.upsert(c)
                added++
            } else {
                db.upsert(ex.mergeWith(c))
                updated++
            }
        }
        return Pair(added, updated)
    }
}
