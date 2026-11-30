package com.nafis.calories.ui.scan

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.NoPhotography
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.nafis.calories.ui.permission.CameraNotice
import com.nafis.calories.ui.permission.CameraPermissionContent
import com.nafis.calories.ui.platform.CameraController
import com.nafis.calories.ui.platform.CameraPermissionState
import com.nafis.calories.ui.platform.CameraPreview
import com.nafis.calories.ui.platform.CameraState
import com.nafis.calories.ui.platform.rememberCameraController
import com.nafis.calories.ui.platform.rememberGalleryPicker
import com.nafis.calories.ui.theme.CameraColors
import com.nafis.calories.ui.theme.CaloriesTheme
import com.nafis.calories.ui.theme.Spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil

private const val AUTO_SCAN_DURATION_MS = 3_000
private const val AUTO_SCAN_SECONDS = AUTO_SCAN_DURATION_MS / 1_000
private const val TIP_ROTATION_MS = 4_000L
private const val CAPTURE_FAILED_MESSAGE = "Foto belum berhasil diambil. Coba lagi."
private const val GALLERY_FAILED_MESSAGE = "Foto dari galeri tidak bisa dibaca. Coba pilih foto lain."

private val ScanTips = listOf(
    "Foto dari atas agar seluruh makanan terlihat",
    "Pastikan seluruh piring masuk ke dalam bingkai",
    "Satu porsi per foto agar hasil lebih akurat",
    "Ketuk layar untuk fokus, cubit untuk zoom"
)

@Composable
fun MultiModeScannerScreen(
    permission: CameraPermissionState,
    onImageReady: (ByteArray) -> Unit,
    onBack: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun showMessage(message: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }
    val openGallery = rememberGalleryPicker(
        onImagePicked = onImageReady,
        onFailure = { showMessage(GALLERY_FAILED_MESSAGE) }
    )

    CaloriesTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CameraColors.Background)
        ) {
            if (permission.isGranted) {
                CameraScanner(
                    onImageReady = onImageReady,
                    onOpenGallery = openGallery,
                    onCaptureFailed = { showMessage(CAPTURE_FAILED_MESSAGE) },
                    onBack = onBack
                )
            } else {
                CameraPermissionContent(
                    permanentlyDenied = permission.isPermanentlyDenied,
                    onRequest = permission::request,
                    onPickGallery = openGallery,
                    onClose = onBack
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp)
            )
        }
    }
}

@Composable
private fun CameraScanner(
    onImageReady: (ByteArray) -> Unit,
    onOpenGallery: () -> Unit,
    onCaptureFailed: () -> Unit,
    onBack: () -> Unit
) {
    val camera = rememberCameraController()
    val cameraState by camera.state.collectAsState()

    if (cameraState.isUnavailable) {
        CameraNotice(
            icon = Icons.Outlined.NoPhotography,
            title = "Kamera tidak tersedia",
            message = "Kamera sedang dipakai aplikasi lain atau tidak bisa dibuka. Anda tetap bisa memakai foto dari galeri.",
            primaryLabel = "Pilih dari Galeri",
            onPrimary = onOpenGallery,
            secondaryLabel = "Kembali",
            onSecondary = onBack,
            onClose = onBack
        )
        return
    }

    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var mode by rememberSaveable { mutableStateOf(ScanMode.AUTO) }
    var isScanning by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var focusTrigger by remember { mutableIntStateOf(0) }
    val scanProgress = remember { Animatable(0f) }
    val flashAlpha = remember { Animatable(0f) }

    fun capture() {
        if (isCapturing) return
        isCapturing = true
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        scope.launch {
            launch {
                flashAlpha.snapTo(0.8f)
                flashAlpha.animateTo(0f, tween(durationMillis = 350))
            }
            val image = camera.capture()
            isCapturing = false
            if (image != null) onImageReady(image) else onCaptureFailed()
        }
    }

    LaunchedEffect(isScanning) {
        scanProgress.snapTo(0f)
        if (!isScanning) return@LaunchedEffect
        scanProgress.animateTo(1f, tween(durationMillis = AUTO_SCAN_DURATION_MS, easing = LinearEasing))
        capture()
        isScanning = false
    }

    LifecycleResumeEffect(Unit) {
        onPauseOrDispose { isScanning = false }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        CameraPreview(controller = camera, modifier = Modifier.fillMaxSize())
        Box(
            modifier = Modifier
                .fillMaxSize()
                .cameraGestures(camera) { point ->
                    focusPoint = point
                    focusTrigger++
                }
        )

        focusPoint?.let { FocusIndicator(point = it, trigger = focusTrigger) }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .verticalScrim(top = true)
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(340.dp)
                .verticalScrim(top = false)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = flashAlpha.value }
                .background(CameraColors.Content)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            ScannerTopBar(
                cameraState = cameraState,
                onClose = onBack,
                onToggleTorch = { camera.setTorch(!cameraState.isTorchOn) }
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.sectionLarge, vertical = Spacing.componentLarge),
                contentAlignment = Alignment.Center
            ) {
                ViewfinderFrame(
                    isScanning = isScanning,
                    secondsLeft = ceil((1f - scanProgress.value) * AUTO_SCAN_SECONDS).toInt().coerceAtLeast(1),
                    modifier = Modifier.aspectRatio(1f)
                )
                if (!cameraState.isReady) {
                    CircularProgressIndicator(color = CameraColors.Accent, modifier = Modifier.size(32.dp))
                }
            }

            ScannerControls(
                cameraState = cameraState,
                mode = mode,
                isScanning = isScanning,
                isCapturing = isCapturing,
                scanProgress = scanProgress.value,
                onModeChange = { mode = it },
                onZoomSelect = camera::setZoomRatio,
                onTurnOnTorch = { camera.setTorch(true) },
                onOpenGallery = onOpenGallery,
                onShutter = {
                    when {
                        mode == ScanMode.MANUAL -> capture()
                        isScanning -> isScanning = false
                        else -> {
                            haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                            isScanning = true
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun ScannerTopBar(
    cameraState: CameraState,
    onClose: () -> Unit,
    onToggleTorch: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.componentLarge, vertical = Spacing.componentSmall),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassIconButton(icon = Icons.Filled.Close, contentDescription = "Tutup kamera", onClick = onClose)

        Text(
            text = "Pindai Makanan",
            style = MaterialTheme.typography.titleMedium,
            color = CameraColors.Content
        )

        if (cameraState.hasTorch) {
            GlassIconButton(
                icon = if (cameraState.isTorchOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                contentDescription = if (cameraState.isTorchOn) "Matikan lampu" else "Nyalakan lampu",
                onClick = onToggleTorch,
                active = cameraState.isTorchOn
            )
        } else {
            Spacer(modifier = Modifier.size(48.dp))
        }
    }
}

@Composable
private fun ScannerControls(
    cameraState: CameraState,
    mode: ScanMode,
    isScanning: Boolean,
    isCapturing: Boolean,
    scanProgress: Float,
    onModeChange: (ScanMode) -> Unit,
    onZoomSelect: (Float) -> Unit,
    onTurnOnTorch: () -> Unit,
    onOpenGallery: () -> Unit,
    onShutter: () -> Unit
) {
    val isBusy = isScanning || isCapturing
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = Spacing.sectionLarge),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedVisibility(visible = !isBusy, enter = fadeIn(), exit = fadeOut()) {
            ZoomSelector(
                zoomRatio = cameraState.zoomRatio,
                maxZoomRatio = cameraState.maxZoomRatio,
                onSelect = onZoomSelect,
                modifier = Modifier.padding(bottom = Spacing.componentLarge)
            )
        }

        ScannerHint(
            cameraState = cameraState,
            mode = mode,
            isScanning = isScanning,
            onTurnOnTorch = onTurnOnTorch
        )

        Spacer(modifier = Modifier.height(Spacing.sectionMedium))

        ModeSwitch(selected = mode, onSelect = onModeChange, enabled = !isBusy)

        Spacer(modifier = Modifier.height(Spacing.sectionLarge))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.sectionLarge + Spacing.componentSmall),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = Icons.Outlined.PhotoLibrary,
                contentDescription = "Pilih dari galeri",
                onClick = onOpenGallery,
                size = 56.dp,
                enabled = !isBusy
            )
            ShutterButton(
                mode = mode,
                isScanning = isScanning,
                isCapturing = isCapturing,
                progress = scanProgress,
                enabled = cameraState.isReady && !isCapturing,
                onClick = onShutter
            )
            Spacer(modifier = Modifier.size(56.dp))
        }
    }
}

@Composable
private fun ScannerHint(
    cameraState: CameraState,
    mode: ScanMode,
    isScanning: Boolean,
    onTurnOnTorch: () -> Unit
) {
    var tipIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(isScanning) {
        while (!isScanning) {
            delay(TIP_ROTATION_MS)
            tipIndex = (tipIndex + 1) % ScanTips.size
        }
    }

    val needsLight = cameraState.isLowLight && !cameraState.isTorchOn
    when {
        isScanning -> HintChip(
            text = "Tahan ponsel tetap stabil…",
            tone = HintTone.ACTIVE,
            icon = Icons.Outlined.CenterFocusStrong
        )
        needsLight && cameraState.hasTorch -> HintChip(
            text = "Cahaya kurang, ketuk untuk menyalakan lampu",
            tone = HintTone.WARNING,
            icon = Icons.Outlined.WbSunny,
            onClick = onTurnOnTorch
        )
        needsLight -> HintChip(
            text = "Cahaya kurang, pindah ke tempat lebih terang",
            tone = HintTone.WARNING,
            icon = Icons.Outlined.WbSunny
        )
        else -> HintChip(
            text = if (mode == ScanMode.AUTO && tipIndex == 0) {
                "Ketuk tombol, kamera memotret otomatis dalam $AUTO_SCAN_SECONDS detik"
            } else {
                ScanTips[tipIndex]
            },
            tone = HintTone.TIP
        )
    }
}

private fun Modifier.cameraGestures(
    camera: CameraController,
    onFocus: (Offset) -> Unit
): Modifier = this
    .pointerInput(camera) {
        detectTapGestures { offset ->
            camera.focusAt(offset.x / size.width, offset.y / size.height)
            onFocus(offset)
        }
    }
    .pointerInput(camera) {
        detectTransformGestures { _, _, zoomChange, _ ->
            if (zoomChange != 1f) camera.setZoomRatio(camera.state.value.zoomRatio * zoomChange)
        }
    }