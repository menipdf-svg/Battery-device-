package com.menipdf.batteryscan.core

import android.content.Context

class Prefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("scan", Context.MODE_PRIVATE)

    var scanning: Boolean
        get() = sp.getBoolean("scanning", false)
        set(v) { sp.edit().putBoolean("scanning", v).apply() }

    var finished: Boolean
        get() = sp.getBoolean("finished", false)
        set(v) { sp.edit().putBoolean("finished", v).apply() }

    var startTs: Long
        get() = sp.getLong("startTs", 0L)
        set(v) { sp.edit().putLong("startTs", v).apply() }

    var targetDays: Int
        get() = sp.getInt("targetDays", 3)
        set(v) { sp.edit().putInt("targetDays", v).apply() }

    var lastSampleTs: Long
        get() = sp.getLong("lastSampleTs", 0L)
        set(v) { sp.edit().putLong("lastSampleTs", v).apply() }

    var lastError: String?
        get() = sp.getString("lastError", null)
        set(v) { sp.edit().putString("lastError", v).apply() }
}
