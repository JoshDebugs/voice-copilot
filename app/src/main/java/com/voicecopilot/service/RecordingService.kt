package com.voicecopilot.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.voicecopilot.MainActivity
import com.voicecopilot.R
import com.voicecopilot.conversation.TranscriptionController
import com.voicecopilot.core.audio.AudioRecorder
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import javax.inject.Inject

/**
 * Foreground service that keeps audio capture alive while the app is backgrounded
 * and gives the user a persistent, honest "recording in progress" notification.
 *
 * On Android 14+ a foreground service must declare the `microphone` type (see the
 * manifest) to legally hold the mic in the background — this is the sanctioned
 * path, not a workaround. The service deliberately owns no audio logic itself; it
 * drives the shared [AudioRecorder] singleton so the UI observes the same state.
 */
@AndroidEntryPoint
class RecordingService : Service() {

    @Inject
    lateinit var audioRecorder: AudioRecorder

    @Inject
    lateinit var transcriptionController: TranscriptionController

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startRecording()
            ACTION_STOP -> stopRecording()
        }
        // If the system kills us we do NOT silently resume recording — that would
        // be surprising and privacy-hostile. The user must start it explicitly.
        return START_NOT_STICKY
    }

    @SuppressLint("MissingPermission") // RECORD_AUDIO is verified immediately below
    private fun startRecording() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            // Permission was revoked between the UI gate and now. Promoting to a
            // microphone foreground service here would throw SecurityException on
            // Android 14+, so bail out cleanly instead of crashing.
            Log.w(TAG, "RECORD_AUDIO not granted; refusing to start recording")
            stopSelf()
            return
        }
        try {
            startForegroundCompat()
        } catch (e: Exception) {
            // e.g. SecurityException or ForegroundServiceStartNotAllowedException.
            Log.e(TAG, "startForeground failed, aborting: ${e.message}")
            stopSelf()
            return
        }
        val outputFile = File(recordingsDir(), "rec_${System.currentTimeMillis()}.wav")
        audioRecorder.start(outputFile)
        transcriptionController.start()
    }

    private fun stopRecording() {
        audioRecorder.stop()
        transcriptionController.stop()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startForegroundCompat() {
        createChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setContentTitle(getString(R.string.recording_notification_title))
        .setContentText(getString(R.string.recording_notification_text))
        .setSmallIcon(android.R.drawable.ic_btn_speak_now)
        .setOngoing(true)
        .setContentIntent(contentIntent())
        .addAction(
            android.R.drawable.ic_menu_close_clear_cancel,
            getString(R.string.recording_notification_stop),
            stopIntent(),
        )
        .build()

    private fun contentIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(this, 0, intent, pendingFlags())
    }

    private fun stopIntent(): PendingIntent {
        val intent = Intent(this, RecordingService::class.java).setAction(ACTION_STOP)
        return PendingIntent.getService(this, 1, intent, pendingFlags())
    }

    private fun pendingFlags() =
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.recording_channel_name),
            NotificationManager.IMPORTANCE_LOW, // silent: no sound for an ongoing meter
        ).apply {
            description = getString(R.string.recording_channel_description)
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun recordingsDir(): File =
        File(getExternalFilesDir(null), "recordings").apply { mkdirs() }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.voicecopilot.action.START"
        const val ACTION_STOP = "com.voicecopilot.action.STOP"

        private const val CHANNEL_ID = "recording"
        private const val NOTIFICATION_ID = 1001
        private const val TAG = "RecordingService"

        fun start(context: Context) {
            val intent = Intent(context, RecordingService::class.java).setAction(ACTION_START)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, RecordingService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }
    }
}
