package pw.grib.skataxi

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SkaFirebaseService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        CoroutineScope(Dispatchers.IO).launch {
            val prefs = PrefsStore(applicationContext).prefsFlow.first()
            if (prefs.deviceToken.isNotBlank()) {
                ApiClient().registerFcmToken(
                    fcmToken = token,
                    deviceToken = prefs.deviceToken,
                    employeeId = prefs.employeeId
                )
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.data["title"] ?: message.notification?.title ?: return
        val body = message.data["body"] ?: message.notification?.body ?: ""
        val notifId = (System.currentTimeMillis() % 100000).toInt()
        NotificationHelper(applicationContext).showRideNotification(notifId, title, body)
    }
}
