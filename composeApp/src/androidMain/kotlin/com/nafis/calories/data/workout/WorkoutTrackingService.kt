package com.nafis.calories.data.workout

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import co.touchlab.kermit.Logger
import com.nafis.calories.domain.model.ActiveWorkout
import com.nafis.calories.domain.model.TrackerState
import com.nafis.calories.domain.model.WorkoutStatus
import com.nafis.calories.domain.repository.WorkoutTracker
import com.nafis.calories.shared.R
import com.nafis.calories.ui.workout.WorkoutFormat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds

private enum class MovementPhase { MOVING, STILL, MANUAL }

class WorkoutTrackingService : Service(), KoinComponent {

    private val tracker: WorkoutTracker by inject()
    private val log = Logger.withTag("WorkoutService")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observeJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> tracker.pause()
            ACTION_RESUME -> tracker.resume()
        }
        if (!enterForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (observeJob == null) {
            observeJob = scope.launch {
                launch { vibrateOnMovementChanges() }
                observeTracker()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun enterForeground(): Boolean {
        val types = foregroundServiceTypes(this) ?: return false
        createChannel()
        val workout = (tracker.state.value as? TrackerState.Active)?.workout
        return try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(workout), types)
            true
        } catch (e: RuntimeException) {
            log.w(e) { "Could not enter foreground" }
            false
        }
    }

    private suspend fun observeTracker() {
        var hasBeenActive = false
        tracker.state
            .distinctUntilChangedBy { it.notificationKey() }
            .collectLatest { state ->
                when (state) {
                    is TrackerState.Active -> {
                        hasBeenActive = true
                        notify(buildNotification(state.workout))
                    }
                    TrackerState.Idle -> {
                        if (!hasBeenActive) delay(IDLE_GRACE)
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                }
            }
    }

    private suspend fun vibrateOnMovementChanges() {
        var previous: MovementPhase? = null
        tracker.state.collect { state ->
            val phase = (state as? TrackerState.Active)?.workout?.let(::movementPhase)
            val before = previous
            previous = phase
            when {
                before == MovementPhase.STILL && phase == MovementPhase.MOVING -> vibrate(MOVING_PATTERN)
                before == MovementPhase.MOVING && phase == MovementPhase.STILL -> vibrate(STOPPED_PATTERN)
            }
        }
    }

    private fun movementPhase(workout: ActiveWorkout): MovementPhase = when (workout.status) {
        WorkoutStatus.RUNNING -> MovementPhase.MOVING
        WorkoutStatus.AUTO_PAUSED -> MovementPhase.STILL
        WorkoutStatus.PAUSED -> MovementPhase.MANUAL
    }

    private fun vibrate(pattern: LongArray) {
        val vibrator = getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return
        if (!vibrator.hasVibrator()) return
        vibrator.vibrate(VibrationEffect.createWaveform(pattern, NO_REPEAT))
    }

    @SuppressLint("MissingPermission")
    private fun notify(notification: Notification) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
    }

    private fun createChannel() {
        val channel = NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
            .setName("Sesi olahraga")
            .setDescription("Menampilkan sesi olahraga yang sedang berjalan")
            .setShowBadge(false)
            .build()
        NotificationManagerCompat.from(this).createNotificationChannel(channel)
    }

    private fun buildNotification(workout: ActiveWorkout?): Notification {
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_workout_notification)
            .setContentTitle(workout?.type?.name ?: "Sesi olahraga")
            .setContentText(workout?.let(::summary) ?: "Menyiapkan sesi…")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        launchAppIntent()?.let(builder::setContentIntent)
        if (workout == null) return builder.build()

        builder.setContentTitle("${workout.type.name} · ${WorkoutFormat.status(workout)}")
        if (workout.isTimerRunning) {
            builder
                .setUsesChronometer(true)
                .setShowWhen(true)
                .setWhen(System.currentTimeMillis() - workout.durationS * MS_PER_SECOND)
        } else {
            builder
                .setShowWhen(false)
                .setSubText(WorkoutFormat.clock(workout.durationS))
        }
        return if (workout.status == WorkoutStatus.PAUSED) {
            builder.addAction(0, "Lanjutkan", serviceIntent(ACTION_RESUME)).build()
        } else {
            builder.addAction(0, "Jeda", serviceIntent(ACTION_PAUSE)).build()
        }
    }

    private fun summary(workout: ActiveWorkout): String = buildList {
        workout.steps?.let { add("$it langkah") }
        workout.distanceM?.let { add("${(it / 10).roundToInt() / 100.0} km") }
        add("${workout.activeKcal.roundToInt()} kcal")
    }.joinToString(" · ")

    private fun serviceIntent(action: String): PendingIntent = PendingIntent.getService(
        this,
        action.hashCode(),
        Intent(this, WorkoutTrackingService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun launchAppIntent(): PendingIntent? {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            ?: return null
        return PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun TrackerState.notificationKey(): Any = when (this) {
        TrackerState.Idle -> this
        is TrackerState.Active -> listOf(
            workout.clientId,
            workout.status,
            workout.isTimerRunning,
            workout.steps?.div(STEP_BUCKET),
            workout.distanceM?.div(DISTANCE_BUCKET_M)?.toInt(),
            workout.activeKcal.toInt()
        )
    }

    companion object {
        private const val CHANNEL_ID = "workout_session"
        private const val NOTIFICATION_ID = 4201
        private const val ACTION_PAUSE = "com.nafis.calories.workout.PAUSE"
        private const val ACTION_RESUME = "com.nafis.calories.workout.RESUME"
        private const val MS_PER_SECOND = 1000L
        private const val STEP_BUCKET = 10L
        private const val DISTANCE_BUCKET_M = 10.0
        private val IDLE_GRACE = 5.seconds
        private const val NO_REPEAT = -1
        private val MOVING_PATTERN = longArrayOf(0, 70)
        private val STOPPED_PATTERN = longArrayOf(0, 60, 90, 60)

        fun foregroundServiceTypes(context: Context): Int? {
            fun granted(permission: String) =
                ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
            val location = if (granted(Manifest.permission.ACCESS_FINE_LOCATION) || granted(Manifest.permission.ACCESS_COARSE_LOCATION)) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            } else {
                0
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return location
            val health = if (granted(Manifest.permission.ACTIVITY_RECOGNITION)) ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH else 0
            return (location or health).takeIf { it != 0 }
        }
    }
}