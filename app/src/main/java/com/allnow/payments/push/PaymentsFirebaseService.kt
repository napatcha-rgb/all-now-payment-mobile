package com.allnow.payments.push

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * FCM service — STUB.
 *
 * When the backend sends a data message like:
 *   { "type": "payment_update", "paymentId": "...", "status": "paid" }
 *
 * we should:
 *   1. Forward to the active ViewModel (via a shared Flow or LocalBroadcast)
 *   2. Or update DB / DataStore which the ViewModel observes
 *
 * For now we just log so the build is complete. Wire this once a Firebase
 * project + google-services.json are added.
 */
class PaymentsFirebaseService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        Log.d(TAG, "New FCM token: $token")
        // TODO: POST token to backend /v1/devices for the current user
    }

    override fun onMessageReceived(message: RemoteMessage) {
        Log.d(TAG, "FCM data: ${message.data}")
        // TODO: route payment_update events to ViewModel
    }

    companion object {
        private const val TAG = "PaymentsFCM"
    }
}
