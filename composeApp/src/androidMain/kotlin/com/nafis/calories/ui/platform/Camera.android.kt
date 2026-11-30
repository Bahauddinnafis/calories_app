package com.nafis.calories.ui.platform

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.view.Surface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.TorchState
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import co.touchlab.kermit.Logger
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale
import com.nafis.calories.utils.CameraUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

private val log = Logger.withTag("Camera")

private const val FOCUS_AUTO_CANCEL_SECONDS = 3L
private const val GALLERY_MIN_DIMENSION = 1024

private class AndroidCameraController(private val context: Context) : CameraController {

    private val _state = MutableStateFlow(CameraState())
    override val state: StateFlow<CameraState> = _state.asStateFlow()

    private val imageCapture: ImageCapture = ImageCapture.Builder()
        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
        .setTargetRotation(Surface.ROTATION_0)
        .build()

    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private val imageAnalysis: ImageAnalysis = ImageAnalysis.Builder()
        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        .build()
        .also { analysis ->
            analysis.setAnalyzer(analysisExecutor, LuminanceAnalyzer { isLow -> _state.update { it.copy(isLowLight = isLow) } })
        }

    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var boundOwner: LifecycleOwner? = null
    private var activeView: PreviewView? = null

    fun bind(lifecycleOwner: LifecycleOwner, view: PreviewView) {
        activeView = view
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (activeView !== view) return@addListener
            val cameraProvider = runCatching { future.get() }.getOrElse {
                markUnavailable(it)
                return@addListener
            }
            provider = cameraProvider
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
            val bound = bindUseCases(cameraProvider, lifecycleOwner, preview) ?: return@addListener
            camera = bound
            boundOwner = lifecycleOwner
            observe(bound, lifecycleOwner)
        }, ContextCompat.getMainExecutor(context))
    }

    fun unbind() {
        activeView = null
        boundOwner?.let { owner ->
            camera?.cameraInfo?.zoomState?.removeObservers(owner)
            camera?.cameraInfo?.torchState?.removeObservers(owner)
        }
        provider?.unbindAll()
        camera = null
        boundOwner = null
        _state.update { CameraState(isUnavailable = it.isUnavailable) }
    }

    fun release() {
        unbind()
        analysisExecutor.shutdown()
    }

    private fun bindUseCases(
        cameraProvider: ProcessCameraProvider,
        lifecycleOwner: LifecycleOwner,
        preview: Preview
    ): Camera? {
        val selector = CameraSelector.DEFAULT_BACK_CAMERA
        return try {
            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture, imageAnalysis)
        } catch (e: Exception) {
            log.w(e) { "Binding with analysis failed, retrying without it" }
            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
            } catch (fallback: Exception) {
                markUnavailable(fallback)
                null
            }
        }
    }

    private fun observe(bound: Camera, owner: LifecycleOwner) {
        val info = bound.cameraInfo
        _state.update { it.copy(isReady = true, isUnavailable = false, hasTorch = info.hasFlashUnit()) }
        info.zoomState.observe(owner) { zoom ->
            _state.update {
                it.copy(zoomRatio = zoom.zoomRatio, minZoomRatio = zoom.minZoomRatio, maxZoomRatio = zoom.maxZoomRatio)
            }
        }
        info.torchState.observe(owner) { torch -> _state.update { it.copy(isTorchOn = torch == TorchState.ON) } }
    }

    private fun markUnavailable(error: Throwable) {
        log.w(error) { "Camera could not be bound" }
        _state.update { it.copy(isReady = false, isUnavailable = true) }
    }

    override fun setTorch(enabled: Boolean) {
        camera?.cameraControl?.enableTorch(enabled)
    }

    override fun setZoomRatio(ratio: Float) {
        val current = _state.value
        camera?.cameraControl?.setZoomRatio(ratio.coerceIn(current.minZoomRatio, current.maxZoomRatio))
    }

    override fun focusAt(normalizedX: Float, normalizedY: Float) {
        val view = activeView ?: return
        val control = camera?.cameraControl ?: return
        val point = view.meteringPointFactory.createPoint(normalizedX * view.width, normalizedY * view.height)
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
            .setAutoCancelDuration(FOCUS_AUTO_CANCEL_SECONDS, TimeUnit.SECONDS)
            .build()
        control.startFocusAndMetering(action)
    }

    override suspend fun capture(): ByteArray? {
        if (camera == null) return null
        val image = suspendCancellableCoroutine<ImageProxy?> { continuation ->
            imageCapture.takePicture(
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        continuation.resume(image)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        log.w(exception) { "Capture failed" }
                        continuation.resume(null)
                    }
                }
            )
        } ?: return null

        return withContext(Dispatchers.Default) {
            try {
                val bitmap = CameraUtils.imageProxyToBitmap(image)
                JpegEncoder.encode(CameraUtils.rotateBitmap(bitmap, image.imageInfo.rotationDegrees.toFloat()))
            } catch (e: Exception) {
                log.w(e) { "Captured frame could not be encoded" }
                null
            } finally {
                image.close()
            }
        }
    }
}

private class LuminanceAnalyzer(private val onLowLightChanged: (Boolean) -> Unit) : ImageAnalysis.Analyzer {

    private var lastSampleAt = 0L
    private var isLowLight = false

    override fun analyze(image: ImageProxy) {
        try {
            val now = SystemClock.elapsedRealtime()
            if (now - lastSampleAt < SAMPLE_INTERVAL_MS) return
            lastSampleAt = now
            val luminance = averageLuminance(image.planes[0])
            val next = if (isLowLight) luminance < LOW_LIGHT_EXIT else luminance < LOW_LIGHT_ENTER
            if (next != isLowLight) {
                isLowLight = next
                onLowLightChanged(next)
            }
        } finally {
            image.close()
        }
    }

    private fun averageLuminance(plane: ImageProxy.PlaneProxy): Double {
        val buffer = plane.buffer
        val size = buffer.limit()
        var sum = 0L
        var count = 0
        var index = 0
        while (index < size) {
            sum += buffer.get(index).toInt() and 0xFF
            count++
            index += SAMPLE_STRIDE
        }
        return if (count == 0) 255.0 else sum.toDouble() / count
    }

    private companion object {
        const val SAMPLE_INTERVAL_MS = 500L
        const val SAMPLE_STRIDE = 24
        const val LOW_LIGHT_ENTER = 45.0
        const val LOW_LIGHT_EXIT = 60.0
    }
}

@Composable
actual fun rememberCameraController(): CameraController {
    val context = LocalContext.current
    val controller = remember(context) { AndroidCameraController(context) }
    DisposableEffect(controller) {
        onDispose { controller.release() }
    }
    return controller
}

@Composable
actual fun CameraPreview(controller: CameraController, modifier: Modifier) {
    val camera = controller as AndroidCameraController
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    DisposableEffect(camera, lifecycleOwner, previewView) {
        camera.bind(lifecycleOwner, previewView)
        onDispose { camera.unbind() }
    }
    AndroidView(modifier = modifier, factory = { previewView })
}

@Composable
actual fun rememberGalleryPicker(onImagePicked: (ByteArray) -> Unit, onFailure: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnImagePicked by rememberUpdatedState(onImagePicked)
    val currentOnFailure by rememberUpdatedState(onFailure)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val jpeg = withContext(Dispatchers.IO) { readAsJpeg(context, uri) }
            if (jpeg != null) currentOnImagePicked(jpeg) else currentOnFailure()
        }
    }
    return remember(launcher) {
        { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    }
}

private fun readAsJpeg(context: Context, uri: Uri): ByteArray? = try {
    val source = ImageDecoder.createSource(context.contentResolver, uri)
    val bitmap: Bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val longestSide = maxOf(info.size.width, info.size.height)
        decoder.setTargetSampleSize((longestSide / GALLERY_MIN_DIMENSION).coerceAtLeast(1))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
    JpegEncoder.encode(bitmap)
} catch (e: Exception) {
    log.w(e) { "Picked image could not be read" }
    null
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
actual fun rememberCameraPermissionState(): CameraPermissionState {
    val context = LocalContext.current
    val permission = rememberPermissionState(Manifest.permission.CAMERA)
    var hasRequested by rememberSaveable { mutableStateOf(false) }
    val granted = permission.status.isGranted
    val permanentlyDenied = hasRequested && !granted && !permission.status.shouldShowRationale

    return object : CameraPermissionState {
        override val isGranted = granted
        override val isPermanentlyDenied = permanentlyDenied

        override fun request() {
            if (permanentlyDenied) {
                openAppSettings(context)
            } else {
                hasRequested = true
                permission.launchPermissionRequest()
            }
        }
    }
}

private fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}