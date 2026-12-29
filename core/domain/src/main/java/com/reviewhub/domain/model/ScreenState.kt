package com.reviewhub.domain.model

/**
 * Data-set switches used by the demo repository so every screen can be inspected in its
 * loading, empty, error, and offline states without a live backend.
 */
enum class DemoScenario {
    NORMAL,
    LOADING,
    EMPTY,
    ERROR,
    OFFLINE,
}

/** Coarse screen state shared by every data-driven screen. */
enum class ScreenState {
    LOADING,
    CONTENT,
    EMPTY,
    ERROR,
    OFFLINE,
}

/** Whether the device currently has connectivity, as reported to the demo repository. */
enum class ConnectionState {
    ONLINE,
    OFFLINE,
}

enum class RefreshResult {
    SUCCESS,
    FAILED,
    OFFLINE,
}

fun resolveScreenState(scenario: DemoScenario, hasContent: Boolean): ScreenState = when (scenario) {
    DemoScenario.LOADING -> ScreenState.LOADING
    DemoScenario.ERROR -> ScreenState.ERROR
    DemoScenario.OFFLINE -> ScreenState.OFFLINE
    DemoScenario.EMPTY -> ScreenState.EMPTY
    DemoScenario.NORMAL -> if (hasContent) ScreenState.CONTENT else ScreenState.EMPTY
}
