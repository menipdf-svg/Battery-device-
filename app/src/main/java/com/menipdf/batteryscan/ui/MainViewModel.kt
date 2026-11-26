package com.menipdf.batteryscan.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.menipdf.batteryscan.core.Analyzer
import com.menipdf.batteryscan.core.DumpsysReader
import com.menipdf.batteryscan.core.Prefs
import com.menipdf.batteryscan.core.ReadResult
import com.menipdf.batteryscan.core.Report
import com.menipdf.batteryscan.core.Sampler
import com.menipdf.batteryscan.data.AppDb
import com.menipdf.batteryscan.work.Scheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiState(
    /** null = בודק, true = ההרשאות תקינות, false = צריך הגדרת ADB */
    val ready: Boolean? = null,
    val diag: String = "",
    val scanning: Boolean = false,
    val finished: Boolean = false,
    val startTs: Long = 0L,
    val targetDays: Int = 3,
    val lastSampleTs: Long = 0L,
    val lastError: String? = null,
    val report: Report? = null,
    val busy: Boolean = false,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val appCtx = app.applicationContext
    private val prefs = Prefs(appCtx)
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            val probe = withContext(Dispatchers.IO) { DumpsysReader.read() }
            val report = withContext(Dispatchers.IO) { Analyzer.build(appCtx) }
            _state.update {
                it.copy(
                    ready = probe is ReadResult.Ok,
                    diag = if (probe is ReadResult.Fail) probe.message + "\n\n" + probe.rawHead else "",
                    scanning = prefs.scanning,
                    finished = prefs.finished,
                    startTs = prefs.startTs,
                    targetDays = prefs.targetDays,
                    lastSampleTs = prefs.lastSampleTs,
                    lastError = prefs.lastError,
                    report = report,
                    busy = false,
                )
            }
        }
    }

    fun start(days: Int) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            withContext(Dispatchers.IO) {
                AppDb.get(appCtx).dao().clearAll()
                Sampler.sample(appCtx)
                Scheduler.start(appCtx, days)
            }
            refresh()
        }
    }

    fun sampleNow() {
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            withContext(Dispatchers.IO) { Sampler.sample(appCtx) }
            refresh()
        }
    }

    fun stop() {
        Scheduler.stop(appCtx)
        refresh()
    }

    fun resetData() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                Scheduler.stop(appCtx)
                AppDb.get(appCtx).dao().clearAll()
                prefs.finished = false
                prefs.lastSampleTs = 0L
                prefs.lastError = null
            }
            refresh()
        }
    }
}
