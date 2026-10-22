package com.kdvc.mobile.attendance

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.kdvc.mobile.MainActivity
import com.kdvc.mobile.R
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Keeps the teacher's beacon alive with the screen off or the app in background,
 * and shows the live count with a Stop action.
 */
@AndroidEntryPoint
class AttendanceService : Service() {

    @Inject lateinit var sessionManager: TeacherSessionManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            sessionManager.stopSession()
            stopSelf()
            return START_NOT_STICKY
        }
        createChannel()
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(topic = "", present = 0),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                } else {
                    0
                },
            )
        } catch (_: Exception) {
            // Missing permission (e.g. Bluetooth denied): the session still works while the app is open.
            stopSelf()
            return START_NOT_STICKY
        }
        scope.launch {
            combine(sessionManager.session, sessionManager.presentCount) { session, count -> session to count }
                .collect { (session, count) ->
                    if (session == null) {
                        stopSelf()
                    } else {
                        notificationManager().notify(
                            NOTIFICATION_ID,
                            buildNotification(session.classSession.topic, count),
                        )
                    }
                }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun buildNotification(topic: String, present: Int) =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_attendance)
            .setContentTitle(if (topic.isBlank()) "Chamada ativa" else "Chamada ativa · $topic")
            .setContentText("$present presente(s)")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .addAction(
                0,
                "Encerrar",
                PendingIntent.getService(
                    this,
                    1,
                    Intent(this, AttendanceService::class.java).setAction(ACTION_STOP),
                    PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .build()

    private fun notificationManager() = getSystemService(NotificationManager::class.java)

    private fun createChannel() {
        notificationManager().createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Chamada", NotificationManager.IMPORTANCE_LOW),
        )
    }

    companion object {
        private const val CHANNEL_ID = "attendance_session"
        private const val NOTIFICATION_ID = 42
        private const val ACTION_STOP = "com.kdvc.mobile.STOP_SESSION"

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, AttendanceService::class.java))
            } catch (_: Exception) {
                // Not allowed from background; the session still runs while the app is open.
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, AttendanceService::class.java))
        }
    }
}
