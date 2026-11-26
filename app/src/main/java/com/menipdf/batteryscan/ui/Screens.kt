package com.menipdf.batteryscan.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.menipdf.batteryscan.core.AppUsage
import com.menipdf.batteryscan.core.Report
import com.menipdf.batteryscan.core.ShizukuHelper
import com.menipdf.batteryscan.core.ShizukuState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Root(vm: MainViewModel = viewModel()) {
    val st by vm.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }

    Scaffold(topBar = { TopAppBar(title = { Text("סורק סוללה") }) }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (st.ready) {
                null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                false -> SetupScreen(st, vm)
                true -> HomeScreen(st, vm)
            }
        }
    }
}

// ───────────────────────── הגדרה חד-פעמית (ADB) ─────────────────────────

@Composable
fun SetupScreen(st: UiState, vm: MainViewModel) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val pkg = ctx.packageName
    val cmds = listOf("DUMP", "BATTERY_STATS", "PACKAGE_USAGE_STATS")
        .joinToString("\n") { "adb shell pm grant $pkg android.permission.$it" }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("נדרשת הרשאה חד-פעמית", style = MaterialTheme.typography.headlineSmall) }
        item {
            Text(
                "כדי לקבל נתוני צריכת סוללה אמיתיים לכל אפליקציה, אנדרואיד דורשת להעניק לאפליקציה " +
                    "הרשאות מיוחדות דרך ADB. עושים את זה פעם אחת בלבד.",
            )
        }
        item { ShizukuCard(st, vm) }
        item { Text("אפשרות ב׳ – עם מחשב (ADB):", style = MaterialTheme.typography.titleMedium) }
        item {
            Text(
                "1. הפעל אפשרויות מפתח: הגדרות ← אודות הטלפון ← לחץ 7 פעמים על \"מספר build\".\n" +
                    "2. הפעל \"ניפוי באגים ב-USB\" (או \"ניפוי באגים אלחוטי\").\n" +
                    "3. חבר למחשב והרץ את הפקודות שלמטה בטרמינל.\n" +
                    "4. חזור לכאן ולחץ \"בדוק שוב\".",
            )
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        SelectionContainer {
                            Text(cmds, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { clip.setText(AnnotatedString(cmds)) }) {
                        Text("העתק פקודות")
                    }
                }
            }
        }
        item {
            Button(onClick = { vm.refresh() }, enabled = !st.busy) { Text("בדוק שוב") }
        }
        if (st.diag.isNotBlank()) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("אבחון", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            SelectionContainer {
                                Text(st.diag, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShizukuCard(st: UiState, vm: MainViewModel) {
    val ctx = LocalContext.current
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("אפשרות א׳ – בלי מחשב, עם Shizuku", style = MaterialTheme.typography.titleMedium)
            when (st.shizuku) {
                ShizukuState.NOT_INSTALLED -> {
                    Text("Shizuku לא מותקן. התקן אותו, הפעל אותו (ניפוי באגים אלחוטי מתוך האפליקציה שלו) וחזור לכאן.")
                    Button(onClick = {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
                    }) { Text("הורד את Shizuku") }
                }
                ShizukuState.NOT_RUNNING -> {
                    Text("Shizuku מותקן אבל לא פועל. פתח אותו, הפעל אותו וחזור לכאן.")
                    Button(onClick = {
                        ctx.packageManager.getLaunchIntentForPackage(ShizukuHelper.PKG)?.let { ctx.startActivity(it) }
                    }) { Text("פתח את Shizuku") }
                }
                ShizukuState.NEEDS_PERMISSION -> {
                    Text("Shizuku פעיל. לחץ כדי לאשר לאפליקציה גישה – ההרשאות יוענקו אוטומטית.")
                    Button(onClick = { vm.shizukuAction() }, enabled = !st.busy) { Text("אשר והענק הרשאות") }
                }
                ShizukuState.READY -> {
                    Text("Shizuku פעיל ומאושר. לחץ כדי להעניק את ההרשאות.")
                    Button(onClick = { vm.shizukuAction() }, enabled = !st.busy) { Text("הענק הרשאות עכשיו") }
                }
            }
            if (st.shizukuLog.isNotBlank()) {
                Text(st.shizukuLog, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
        }
    }
}

// ───────────────────────── מסך ראשי ─────────────────────────

@Composable
fun HomeScreen(st: UiState, vm: MainViewModel) {
    var onlyApps by remember { mutableStateOf(true) }
    var days by remember { mutableIntStateOf(3) }
    var selected by remember { mutableStateOf<AppUsage?>(null) }
    val ctx = LocalContext.current
    val report = st.report
    val list = remember(report, onlyApps) {
        (report?.usages ?: emptyList()).filter { !onlyApps || it.isApp }
    }
    val maxMah = list.maxOfOrNull { it.mah } ?: 1.0

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { StatusCard(st, days, { days = it }, vm) }

        if (st.scanning) {
            item {
                TextButton(onClick = {
                    ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }) { Text("מומלץ: הוצא את האפליקציה מחיסכון בסוללה (פותח הגדרות)") }
            }
        }

        if (report != null && report.samples >= 2) {
            item { SummaryCard(report) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = onlyApps, onClick = { onlyApps = true }, label = { Text("אפליקציות") })
                    FilterChip(selected = !onlyApps, onClick = { onlyApps = false }, label = { Text("הכל (כולל מערכת)") })
                }
            }
            items(list, key = { it.key }) { u ->
                UsageRow(u, maxMah) { selected = u }
            }
            item {
                OutlinedButton(onClick = { vm.resetData() }) { Text("מחק את כל הנתונים") }
            }
        } else {
            item {
                Text("צריך לפחות שתי דגימות כדי לחשב. הדגימה הבאה בעוד כ-15 דקות, או לחץ \"דגום עכשיו\".")
            }
        }
    }

    selected?.let { u -> DetailDialog(u) { selected = null } }
}

@Composable
private fun StatusCard(st: UiState, days: Int, onDays: (Int) -> Unit, vm: MainViewModel) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (st.scanning) {
                val day = (((System.currentTimeMillis() - st.startTs) / 86_400_000L) + 1)
                    .toInt().coerceAtMost(st.targetDays)
                val frac = ((System.currentTimeMillis() - st.startTs).toFloat() /
                    (st.targetDays * 86_400_000f)).coerceIn(0f, 1f)
                Text("הסריקה פעילה · יום $day מתוך ${st.targetDays}", style = MaterialTheme.typography.titleMedium)
                Text("דגימות: ${st.report?.samples ?: 0} · דגימה אחרונה: ${fmtTime(st.lastSampleTs)}")
                LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.sampleNow() }, enabled = !st.busy) { Text("דגום עכשיו") }
                    OutlinedButton(onClick = { vm.stop() }) { Text("עצור סריקה") }
                }
            } else {
                if (st.finished) {
                    Text("הסריקה הסתיימה – זה הדוח הסופי.", style = MaterialTheme.typography.titleMedium)
                }
                Text("כמה ימים לסרוק?")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 3, 5, 7).forEach { d ->
                        FilterChip(selected = days == d, onClick = { onDays(d) }, label = { Text("$d") })
                    }
                }
                Button(onClick = { vm.start(days) }, enabled = !st.busy) { Text("התחל סריקה") }
                Text(
                    "התחלה חדשה מוחקת נתונים קודמים.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            st.lastError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun SummaryCard(r: Report) {
    val hours = ((r.lastTs - r.firstTs) / 3_600_000L).coerceAtLeast(0)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("סיכום", style = MaterialTheme.typography.titleMedium)
            Text("צריכה מחושבת: ${"%.0f".format(Locale.US, r.totalMah)} mAh")
            Text("משך נתונים: $hours שעות · ${r.samples} דגימות")
            Text("ירידת סוללה בזמן שלא בטעינה: ${r.unpluggedDropPercent}%")
            if (r.resets > 0) Text("זוהו ${r.resets} איפוסים (טעינות) – החישוב מתחשב בהם.")
        }
    }
}

@Composable
private fun UsageRow(u: AppUsage, maxMah: Double, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                u.label,
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${"%.1f".format(Locale.US, u.mah)} mAh · ${"%.0f".format(Locale.US, u.percent)}%",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { (u.mah / maxMah).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun DetailDialog(u: AppUsage, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(u.label) },
        text = {
            Column {
                Text("סה\"כ: ${"%.1f".format(Locale.US, u.mah)} mAh (${"%.1f".format(Locale.US, u.percent)}%)")
                Spacer(Modifier.height(8.dp))
                u.perDay.forEach { (day, mah) ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(day, Modifier.weight(1f))
                        Text("${"%.1f".format(Locale.US, mah)} mAh")
                    }
                }
            }
        },
        confirmButton = {
            Row {
                if (u.pkg != null) {
                    TextButton(onClick = {
                        ctx.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${u.pkg}")),
                        )
                    }) { Text("הגדרות האפליקציה") }
                }
                TextButton(onClick = onDismiss) { Text("סגור") }
            }
        },
    )
}

private fun fmtTime(ts: Long): String =
    if (ts <= 0L) "—" else SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(ts))
