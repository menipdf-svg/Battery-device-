package com.menipdf.batteryscan.core

import android.content.Context
import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

enum class ShizukuState { NOT_INSTALLED, NOT_RUNNING, NEEDS_PERMISSION, READY }

/**
 * עם Shizuku אפשר להעניק לאפליקציה את ההרשאות ישירות מהטלפון, בלי מחשב.
 * Shizuku מריץ את הפקודות בהרשאות shell, ואחרי ההענקה האיסוף ממשיך לעבוד
 * ברקע גם כש-Shizuku לא פעיל.
 */
object ShizukuHelper {
    const val PKG = "moe.shizuku.privileged.api"
    const val REQ_CODE = 4242
    private val perms = listOf("DUMP", "BATTERY_STATS", "PACKAGE_USAGE_STATS")

    @Suppress("DEPRECATION")
    fun state(ctx: Context): ShizukuState {
        if (!Shizuku.pingBinder()) {
            val installed = try {
                ctx.packageManager.getPackageInfo(PKG, 0)
                true
            } catch (e: Exception) {
                false
            }
            return if (installed) ShizukuState.NOT_RUNNING else ShizukuState.NOT_INSTALLED
        }
        if (Shizuku.isPreV11()) return ShizukuState.NOT_RUNNING
        return if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            ShizukuState.READY
        } else {
            ShizukuState.NEEDS_PERMISSION
        }
    }

    /** מעניק לאפליקציה את ההרשאות הנדרשות. מחזיר את פלט הפקודות (ריק = הצלחה). */
    fun grantSelf(ctx: Context): String {
        val pkg = ctx.packageName
        val cmds = perms.map { arrayOf("pm", "grant", pkg, "android.permission.$it") } +
            listOf(arrayOf("appops", "set", pkg, "GET_USAGE_STATS", "allow"))
        val sb = StringBuilder()
        for (c in cmds) sb.append(run(c))
        return sb.toString().trim()
    }

    // newProcess הוא private ב-Shizuku 13, ולכן קוראים לו דרך reflection.
    private fun run(cmd: Array<String>): String {
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java,
        )
        m.isAccessible = true
        val p = m.invoke(null, cmd, null, null) as Process
        val out = p.inputStream.bufferedReader().readText() + p.errorStream.bufferedReader().readText()
        p.waitFor()
        return out
    }
}
