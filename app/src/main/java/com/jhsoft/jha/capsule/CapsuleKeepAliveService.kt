package com.jhsoft.jha.capsule

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.jhsoft.jha.R
import com.jhsoft.jha.settings.FeatureFlags
import com.jhsoft.jha.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Keeps the process (and with it the accessibility-hosted floating capsule)
 * alive while the capsule mode is Always. The capsule itself is drawn by the
 * accessibility service; this service only holds the process against ordinary
 * background kills. Force-stop still wins — Android disables the app until
 * the user reopens it, and no service can (or should) bypass that.
 * Stops itself as soon as the mode leaves Always (or JHA is fully quit/paused
 * via those flows' own mode handling, reflected in capsuleModeChanges).
 */
class CapsuleKeepAliveService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), type)
        scope.launch {
            FeatureFlags.get(this@CapsuleKeepAliveService).capsuleModeChanges().collect { mode ->
                if (mode != CapsuleMode.Always) stopSelf()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this, 7931,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Junior floating assistant")
            .setContentText("Tap to open JHA · hide it from the floating icon")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Junior floating assistant", NotificationManager.IMPORTANCE_LOW),
            )
        }
    }

    companion object {
        private const val CHANNEL = "capsule_keepalive"
        private const val NOTIFICATION_ID = 7930

        /** Starts the keep-alive only in Always mode; failures (background-start limits) are silent. */
        fun startIfAlways(context: Context) {
            runCatching {
                val flags = FeatureFlags.get(context)
                if (flags.quitRequested() || flags.capsuleMode() != CapsuleMode.Always) return
                context.startForegroundService(Intent(context, CapsuleKeepAliveService::class.java))
            }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, CapsuleKeepAliveService::class.java)) }
        }
    }
}
