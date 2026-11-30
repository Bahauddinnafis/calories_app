package com.nafis.calories.ui.platform
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import co.touchlab.kermit.Logger
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.readValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureExposureModeAutoExpose
import platform.AVFoundation.AVCaptureFocusModeAutoFocus
import platform.AVFoundation.AVCapturePhoto
import platform.AVFoundation.AVCapturePhotoCaptureDelegateProtocol
import platform.AVFoundation.AVCapturePhotoOutput
import platform.AVFoundation.AVCapturePhotoSettings
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureSessionPresetPhoto
import platform.AVFoundation.AVCaptureTorchModeOff
import platform.AVFoundation.AVCaptureTorchModeOn
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.exposureMode
import platform.AVFoundation.exposurePointOfInterest
import platform.AVFoundation.exposurePointOfInterestSupported
import platform.AVFoundation.fileDataRepresentation
import platform.AVFoundation.focusMode
import platform.AVFoundation.focusPointOfInterest
import platform.AVFoundation.focusPointOfInterestSupported
import platform.AVFoundation.hasTorch
import platform.AVFoundation.isExposureModeSupported
import platform.AVFoundation.isFocusModeSupported
import platform.AVFoundation.torchMode
import platform.AVFoundation.videoZoomFactor
import platform.CoreGraphics.CGPointMake
import platform.CoreGraphics.CGRectZero
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.UIKit.UIImage
import platform.UIKit.UIView
import platform.darwin.DISPATCH_QUEUE_PRIORITY_DEFAULT
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue
import kotlin.coroutines.resume

private val log = Logger.withTag("Camera")

private const val MAX_ZOOM_RATIO = 5.0

private class IosCameraController : CameraController {

    private val _state = MutableStateFlow(CameraState())
    override val state: StateFlow<CameraState> = _state.asStateFlow()

    val session = AVCaptureSession()
    private val photoOutput = AVCapturePhotoOutput()
    private var device: AVCaptureDevice? = null
    private var pendingDelegate: PhotoCaptureDelegate? = null
    private val isConfigured: Boolean = configure()

    @OptIn(ExperimentalForeignApi::class)
    private fun configure(): Boolean {
        val camera = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo)
        val input = camera?.let { AVCaptureDeviceInput.deviceInputWithDevice(it, null) }
        if (camera == null || input == null) {
            _state.update { it.copy(isUnavailable = true) }
            return false
        }
        device = camera
        session.beginConfiguration()
        session.sessionPreset = AVCaptureSessionPresetPhoto
        if (session.canAddInput(input)) session.addInput(input)
        if (session.canAddOutput(photoOutput)) session.addOutput(photoOutput)
        session.commitConfiguration()
        return true
    }

    fun start() {
        if (!isConfigured) return
        val camera = device ?: return
        onSessionQueue {
            if (!session.running) session.startRunning()
            _state.update {
                it.copy(
                    isReady = session.running,
                    hasTorch = camera.hasTorch,
                    zoomRatio = camera.videoZoomFactor.toFloat(),
                    minZoomRatio = 1f,
                    maxZoomRatio = minOf(camera.activeFormat.videoMaxZoomFactor, MAX_ZOOM_RATIO).toFloat()
                )
            }
        }
    }

    fun stop() {
        onSessionQueue { if (session.running) session.stopRunning() }
        _state.update { it.copy(isReady = false, isTorchOn = false) }
    }

    override fun setTorch(enabled: Boolean) {
        val camera = device ?: return
        if (!camera.hasTorch) return
        val applied = configureDevice(camera) {
            camera.torchMode = if (enabled) AVCaptureTorchModeOn else AVCaptureTorchModeOff
        }
        if (applied) _state.update { it.copy(isTorchOn = enabled) }
    }

    override fun setZoomRatio(ratio: Float) {
        val camera = device ?: return
        val current = _state.value
        val clamped = ratio.coerceIn(current.minZoomRatio, current.maxZoomRatio)
        val applied = configureDevice(camera) { camera.videoZoomFactor = clamped.toDouble() }
        if (applied) _state.update { it.copy(zoomRatio = clamped) }
    }

    @OptIn(ExperimentalForeignApi::class)
    override fun focusAt(normalizedX: Float, normalizedY: Float) {
        val camera = device ?: return
        val point = CGPointMake(normalizedY.toDouble(), 1.0 - normalizedX.toDouble())
        configureDevice(camera) {
            if (camera.focusPointOfInterestSupported && camera.isFocusModeSupported(AVCaptureFocusModeAutoFocus)) {
                camera.focusPointOfInterest = point
                camera.focusMode = AVCaptureFocusModeAutoFocus
            }
            if (camera.exposurePointOfInterestSupported && camera.isExposureModeSupported(AVCaptureExposureModeAutoExpose)) {
                camera.exposurePointOfInterest = point
                camera.exposureMode = AVCaptureExposureModeAutoExpose
            }
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun configureDevice(camera: AVCaptureDevice, block: () -> Unit): Boolean {
        if (!camera.lockForConfiguration(null)) {
            log.w { "Camera configuration lock unavailable" }
            return false
        }
        try {
            block()
        } finally {
            camera.unlockForConfiguration()
        }
        return true
    }

    override suspend fun capture(): ByteArray? {
        if (!session.running) return null
        val data = suspendCancellableCoroutine<NSData?> { continuation ->
            val delegate = PhotoCaptureDelegate { data ->
                pendingDelegate = null
                continuation.resume(data)
            }
            pendingDelegate = delegate
            photoOutput.capturePhotoWithSettings(AVCapturePhotoSettings.photoSettings(), delegate)
        } ?: return null
        return withContext(Dispatchers.Default) { UIImage(data = data).toUploadJpeg() }
    }

    private fun onSessionQueue(block: () -> Unit) {
        dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u), block)
    }
}

private class PhotoCaptureDelegate(
    private val onResult: (NSData?) -> Unit
) : NSObject(), AVCapturePhotoCaptureDelegateProtocol {

    @ObjCSignatureOverride
    override fun captureOutput(output: AVCapturePhotoOutput, didFinishProcessingPhoto: AVCapturePhoto, error: NSError?) {
        if (error != null) log.w { "Capture failed: ${error.localizedDescription}" }
        onResult(if (error == null) didFinishProcessingPhoto.fileDataRepresentation() else null)
    }
}

@OptIn(ExperimentalForeignApi::class)
private class CameraPreviewView(session: AVCaptureSession) : UIView(frame = CGRectZero.readValue()) {

    private val previewLayer = AVCaptureVideoPreviewLayer(session = session).apply {
        videoGravity = AVLayerVideoGravityResizeAspectFill
    }

    init {
        layer.addSublayer(previewLayer)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        previewLayer.frame = bounds
    }
}

@Composable
actual fun rememberCameraController(): CameraController = remember { IosCameraController() }

@Composable
actual fun CameraPreview(controller: CameraController, modifier: Modifier) {
    val camera = controller as IosCameraController
    DisposableEffect(camera) {
        camera.start()
        onDispose { camera.stop() }
    }
    UIKitView(
        factory = { CameraPreviewView(camera.session) },
        modifier = modifier
    )
}
