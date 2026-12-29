package com.reviewhub.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import org.junit.Rule
import org.junit.Test

/**
 * Generates the Baseline Profile for the release build. The output is written next to the
 * app sources as `baseline-prof.txt`; copy it over `app/src/main/baseline-prof.txt` and
 * commit the result. See `docs/RELEASE_CHECKLIST.md`.
 */
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(
        packageName = "com.reviewhub.app",
        profileName = "baseline-prof.txt",
        includeInStartupProfile = true,
    )
}
