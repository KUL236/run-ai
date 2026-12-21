package com.runai.app.tracking

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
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
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.runai.app.MainActivity
import com.runai.app.R
import com.runai.app.ai.AiClient
import com.runai.app.data.RunRecord
import com.runai.app.data.Split
import com.runai.app.data.Storage
import com.runai.app.domain.Fmt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Foreground service: keeps recording GPS with the screen off and speaks every kilometre. */
class TrackingService : Service() {

    companion object {
        const val ACTION_START = "com.runai.app.START"
        const val ACTION_PAUSE = "com.runai.app.PAUSE"
        const val ACTION_RESUME = "com.runai.app.RESUME"
        const val ACTION_STOP = "com.runai.app.STOP"
        private const val CHANNEL_ID = "tracking"
        private const val NOTIF_ID = 101

        fun send(ctx: Context, action: String) {
            val i = Intent(ctx, TrackingService::class.java).setAction(action)
            try {
                if (action == ACTION_START) ContextCompat.startForegroundService(ctx, i) else ctx.startService(i)
            } catch (e: Exception) {
                // service not allowed to start from background; ignore
            }
        }
    }

    private lateinit var fused: FusedLocationProviderClient
    private lateinit var store: Storage
    private lateinit var announcer: Announcer
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val tracker = RunTracker()
    private var tickJob: Job? = null
    private var stopJob: Job? = null
    private var status = RunStatus.IDLE
    private var startWallTime = 0L
    private var prevSplitSec: Int? = null

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            if (status != RunStatus.RUNNING) return
            val now = SystemClock.elapsedRealtime()
            for (loc in result.locations) {
                tracker.onLocation(loc, now).forEach { onKm(it) }
            }
            publish()
        }
    }

    override fun onCreate() {
        super.onCreate()
        fused = LocationServices.getFusedLocationProviderClient(this)
        store = Storage(this)
        announcer = Announcer(this, store)
        val ch = NotificationChannel(CHANNEL_ID, "Run tracking", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startRun()
            ACTION_PAUSE -> pauseRun()
            ACTION_RESUME -> resumeRun()
            ACTION_STOP -> stopRun()
        }
        return START_NOT_STICKY
    }

    private fun hasLocationPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private fun startRun() {
        if (status != RunStatus.IDLE) return
        stopJob?.cancel()
        startForegroundCompat()
        if (!hasLocationPermission()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        tracker.start(SystemClock.elapsedRealtime())
        startWallTime = System.currentTimeMillis()
        prevSplitSec = null
        status = RunStatus.RUNNING
        requestUpdates()
        startTicker()
        if (store.announceKm) announcer.speak(Phrases.startHi, Phrases.startEn)
        publish()
    }

    private fun pauseRun() {
        if (status != RunStatus.RUNNING) return
        tracker.pause(SystemClock.elapsedRealtime())
        status = RunStatus.PAUSED
        fused.removeLocationUpdates(callback)
        if (store.announceKm) announcer.speak(Phrases.pauseHi, Phrases.pauseEn)
        updateNotification()
        publish()
    }

    private fun resumeRun() {
        if (status != RunStatus.PAUSED) return
        tracker.resume(SystemClock.elapsedRealtime())
        status = RunStatus.RUNNING
        requestUpdates()
        if (store.announceKm) announcer.speak(Phrases.resumeHi, Phrases.resumeEn)
        publish()
    }

    private fun stopRun() {
        if (status == RunStatus.IDLE) return
        val now = SystemClock.elapsedRealtime()
        tracker.pause(now)
        status = RunStatus.IDLE
        fused.removeLocationUpdates(callback)
        tickJob?.cancel()

        val dur = tracker.durationSec(now)
        val dist = tracker.distanceM
        var record: RunRecord? = null
        if (dist >= 50.0 && dur >= 20) {
            record = RunRecord(
                id = startWallTime, startTime = startWallTime, durationSec = dur, distanceM = dist,
                points = tracker.points.toList(), splits = tracker.splits.toList()
            )
            store.addRun(record)
        }
        TrackerState.ui.value = TrackerUi()
        TrackerState.finished.value = record

        if (store.announceKm) {
            if (record != null) {
                val pace = (dur / (dist / 1000.0)).toInt()
                announcer.speak(Phrases.finishHi(dist, dur, pace), Phrases.finishEn(dist, dur, pace))
            } else {
                announcer.speak(Phrases.shortHi, Phrases.shortEn)
            }
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        // keep the service alive a little so the closing announcement can finish
        stopJob = scope.launch {
            delay(15_000)
            stopSelf()
        }
    }

    private fun onKm(split: Split) {
        val total = tracker.durationSec(SystemClock.elapsedRealtime())
        val faster = prevSplitSec?.let { split.seconds < it }
        prevSplitSec = split.seconds
        if (!store.announceKm) return
        announcer.speak(
            Phrases.kmHi(split.km, split.seconds, total, faster),
            Phrases.kmEn(split.km, split.seconds, total, faster)
        )
        if (store.aiVoice && store.hasAnyKey()) requestAiLine(split, total)
    }

    /** Asks the AI for one short motivating line and speaks it after the standard announcement. */
    private fun requestAiLine(split: Split, total: Int) {
        scope.launch {
            val hindi = announcer.voiceIsHindi
            val lang = if (hindi) "Hindi written in Devanagari script" else "English"
            val dist = tracker.distanceM
            val avg = if (dist > 0) total / (dist / 1000.0) else 0.0
            val prompt = "A runner just finished kilometre ${split.km} in ${Fmt.pace(split.seconds.toDouble())} min/km. " +
                "Total time ${Fmt.duration(total)}, average pace ${Fmt.pace(avg)} min/km. " +
                "Say ONE short motivating coaching sentence in $lang, under 20 words. " +
                "No emojis, no quotes, no asterisks."
            val r = AiClient.chat(
                store, "You are an upbeat running coach speaking through the runner's earphones.",
                listOf("user" to prompt), maxTokens = 80, temperature = 0.8
            )
            val line = r.getOrNull()?.replace("*", "")?.replace("\"", "")?.replace("\n", " ")?.trim()
            if (!line.isNullOrBlank() && status != RunStatus.IDLE) {
                announcer.speakText(line.take(220), queue = true)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestUpdates() {
        val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(500L)
            .setWaitForAccurateLocation(false)
            .build()
        fused.requestLocationUpdates(req, callback, Looper.getMainLooper())
    }

    private fun startTicker() {
        tickJob?.cancel()
        tickJob = scope.launch {
            var n = 0
            while (isActive) {
                delay(1000)
                if (status == RunStatus.RUNNING) {
                    publish()
                    n++
                    if (n % 5 == 0) updateNotification()
                }
            }
        }
    }

    private fun publish() {
        val now = SystemClock.elapsedRealtime()
        val dur = tracker.durationSec(now)
        val dist = tracker.distanceM
        TrackerState.ui.value = TrackerUi(
            status = status,
            distanceM = dist,
            durationSec = dur,
            currentPace = tracker.currentPace(now),
            avgPace = if (dist >= 50.0) dur / (dist / 1000.0) else null,
            gpsAccuracy = tracker.lastAccuracy,
            route = tracker.pointsSnapshot(),
            splits = tracker.splits.toList()
        )
    }

    private fun startForegroundCompat() {
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        ServiceCompat.startForeground(this, NOTIF_ID, buildNotification("Getting GPS lock..."), type)
    }

    private fun updateNotification() {
        val dist = Fmt.km(tracker.distanceM)
        val dur = Fmt.duration(tracker.durationSec(SystemClock.elapsedRealtime()))
        val label = if (status == RunStatus.PAUSED) "Paused" else "Recording"
        getSystemService(NotificationManager::class.java)
            .notify(NOTIF_ID, buildNotification("$label: $dist km  |  $dur"))
    }

    private fun buildNotification(text: String): Notification {
        val pi = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("RunAI")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pi)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    override fun onDestroy() {
        try { fused.removeLocationUpdates(callback) } catch (e: Exception) { }
        announcer.shutdown()
        scope.cancel()
        super.onDestroy()
    }
}
