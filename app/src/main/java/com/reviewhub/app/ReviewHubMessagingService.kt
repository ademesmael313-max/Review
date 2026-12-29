package com.reviewhub.app

import android.content.Intent
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Push entry point. Each bad-review push carries the review id so the notification opens
 * that review directly instead of the app home screen.
 */
@AndroidEntryPoint
class ReviewHubMessagingService : FirebaseMessagingService() {

    @Inject
    lateinit var navigator: ReviewNavigator

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        // The app registers the token with the backend on next launch.
        getSharedPreferences("reviewhub_push", MODE_PRIVATE).edit().putString("token", token).apply()
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val reviewId = message.data["reviewId"] ?: return
        navigator.openReview(reviewId)

        val intent = Intent(this, MainActivity::class.java).apply {
            action = ACTION_OPEN_REVIEW
            putExtra(EXTRA_REVIEW_ID, reviewId)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
    }

    companion object {
        const val ACTION_OPEN_REVIEW = "com.reviewhub.app.OPEN_REVIEW"
        const val EXTRA_REVIEW_ID = "reviewId"
    }
}
