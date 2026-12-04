package com.nafis.calories.ui.workout

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nafis.calories.domain.model.FinishResult
import com.nafis.calories.domain.model.GpsSignal
import com.nafis.calories.domain.model.WorkoutTracking
import com.nafis.calories.ui.platform.WorkoutPermissionState
import com.nafis.calories.ui.platform.rememberBatteryOptimizationState
import com.nafis.calories.ui.platform.rememberWorkoutPermissionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

@Composable
fun WorkoutScreen(viewModel: WorkoutViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    when (val screen = state.screen) {
        WorkoutScreenState.Overview -> WorkoutOverviewScreen(
            state = state,
            onSelect = viewModel::select,
            onOpenLive = viewModel::openLive,
            onOpenSession = viewModel::openSession,
            onRefreshSuggestions = viewModel::refreshSuggestions,
            onSelectSuggestionMinutes = viewModel::selectSuggestionMinutes,
            onStartSuggestion = viewModel::selectSuggestion
        )
        is WorkoutScreenState.Preparing -> {
            val usesGps = screen.type.tracking.usesGps
            val permission = rememberWorkoutPermissionState(needsGps = usesGps)
            val previewFlow: Flow<GpsSignal?> = remember(screen.type.key, permission.canUseGps) {
                if (usesGps && permission.canUseGps) viewModel.gpsPreview() else flowOf(null)
            }
            val gpsSignal by previewFlow.collectAsStateWithLifecycle(initialValue = null)
            WorkoutPrepareScreen(
                type = screen.type,
                permission = permission,
                gpsSignal = gpsSignal,
                batteryOptimization = rememberBatteryOptimizationState(),
                startBlockedReason = startBlockedReason(screen.type.tracking, permission, viewModel.hasStepSensor, state.hasWeight),
                onStart = viewModel::start,
                onBack = { viewModel.back() }
            )
        }
        WorkoutScreenState.Live -> WorkoutLiveScreen(
            workout = state.activeWorkout,
            isStopping = state.isStopping,
            onPause = viewModel::pause,
            onResume = viewModel::resume,
            onStop = viewModel::stop,
            onMinimize = { viewModel.back() }
        )
        is WorkoutScreenState.Summary -> WorkoutSummaryScreen(
            session = screen.session,
            type = state.typeOf(screen.session.workoutType),
            fromHistory = screen.fromHistory,
            onDone = { viewModel.back() },
            onDelete = { viewModel.delete(screen.session) }
        )
    }

    state.unsavedReason?.let { reason ->
        AlertDialog(
            onDismissRequest = viewModel::continueAfterTooShort,
            title = { Text("Sesi belum bisa disimpan") },
            text = { Text(reason) },
            confirmButton = { TextButton(onClick = viewModel::continueAfterTooShort) { Text("Lanjutkan") } },
            dismissButton = { TextButton(onClick = viewModel::discard) { Text("Buang sesi") } }
        )
    }

    state.autoEnded?.let { result ->
        AlertDialog(
            onDismissRequest = viewModel::acknowledgeAutoEnded,
            title = { Text("Sesi diakhiri otomatis") },
            text = { Text(autoEndedMessage(result)) },
            confirmButton = { TextButton(onClick = viewModel::acknowledgeAutoEnded) { Text("Mengerti") } }
        )
    }

    state.errorMessage?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissError,
            title = { Text("Sesi belum tersimpan") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissError) { Text("OK") } }
        )
    }
}

private fun startBlockedReason(
    tracking: WorkoutTracking,
    permission: WorkoutPermissionState,
    hasStepSensor: Boolean,
    hasWeight: Boolean
): String? {
    if (!hasWeight) return "Lengkapi berat badan di profil agar kalori yang terbakar bisa dihitung."
    val canCountSteps = hasStepSensor && permission.canCountSteps
    return when (tracking) {
        WorkoutTracking.TIMED -> null
        WorkoutTracking.STEPS_GPS -> when {
            canCountSteps || permission.canUseGps -> null
            hasStepSensor -> "Izinkan Aktivitas fisik (langkah) atau Lokasi akurat agar gerakanmu bisa terdeteksi."
            else -> "HP ini tidak punya sensor langkah. Izinkan Lokasi akurat agar gerakanmu bisa terdeteksi."
        }
        WorkoutTracking.STEPS -> when {
            canCountSteps -> null
            hasStepSensor -> "Izinkan Aktivitas fisik agar langkahmu bisa terdeteksi."
            else -> "HP ini tidak punya sensor langkah, jadi aktivitas ini tidak bisa diukur."
        }
        WorkoutTracking.GPS -> if (permission.canUseGps) null else "Izinkan Lokasi akurat agar gerakanmu bisa terdeteksi."
    }
}

private fun autoEndedMessage(result: FinishResult): String {
    val reason = "Tidak ada gerakan atau sesi dijeda lebih dari 2 jam (total 6 jam), atau sesi sudah berjalan 12 jam."
    return when (result) {
        is FinishResult.Saved ->
            "$reason Sesi ${result.session.workoutName} disimpan dengan perkiraan ${WorkoutFormat.kcal(result.session.activeKcal)} kkal."
        FinishResult.TooShort -> "$reason Waktu bergeraknya kurang dari 1 menit sehingga tidak disimpan."
        FinishResult.NoMovement -> "$reason Tidak ada gerakan yang terdeteksi sehingga tidak disimpan."
        is FinishResult.Failed -> "$reason ${result.message} Sesi belum dibuang dan akan dicoba disimpan lagi saat aplikasi dibuka."
    }
}