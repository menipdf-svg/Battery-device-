package com.menipdf.batteryscan.core

/** פריט צריכה אחד: מפתח + mAh מצטבר מאז הטעינה האחרונה (כפי שהמערכת מחשבת). */
data class PowerEntry(val key: String, val mah: Double)

sealed class ReadResult {
    data class Ok(val entries: List<PowerEntry>) : ReadResult()
    data class Fail(val message: String, val rawHead: String = "") : ReadResult()
}

/**
 * קורא את נתוני הסוללה האמיתיים של המערכת דרך `dumpsys batterystats`.
 * דורש שההרשאות DUMP + BATTERY_STATS הוענקו דרך ADB.
 */
object DumpsysReader {
    private val uidRe = Regex("""^\s*Uid\s+(\S+):\s+([0-9]+(?:\.[0-9]+)?)""")
    private val catRe = Regex("""^\s*([A-Za-z][A-Za-z ]*?):\s+([0-9]+(?:\.[0-9]+)?)""")
    private val userAppRe = Regex("""^u(\d+)a(\d+)$""")

    fun read(): ReadResult {
        val head = ArrayList<String>()
        try {
            var map = exec(arrayOf("dumpsys", "batterystats"), head, ::parseText)
            if (map.isEmpty()) {
                map = exec(arrayOf("dumpsys", "batterystats", "--checkin"), head, ::parseCheckin)
            }
            if (map.isNotEmpty()) {
                return ReadResult.Ok(map.map { PowerEntry(it.key, it.value) })
            }
        } catch (e: Exception) {
            return ReadResult.Fail("שגיאה בהרצת dumpsys: ${e.message}", head.joinToString("\n"))
        }
        val joined = head.joinToString("\n")
        val denied = joined.contains("Permission Denial", true) ||
            joined.contains("SecurityException", true) ||
            joined.contains("denied", true)
        val msg = if (denied) {
            "אין הרשאה – הרץ את פקודות ה-ADB ואז לחץ \"בדוק שוב\"."
        } else {
            "לא נמצאו נתוני צריכת חשמל בפלט של המערכת. ייתכן שהגרסה או היצרן מציגים פורמט אחר."
        }
        return ReadResult.Fail(msg, joined)
    }

    private fun exec(
        args: Array<String>,
        head: MutableList<String>,
        parser: (Iterator<String>, MutableList<String>) -> LinkedHashMap<String, Double>,
    ): LinkedHashMap<String, Double> {
        val p = ProcessBuilder(*args).redirectErrorStream(true).start()
        try {
            return p.inputStream.bufferedReader().use { r -> parser(r.lineSequence().iterator(), head) }
        } finally {
            p.destroy()
        }
    }

    private fun addHead(head: MutableList<String>, line: String) {
        if (head.size < 12) head.add(line.take(160))
    }

    private fun parseText(lines: Iterator<String>, head: MutableList<String>): LinkedHashMap<String, Double> {
        val out = LinkedHashMap<String, Double>()
        var inSection = false
        while (lines.hasNext()) {
            val line = lines.next()
            addHead(head, line)
            if (!inSection) {
                if (line.contains("Estimated power use (mAh)")) inSection = true
                continue
            }
            if (line.isBlank()) {
                if (out.isNotEmpty()) break else continue
            }
            if (!line.startsWith(" ")) break
            val u = uidRe.find(line)
            if (u != null) {
                val mah = u.groupValues[2].toDoubleOrNull() ?: continue
                out.merge(uidKey(u.groupValues[1]), mah) { a, b -> a + b }
                continue
            }
            val c = catRe.find(line)
            if (c != null) {
                val name = c.groupValues[1].trim()
                if (name == "Capacity") continue
                val mah = c.groupValues[2].toDoubleOrNull() ?: continue
                out.merge("cat:$name", mah) { a, b -> a + b }
            }
        }
        return out
    }

    /** שורות checkin: 9,<uid>,l,pwi,<label>,<mAh>,... */
    private fun parseCheckin(lines: Iterator<String>, head: MutableList<String>): LinkedHashMap<String, Double> {
        val out = LinkedHashMap<String, Double>()
        while (lines.hasNext()) {
            val line = lines.next()
            addHead(head, line)
            val f = line.split(',')
            if (f.size >= 6 && f[3] == "pwi") {
                val mah = f[5].toDoubleOrNull() ?: continue
                val key = if (f[4] == "uid") "uid:${f[1]}" else "cat:${f[4]}"
                out.merge(key, mah) { a, b -> a + b }
            }
        }
        return out
    }

    private fun uidKey(tok: String): String {
        tok.toIntOrNull()?.let { return "uid:$it" }
        val m = userAppRe.matchEntire(tok)
        if (m != null) {
            val uid = m.groupValues[1].toInt() * 100000 + 10000 + m.groupValues[2].toInt()
            return "uid:$uid"
        }
        return "raw:$tok"
    }
}
