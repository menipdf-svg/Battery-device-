package com.menipdf.batteryscan.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.menipdf.batteryscan.core.Prefs
import com.menipdf.batteryscan.core.Sampler
import java.util.concurrent.TimeUnit

class SampleWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val prefs = Prefs(applicationContext)
        if (!prefs.scanning) return Result.success()
        Sampler.sample(applicationContext)
        val end = prefs.startTs + prefs.targetDays * 86_400_000L
        if (System.currentTimeMillis() >= end) {
            Scheduler.stop(applicationContext)
            prefs.finished = true
        }
        return Result.success()
    }
}

object Scheduler {
    private const val NAME = "battery_sampling"

    fun start(ctx: Context, days: Int) {
        val prefs = Prefs(ctx)
        prefs.scanning = true
        prefs.finished = false
        prefs.startTs = System.currentTimeMillis()
        prefs.targetDays = days
        val req = PeriodicWorkRequestBuilder<SampleWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(ctx)
            .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    fun stop(ctx: Context) {
        WorkManager.getInstance(ctx).cancelUniqueWork(NAME)
        Prefs(ctx).scanning = false
    }
}
