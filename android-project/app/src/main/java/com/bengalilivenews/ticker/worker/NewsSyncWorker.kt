package com.bengalilivenews.ticker.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.bengalilivenews.ticker.BengaliTickerApp
import com.bengalilivenews.ticker.service.FloatingNewsService
import com.bengalilivenews.ticker.service.ServiceStateHolder
import com.bengalilivenews.ticker.util.PermissionHelper

class NewsSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? BengaliTickerApp ?: return Result.failure()
        return try {
            val settings = app.settingsRepository.getSettings()
            val result = app.newsRepository.refreshNews(settings.enabledSourceIds)
            val weather = app.weatherRepository.refreshWeatherIfNeeded(settings.manualCityName)

            ServiceStateHolder.update {
                it.copy(
                    articles = result.articles,
                    feedSummaries = result.summaries,
                    lastRefreshMillis = result.fetchedAtMillis,
                    weather = weather
                )
            }

            if (settings.tickerWasRunning &&
                !settings.userStoppedTicker &&
                settings.floatOverOtherApps &&
                PermissionHelper.canDrawOverlays(applicationContext)
            ) {
                try {
                    FloatingNewsService.sendAction(
                        applicationContext,
                        FloatingNewsService.ACTION_SYNC_FROM_CACHE
                    )
                } catch (_: Exception) {}
            }

            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
