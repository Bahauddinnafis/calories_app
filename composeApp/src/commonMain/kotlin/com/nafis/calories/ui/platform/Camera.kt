package com.nafis.calories.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.StateFlow

@Immutable
data class CameraState(
    val isReady: Boolean = false,
    val isUnavailable: Boolean = false,
    val hasTorch: Boolean = false,
    val isTorchOn: Boolean = false,
    val zoomRatio: Float = 1f,
    val minZoomRatio: Float = 1f,
    val maxZoomRatio: Float = 1f,
    val isLowLight: Boolean = false
)

@Stable
interface CameraController {
    val state: StateFlow<CameraState>

    suspend fun capture(): ByteArray?

    fun setTorch(enabled: Boolean)

    fun setZoomRatio(ratio: Float)

    fun focusAt(normalizedX: Float, normalizedY: Float)
}

@Stable
interface CameraPermissionState {
    val isGranted: Boolean
    val isPermanentlyDenied: Boolean

    fun request()
}

@Composable
expect fun rememberCameraController(): CameraController

@Composable
expect fun CameraPreview(controller: CameraController, modifier: Modifier = Modifier)

@Composable
expect fun rememberGalleryPicker(onImagePicked: (ByteArray) -> Unit, onFailure: () -> Unit): () -> Unit

@Composable
expect fun rememberCameraPermissionState(): CameraPermissionState
