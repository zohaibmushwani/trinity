package com.trinity.sample.engine

import android.Manifest
import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.trinity.sample.MainActivity
import com.trinity.sample.R
import com.trinity.sample.TrinityApp
import com.trinity.sample.ui.components.timeLeftText
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Tells Android that a video is being saved, so that it lets the app go on in the background, and shows
 * how far it is. The work itself is done by [SaveCenter].
 */
class SaveService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val center get() = (application as TrinityApp).container.saveCenter
    private var watching: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Android wants this within seconds of every start, even when there is nothing left to do.
        runCatching { ServiceCompat.startForeground(this, WORKING_ID, working(center.state.value as? SaveState.Working), serviceType()) }
        if (intent?.action == ACTION_STOP) center.stop()
        if (watching == null) watching = scope.launch {
            // Android drops notifications that change many times a second.
            center.state.map { if (it is SaveState.Working) it.coarse() else it }.distinctUntilChanged().collect { state ->
                if (state is SaveState.Working) show(WORKING_ID, working(state)) else finish(state)
            }
        }
        return START_NOT_STICKY
    }

    private fun SaveState.Working.coarse() = copy(progress = (progress * 100).toInt() / 100f)

    private fun finish(state: SaveState?) {
        // On the save screen the user already sees the result.
        val isOpen = ActivityManager.RunningAppProcessInfo().also { ActivityManager.getMyMemoryState(it) }.importance ==
            ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
        if (state != null && !isOpen) show(RESULT_ID, result(state))
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** Android 15 and newer allow six hours a day without the app being open. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        center.fail(getString(R.string.save_time_limit))
        finish(center.state.value)
    }

    override fun onDestroy() = scope.cancel()

    private fun serviceType(): Int = when {
        Build.VERSION.SDK_INT >= 35 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
        Build.VERSION.SDK_INT >= 29 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        else -> 0
    }

    private fun builder(channel: String) = NotificationCompat.Builder(this, channel)
        .setSmallIcon(R.drawable.ic_save_notification).setColor(0xFFFFB93E.toInt()).setContentIntent(open())

    private fun working(state: SaveState.Working?): Notification {
        val percent = ((state?.progress ?: 0f) * 100).roundToInt()
        val left = timeLeftText(resources, state?.secondsLeft)
        return builder(CHANNEL_WORKING)
            .setContentTitle(getString(R.string.save_note_working, state?.title.orEmpty()))
            .setContentText(left)
            .setProgress(100, percent, percent == 0)
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(
                0, getString(R.string.save_note_stop),
                PendingIntent.getService(this, 1, Intent(this, SaveService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
            )
            .build()
    }

    private fun result(state: SaveState): Notification {
        val isSaved = state is SaveState.Done
        val words = (state as? SaveState.Failed)?.message ?: getString(R.string.save_note_open)
        return builder(CHANNEL_RESULT)
            .setContentTitle(getString(if (isSaved) R.string.save_note_saved else R.string.save_note_not_saved, state.title))
            .setContentText(words).setStyle(NotificationCompat.BigTextStyle().bigText(words))
            .setAutoCancel(true).build()
    }

    private fun open(): PendingIntent = PendingIntent.getActivity(
        this, 0,
        Intent(this, MainActivity::class.java).putExtra(EXTRA_OPEN_SAVE, true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun show(id: Int, notification: Notification) {
        // Refused notifications change nothing about the save.
        val isAllowed = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (isAllowed) NotificationManagerCompat.from(this).notify(id, notification)
    }

    companion object {
        const val EXTRA_OPEN_SAVE = "open_save"
        private const val ACTION_STOP = "com.trinity.sample.STOP_SAVING"
        private const val CHANNEL_WORKING = "saving"
        private const val CHANNEL_RESULT = "saved"
        private const val WORKING_ID = 41
        private const val RESULT_ID = 42

        /** Call when the app starts. */
        fun makeChannels(context: Context) = NotificationManagerCompat.from(context).createNotificationChannelsCompat(
            listOf(
                NotificationChannelCompat.Builder(CHANNEL_WORKING, NotificationManager.IMPORTANCE_LOW)
                    .setName(context.getString(R.string.save_channel_working)).build(),
                NotificationChannelCompat.Builder(CHANNEL_RESULT, NotificationManager.IMPORTANCE_DEFAULT)
                    .setName(context.getString(R.string.save_channel_result)).build()
            )
        )

        /** The result was seen, so its notification goes away. */
        fun clearResult(context: Context) = NotificationManagerCompat.from(context).cancel(RESULT_ID)
    }
}
