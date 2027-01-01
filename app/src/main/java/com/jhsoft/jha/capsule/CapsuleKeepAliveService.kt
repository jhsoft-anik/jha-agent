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
import android.util.Log
import androidx.core.app.ServiceCompat
import com.jhsoft.jha.R
import com.jhsoft.jha.ui.MainActivity

/**
 * Optional foreground keep-alive for the floating capsule: while it runs,
 * the process hosting the overlay is much harder for the system/OEM to kill
 * (e.g. when the app is swiped out of Recents), so the robot stays on screen.
 * Started only while the capsule mode is not Off and JHA is not quit/paused;
 * a persistent low-importance notification is the visible price of that.
 */
class CapsuleKeepAliveService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        noteStopped()
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.widget_name))
            .setContentText("Junior floating robot is on")
            .setContentIntent(
                PendingIntent.getActivity(
                    this, 7931,
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        return START_STICKY
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Junior floating robot", NotificationManager.IMPORTANCE_LOW),
            )
        }
    }

    companion object {
        private const val CHANNEL = "capsule_keepalive"
        private const val NOTIFICATION_ID = 7918
        private const val TAG = "CapsuleKeepAlive"

        @Volatile private var running = false

        /** 只在胶囊没关、没有完全退出、没有暂停时把进程撑住;否则不启,已经在跑就停掉。 */
        fun startIfAlways(context: Context) {
            val flags = com.jhsoft.jha.settings.FeatureFlags.get(context)
            val paused = com.jhsoft.jha.settings.MikaPause.get(context).paused()
            if (flags.capsuleMode() == CapsuleMode.Off || flags.quitRequested() || paused) {
                if (running) stop(context)
                return
            }
            start(context)
        }

        fun start(context: Context) {
            if (running) return
            runCatching {
                context.startForegroundService(Intent(context, CapsuleKeepAliveService::class.java))
                running = true
            }.onFailure { Log.w(TAG, "could not start keep-alive service", it) }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, CapsuleKeepAliveService::class.java)) }
            running = false
        }

        internal fun noteStopped() {
            running = false
        }
    }
}
