package com.reviewhub.benchmark

import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import org.junit.Rule
import org.junit.Test

/** Cold start and inbox scroll measurements used for release verification. */
class BaselineProfileScenarios {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun coldStartup() = benchmarkRule.measureRepeated(
        packageName = "com.reviewhub.app",
        metrics = listOf(StartupTimingMetric()),
        iterations = 10,
        startupMode = StartupMode.COLD,
        setupBlock = {
            pressHome()
            killProcess()
        },
    ) {
        startActivityAndWait()
    }

    @Test
    fun inboxScroll() = benchmarkRule.measureRepeated(
        packageName = "com.reviewhub.app",
        metrics = listOf(FrameTimingMetric(), StartupTimingMetric()),
        iterations = 10,
        startupMode = StartupMode.WARM,
    ) {
        startActivityAndWait()
        // The inbox list is the only scrollable surface on the home screen.
        device.findObject(By.scrollable(true))?.let { list ->
            list.scroll(Direction.DOWN, 0.8f)
            list.scroll(Direction.UP, 0.8f)
        }
    }
}
