package com.nafis.calories.ui.scan

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nafis.calories.ui.components.PrimaryButton
import com.nafis.calories.ui.components.SecondaryButton
import com.nafis.calories.ui.platform.CameraPermissionState
import com.nafis.calories.ui.platform.LightSystemBarIconsEffect
import com.nafis.calories.ui.theme.Spacing
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

@Composable
fun ScanFlow(
    state: ScanUiState,
    viewModel: ScanViewModel,
    cameraPermission: CameraPermissionState,
    contentPadding: PaddingValues
) {
    if (state.isImmersive) LightSystemBarIconsEffect()
    AnimatedContent(
        targetState = state,
        contentKey = { it::class },
        transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) }
    ) { target ->
        Box(modifier = if (target.isImmersive) Modifier.fillMaxSize() else Modifier.padding(contentPadding)) {
            ScanFlowContent(state = target, viewModel = viewModel, cameraPermission = cameraPermission)
        }
    }
}

val ScanUiState.isImmersive: Boolean
    get() = this is ScanUiState.Scanner || this is ScanUiState.Loading

@Composable
private fun ScanFlowContent(
    state: ScanUiState,
    viewModel: ScanViewModel,
    cameraPermission: CameraPermissionState
) {
    val dailyTargets by viewModel.dailyTargets.collectAsState()
    when (state) {
        ScanUiState.Home -> Unit
        ScanUiState.Scanner -> MultiModeScannerScreen(
            permission = cameraPermission,
            onImageReady = viewModel::scanFood,
            onBack = viewModel::resetState
        )
        is ScanUiState.Loading -> AnalyzingScreen(
            capturedImage = state.capturedImage,
            onCancel = viewModel::resetState
        )
        is ScanUiState.Success -> ResultScreen(
            scanResult = state.scanResult,
            capturedImage = state.capturedImage,
            onScanAgain = viewModel::resetState,
            primaryActionText = if (state.fromHistory) "Tutup" else "Simpan ke Catatan",
            onPortionChanged = { viewModel.updateConsumedPortion(state.scanResult.scanId, it) },
            onCorrect = viewModel::startCorrection.takeUnless { state.scanResult.analysisState.isOffline },
            sugarLimitG = dailyTargets.sugarLimitG
        )
        is ScanUiState.Warning -> ResultScreen(
            scanResult = state.scanResult,
            capturedImage = state.capturedImage,
            onScanAgain = viewModel::resetState,
            onPortionChanged = { viewModel.updateConsumedPortion(state.scanResult.scanId, it) },
            onCorrect = viewModel::startCorrection,
            sugarLimitG = dailyTargets.sugarLimitG
        )
        is ScanUiState.NutritionUnavailable -> NutritionUnavailableScreen(
            scanResult = state.scanResult,
            capturedImage = state.capturedImage,
            message = state.message,
            canRetry = state.canRetry,
            onRetry = viewModel::retryScan,
            onScanAgain = viewModel::resetState,
            onCorrect = viewModel::startCorrection
        )
        is ScanUiState.Editing -> CorrectionScreen(
            original = state.original,
            isSubmitting = state.isSubmitting,
            errorMessage = state.errorMessage,
            estimateKcal = state.estimateKcal,
            isEstimating = state.isEstimating,
            estimateUnavailable = state.estimateUnavailable,
            onCorrectionChanged = viewModel::previewCorrection,
            onSubmit = viewModel::submitCorrection,
            onCancel = viewModel::cancelCorrection
        )
        is ScanUiState.OfflineConfirmation -> OfflineConfirmationScreen(
            capturedImage = state.capturedImage,
            candidates = state.candidates,
            onConfirm = viewModel::confirmOfflineCandidate,
            onNoneMatch = viewModel::rejectOfflineCandidates
        )
        is ScanUiState.OfflineUnrecognized -> OfflineUnrecognizedScreen(
            capturedImage = state.capturedImage,
            supportedFoods = state.supportedFoods,
            onAnalyzeLater = viewModel::analyzeWhenOnline,
            onRetry = viewModel::retryScan,
            onDiscard = viewModel::resetState
        )
        is ScanUiState.Error -> ErrorContent(
            message = state.message,
            canRetry = state.canRetry,
            retryAfterSeconds = state.retryAfterSeconds,
            onRetry = viewModel::retryScan,
            onBackHome = viewModel::resetState
        )
    }
}

@Composable
private fun ErrorContent(
    message: String,
    canRetry: Boolean,
    retryAfterSeconds: Int?,
    onRetry: () -> Unit,
    onBackHome: () -> Unit
) {
    var secondsUntilRetry by remember(retryAfterSeconds) { mutableIntStateOf(retryAfterSeconds ?: 0) }
    LaunchedEffect(retryAfterSeconds) {
        while (secondsUntilRetry > 0) {
            delay(1.seconds)
            secondsUntilRetry--
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Spacing.screenHorizontal),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Analisis belum berhasil",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(32.dp))
        if (canRetry) {
            PrimaryButton(
                text = if (secondsUntilRetry > 0) "Coba Lagi ($secondsUntilRetry)" else "Coba Lagi",
                onClick = onRetry,
                icon = Icons.Filled.Refresh,
                enabled = secondsUntilRetry == 0
            )
            Spacer(modifier = Modifier.height(12.dp))
            SecondaryButton(text = "Kembali ke Beranda", onClick = onBackHome)
        } else {
            PrimaryButton(text = "Kembali ke Beranda", onClick = onBackHome)
        }
    }
}