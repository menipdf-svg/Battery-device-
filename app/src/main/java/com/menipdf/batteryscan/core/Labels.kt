package com.menipdf.batteryscan.core

import android.content.Context

data class Resolved(val label: String, val pkg: String?, val isApp: Boolean)

/** הופך מפתח גולמי ("uid:10123", "cat:Screen") לשם קריא בעברית. */
object Labels {
    private val cache = HashMap<String, Resolved>()

    private val cats = mapOf(
        "screen" to "מסך",
        "scrn" to "מסך",
        "idle" to "מכשיר במצב סרק",
        "cell standby" to "המתנה סלולרית",
        "cell" to "המתנה סלולרית",
        "mobile radio" to "רדיו סלולרי",
        "wifi" to "Wi-Fi",
        "bluetooth" to "Bluetooth",
        "blue" to "Bluetooth",
        "phone calls" to "שיחות",
        "phone" to "שיחות",
        "flashlight" to "פנס",
        "camera" to "מצלמה",
        "ambient display" to "תצוגה תמידית",
        "memory" to "זיכרון",
        "gnss" to "GPS",
        "system services" to "שירותי מערכת",
        "unaccounted" to "לא מוסבר",
        "unacc" to "לא מוסבר",
    )

    @Synchronized
    fun resolve(ctx: Context, key: String): Resolved = cache.getOrPut(key) { compute(ctx, key) }

    private fun compute(ctx: Context, key: String): Resolved {
        if (key.startsWith("cat:")) {
            val name = key.removePrefix("cat:")
            return Resolved(cats[name.lowercase()] ?: name, null, false)
        }
        if (key.startsWith("raw:")) {
            return Resolved("שירות מערכת (${key.removePrefix("raw:")})", null, false)
        }
        val uid = key.removePrefix("uid:").toIntOrNull() ?: return Resolved(key, null, false)
        val appId = uid % 100000
        if (appId < 10000) {
            val name = when (appId) {
                0 -> "Root"
                1000 -> "מערכת אנדרואיד"
                1001 -> "שירותי טלפון / רדיו"
                else -> "שירות מערכת ($appId)"
            }
            return Resolved(name, null, false)
        }
        val pm = ctx.packageManager
        val pkg = pm.getPackagesForUid(uid)?.firstOrNull()
        if (pkg == null) return Resolved("אפליקציה שהוסרה ($uid)", null, true)
        @Suppress("DEPRECATION")
        val label = try {
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) {
            pkg
        }
        return Resolved(label, pkg, true)
    }
}
