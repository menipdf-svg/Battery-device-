package com.menipdf.batteryscan.core

import android.content.Context
import com.menipdf.batteryscan.data.AppDb
import com.menipdf.batteryscan.data.Snapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AppUsage(
    val key: String,
    val label: String,
    val pkg: String?,
    val isApp: Boolean,
    val mah: Double,
    val percent: Double,
    /** יום (yyyy-MM-dd) ← mAh באותו יום */
    val perDay: List<Pair<String, Double>>,
)

data class Report(
    val usages: List<AppUsage>,
    val totalMah: Double,
    val samples: Int,
    val firstTs: Long,
    val lastTs: Long,
    val resets: Int,
    val unpluggedDropPercent: Int,
)

/**
 * המערכת מחזיקה צריכה מצטברת מאז הטעינה האחרונה, ולכן היא מתאפסת בכל טעינה.
 * כאן מחשבים הפרשים בין דגימות עוקבות, ומזהים איפוס (הסכום קטן פתאום) –
 * ואז סוכמים הכול לאורך כל ימי הסריקה.
 */
object Analyzer {
    private val ignore = setOf("cat:Overcounted", "cat:over", "cat:Capacity")

    suspend fun build(ctx: Context): Report {
        val dao = AppDb.get(ctx).dao()
        val snaps = dao.snapshots()
        val rows = dao.samples()

        val bySnap = HashMap<Long, HashMap<String, Double>>()
        for (r in rows) bySnap.getOrPut(r.snapshotId) { HashMap() }[r.itemKey] = r.mah

        val totals = HashMap<String, Double>()
        val perDay = HashMap<String, HashMap<String, Double>>()
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        var resets = 0
        var drop = 0
        var prevMap: Map<String, Double>? = null
        var prevSnap: Snapshot? = null

        for (s in snaps) {
            val cur = bySnap[s.id] ?: emptyMap()
            val p = prevMap
            val ps = prevSnap
            if (p != null && ps != null) {
                val curTotal = cur.filterKeys { it !in ignore }.values.sum()
                val prevTotal = p.filterKeys { it !in ignore }.values.sum()
                val reset = prevTotal > 0 && curTotal < prevTotal * 0.85
                if (reset) resets++
                val day = fmt.format(Date(s.ts))
                for ((k, v) in cur) {
                    if (k in ignore) continue
                    val d = if (reset) v else v - (p[k] ?: 0.0)
                    if (d > 0) {
                        totals.merge(k, d) { a, b -> a + b }
                        perDay.getOrPut(day) { HashMap() }.merge(k, d) { a, b -> a + b }
                    }
                }
                if (!s.charging && !ps.charging && s.level in 0 until ps.level) {
                    drop += ps.level - s.level
                }
            }
            prevMap = cur
            prevSnap = s
        }

        val sum = totals.values.sum()
        val usages = totals.map { (k, v) ->
            val r = Labels.resolve(ctx, k)
            AppUsage(
                key = k,
                label = r.label,
                pkg = r.pkg,
                isApp = r.isApp,
                mah = v,
                percent = if (sum > 0) v / sum * 100 else 0.0,
                perDay = perDay.mapNotNull { (day, m) -> m[k]?.let { day to it } }.sortedBy { it.first },
            )
        }.sortedByDescending { it.mah }

        return Report(
            usages = usages,
            totalMah = sum,
            samples = snaps.size,
            firstTs = snaps.firstOrNull()?.ts ?: 0L,
            lastTs = snaps.lastOrNull()?.ts ?: 0L,
            resets = resets,
            unpluggedDropPercent = drop,
        )
    }
}
