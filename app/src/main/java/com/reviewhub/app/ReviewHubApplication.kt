package com.reviewhub.app

import android.app.Application
import com.reviewhub.data.crash.CrashReporter
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class ReviewHubApplication : Application() {

    @Inject
    lateinit var crashReporter: CrashReporter

    override fun onCreate() {
        super.onCreate()
        crashReporter.initialize()
        crashReporter.log("ReviewHub started")
    }
}
