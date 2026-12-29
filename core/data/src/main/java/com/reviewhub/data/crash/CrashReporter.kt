package com.reviewhub.data.crash

/**
 * Crash and non-fatal reporting. The Firebase implementation is only active when a
 * Firebase project is configured; the no-op keeps debug builds free of network calls.
 */
interface CrashReporter {
    fun initialize()
    fun record(throwable: Throwable, context: Map<String, String> = emptyMap())
    fun log(message: String)
    fun setUserId(userId: String?)
}

class NoOpCrashReporter : CrashReporter {
    override fun initialize() = Unit
    override fun record(throwable: Throwable, context: Map<String, String>) = Unit
    override fun log(message: String) = Unit
    override fun setUserId(userId: String?) = Unit
}

/** Crashlytics-backed reporter; enabled only when the Firebase app is configured. */
class FirebaseCrashReporter : CrashReporter {

    override fun initialize() = Unit

    override fun record(throwable: Throwable, context: Map<String, String>) {
        runCatching {
            val crashlytics = com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance()
            context.forEach { (key, value) -> crashlytics.setCustomKey(key, value) }
            crashlytics.recordException(throwable)
        }
    }

    override fun log(message: String) {
        runCatching { com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().log(message) }
    }

    override fun setUserId(userId: String?) {
        // Crashlytics takes a non-null id; an empty string clears the association.
        runCatching {
            com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().setUserId(userId.orEmpty())
        }
    }
}
