package com.menipdf.batteryscan.core

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.menipdf.batteryscan.data.AppDb
import com.menipdf.batteryscan.data.Snapshot

/** לוקח דגימה אחת: קורא את נתוני המערכת ושומר אותם יחד עם אחוז הסוללה ומצב הטעינה. */
object Sampler {
    suspend fun sample(ctx: Context): ReadResult {
        val prefs = Prefs(ctx)
        val result = DumpsysReader.read()
        if (result is ReadResult.Ok) {
            val (level, charging) = batteryState(ctx)
            val entries = LinkedHashMap<String, Double>()
            for (e in result.entries) {
                if (e.mah > 0) entries[e.key] = e.mah
            }
            AppDb.get(ctx).dao().insertAll(
                Snapshot(ts = System.currentTimeMillis(), level = level, charging = charging),
                entries,
            )
            prefs.lastSampleTs = System.currentTimeMillis()
            prefs.lastError = null
        } else if (result is ReadResult.Fail) {
            prefs.lastError = result.message
        }
        return result
    }

    private fun batteryState(ctx: Context): Pair<Int, Boolean> {
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val plugged = (i?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        val pct = if (level >= 0 && scale > 0) level * 100 / scale else -1
        return pct to plugged
    }
}
