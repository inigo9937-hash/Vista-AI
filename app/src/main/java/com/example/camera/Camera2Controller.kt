package com.example.camera

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.SurfaceTexture
import android.graphics.YuvImage
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.Image
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.util.Size
import android.view.Surface
import android.view.TextureView
import android.view.WindowManager
import com.example.R
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

private const val TAG = "Camera2Controller"
private const val TARGET_FRAME_MAX_DIM = 640

data class CameraDeviceItem(
    val id: String,
    val label: String,
    val facing: Int,
    val isExternal: Boolean,
    val resolutionLabel: String
)

class Camera2Controller(
    private val context: Context,
    private val onCameraError: (String) -> Unit
) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private val _cameras = MutableStateFlow<List<CameraDeviceItem>>(emptyList())
    val cameras: StateFlow<List<CameraDeviceItem>> = _cameras.asStateFlow()

    private val _selectedCameraId = MutableStateFlow<String?>(null)
    val selectedCameraId: StateFlow<String?> = _selectedCameraId.asStateFlow()

    private val _isPreviewActive = MutableStateFlow(false)
    val isPreviewActive: StateFlow<Boolean> = _isPreviewActive.asStateFlow()

    private var workerThread: HandlerThread? = null
    private var workerHandler: Handler? = null

    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var imageReader: ImageReader? = null
    private var previewSurface: Surface? = null
    private var textureViewRef: TextureView? = null
    private var chosenSize: Size = Size(640, 480)
    private var sensorOrientation: Int = 0
    private var currentFacing: Int = CameraCharacteristics.LENS_FACING_BACK
    private var hasPermission: Boolean = false
    private var isStarted: Boolean = false

    private val pendingCapture = AtomicReference<CompletableDeferred<Bitmap?>?>(null)

    private val availabilityCallback = object : CameraManager.AvailabilityCallback() {
        override fun onCameraAvailable(cameraId: String) {
            refreshCameras(autoPreferExternal = true)
        }

        override fun onCameraUnavailable(cameraId: String) {
            refreshCameras(autoPreferExternal = false)
        }
    }

    fun start(hasCameraPermission: Boolean) {
        this.hasPermission = hasCameraPermission
        if (isStarted) {
            if (hasCameraPermission && cameraDevice == null) {
                openSelectedCamera()
            }
            return
        }
        isStarted = true
        val thread = HandlerThread("VistaCamera2Worker").apply { start() }
        workerThread = thread
        val handler = Handler(thread.looper)
        workerHandler = handler
        try {
            cameraManager.registerAvailabilityCallback(availabilityCallback, handler)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to register availability callback", e)
        }
        refreshCameras(autoPreferExternal = true)
        if (hasCameraPermission) {
            openSelectedCamera()
        }
    }

    fun updatePermission(granted: Boolean) {
        hasPermission = granted
        if (granted && isStarted) {
            refreshCameras(autoPreferExternal = true)
            openSelectedCamera()
        } else if (!granted) {
            closeCamera()
        }
    }

    fun stop() {
        isStarted = false
        try {
            cameraManager.unregisterAvailabilityCallback(availabilityCallback)
        } catch (e: Exception) {
            Log.w(TAG, "Error unregistering availability callback", e)
        }
        closeCamera()
        workerThread?.quitSafely()
        workerThread = null
        workerHandler = null
    }

    fun attachTextureView(textureView: TextureView) {
        if (textureViewRef === textureView) return
        textureViewRef = textureView
        textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                configureTransform(width, height)
                if (hasPermission && isStarted) {
                    openSelectedCamera()
                }
            }

            override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                configureTransform(width, height)
            }

            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                closeCamera()
                return true
            }

            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
        }
        if (textureView.isAvailable && hasPermission && isStarted) {
            configureTransform(textureView.width, textureView.height)
            openSelectedCamera()
        }
    }

    fun refreshCameras(autoPreferExternal: Boolean = false) {
        try {
            val ids = cameraManager.cameraIdList
            val items = mutableListOf<CameraDeviceItem>()
            var backCount = 0
            var frontCount = 0
            var extCount = 0

            for (id in ids) {
                val chars = cameraManager.getCameraCharacteristics(id)
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                    ?: CameraCharacteristics.LENS_FACING_BACK
                val isExternal = facing == CameraCharacteristics.LENS_FACING_EXTERNAL
                val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                val previewSizes = map?.getOutputSizes(SurfaceTexture::class.java)
                val bestSize = chooseOptimalSize(previewSizes)
                val resLabel = "${bestSize.width}×${bestSize.height}"

                val label = when {
                    isExternal -> {
                        extCount++
                        val base = context.getString(R.string.camera_label_usb_external)
                        if (extCount > 1) "$base #$extCount" else base
                    }
                    facing == CameraCharacteristics.LENS_FACING_BACK -> {
                        backCount++
                        val base = context.getString(R.string.camera_label_back)
                        if (backCount > 1) "$base #$backCount" else base
                    }
                    facing == CameraCharacteristics.LENS_FACING_FRONT -> {
                        frontCount++
                        val base = context.getString(R.string.camera_label_front)
                        if (frontCount > 1) "$base #$frontCount" else base
                    }
                    else -> context.getString(R.string.camera_label_generic, id)
                }
                items.add(
                    CameraDeviceItem(
                        id = id,
                        label = label,
                        facing = facing,
                        isExternal = isExternal,
                        resolutionLabel = resLabel
                    )
                )
            }

            // Sort external USB-C cameras first, then back, then front
            val sorted = items.sortedBy {
                when {
                    it.isExternal -> 0
                    it.facing == CameraCharacteristics.LENS_FACING_BACK -> 1
                    else -> 2
                }
            }
            _cameras.value = sorted

            val currentSelected = _selectedCameraId.value
            val currentStillExists = sorted.any { it.id == currentSelected }
            val externalCam = sorted.firstOrNull { it.isExternal }

            val nextId = when {
                autoPreferExternal && externalCam != null && currentSelected != externalCam.id -> externalCam.id
                currentStillExists -> currentSelected
                else -> sorted.firstOrNull()?.id
            }

            if (nextId != currentSelected) {
                _selectedCameraId.value = nextId
                if (hasPermission && isStarted && textureViewRef?.isAvailable == true) {
                    openSelectedCamera()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error refreshing cameras", e)
            onCameraError(context.getString(R.string.log_camera_error, e.localizedMessage ?: "unknown"))
        }
    }

    fun selectCamera(cameraId: String) {
        if (_selectedCameraId.value == cameraId && cameraDevice != null) return
        _selectedCameraId.value = cameraId
        if (hasPermission && isStarted) {
            openSelectedCamera()
        }
    }

    @SuppressLint("MissingPermission")
    private fun openSelectedCamera() {
        val camId = _selectedCameraId.value ?: return
        val tv = textureViewRef ?: return
        val surfaceTexture = tv.surfaceTexture ?: return
        if (!hasPermission) return

        closeCamera()

        try {
            val chars = cameraManager.getCameraCharacteristics(camId)
            sensorOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
            currentFacing = chars.get(CameraCharacteristics.LENS_FACING)
                ?: CameraCharacteristics.LENS_FACING_BACK
            val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val previewSizes = map?.getOutputSizes(SurfaceTexture::class.java)
            val yuvSizes = map?.getOutputSizes(ImageFormat.YUV_420_888)

            chosenSize = chooseOptimalSize(previewSizes)
            val readerSize = chooseOptimalSize(yuvSizes ?: previewSizes)

            surfaceTexture.setDefaultBufferSize(chosenSize.width, chosenSize.height)
            tv.post { configureTransform(tv.width, tv.height) }

            val handler = workerHandler ?: return
            val reader = ImageReader.newInstance(
                readerSize.width,
                readerSize.height,
                ImageFormat.YUV_420_888,
                2
            ).apply {
                setOnImageAvailableListener({ r ->
                    val image = try {
                        r.acquireLatestImage()
                    } catch (e: Exception) {
                        null
                    } ?: return@setOnImageAvailableListener

                    try {
                        val deferred = pendingCapture.getAndSet(null)
                        if (deferred != null) {
                            val bmp = imageToRotatedBitmap(image)
                            deferred.complete(bmp)
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed converting image frame", e)
                    } finally {
                        image.close()
                    }
                }, handler)
            }
            imageReader = reader

            cameraManager.openCamera(camId, object : CameraDevice.StateCallback() {
                override fun onOpened(device: CameraDevice) {
                    if (!isStarted || _selectedCameraId.value != camId) {
                        device.close()
                        return
                    }
                    cameraDevice = device
                    createPreviewSession(device, surfaceTexture, reader)
                }

                override fun onDisconnected(device: CameraDevice) {
                    device.close()
                    if (cameraDevice === device) {
                        cameraDevice = null
                        _isPreviewActive.value = false
                    }
                }

                override fun onError(device: CameraDevice, error: Int) {
                    device.close()
                    if (cameraDevice === device) {
                        cameraDevice = null
                        _isPreviewActive.value = false
                    }
                    onCameraError(context.getString(R.string.log_camera_error, "código $error"))
                }
            }, handler)
        } catch (e: CameraAccessException) {
            Log.e(TAG, "CameraAccessException", e)
            onCameraError(context.getString(R.string.log_camera_error, e.localizedMessage ?: "access"))
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException opening camera", e)
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error opening camera", e)
            onCameraError(context.getString(R.string.log_camera_error, e.localizedMessage ?: "error"))
        }
    }

    private fun createPreviewSession(
        device: CameraDevice,
        surfaceTexture: SurfaceTexture,
        reader: ImageReader
    ) {
        try {
            val previewSurf = Surface(surfaceTexture)
            previewSurface = previewSurf
            val surfaces = listOf(previewSurf, reader.surface)

            @Suppress("DEPRECATION")
            device.createCaptureSession(
                surfaces,
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (cameraDevice !== device) {
                            session.close()
                            return
                        }
                        captureSession = session
                        try {
                            val request = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                addTarget(previewSurf)
                                addTarget(reader.surface)
                                set(
                                    CaptureRequest.CONTROL_AF_MODE,
                                    CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                                )
                                set(
                                    CaptureRequest.CONTROL_AE_MODE,
                                    CaptureRequest.CONTROL_AE_MODE_ON
                                )
                            }.build()
                            session.setRepeatingRequest(request, null, workerHandler)
                            _isPreviewActive.value = true
                        } catch (e: Exception) {
                            Log.e(TAG, "Error starting repeating preview", e)
                            onCameraError(
                                context.getString(
                                    R.string.log_camera_error,
                                    e.localizedMessage ?: "preview"
                                )
                            )
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        Log.w(TAG, "Dual surface configure failed; falling back to preview-only surface")
                        createFallbackPreviewOnlySession(device, previewSurf)
                    }
                },
                workerHandler
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed creating capture session", e)
        }
    }

    private fun createFallbackPreviewOnlySession(device: CameraDevice, previewSurf: Surface) {
        try {
            @Suppress("DEPRECATION")
            device.createCaptureSession(
                listOf(previewSurf),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (cameraDevice !== device) {
                            session.close()
                            return
                        }
                        captureSession = session
                        try {
                            val request = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                addTarget(previewSurf)
                            }.build()
                            session.setRepeatingRequest(request, null, workerHandler)
                            _isPreviewActive.value = true
                        } catch (e: Exception) {
                            Log.e(TAG, "Fallback preview failed", e)
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        _isPreviewActive.value = false
                        onCameraError(context.getString(R.string.log_camera_error, "configuración de sesión"))
                    }
                },
                workerHandler
            )
        } catch (e: Exception) {
            Log.e(TAG, "Fallback session exception", e)
        }
    }

    private fun closeCamera() {
        _isPreviewActive.value = false
        pendingCapture.getAndSet(null)?.cancel()
        try {
            captureSession?.close()
        } catch (_: Exception) {
        }
        captureSession = null
        try {
            cameraDevice?.close()
        } catch (_: Exception) {
        }
        cameraDevice = null
        try {
            imageReader?.close()
        } catch (_: Exception) {
        }
        imageReader = null
        try {
            previewSurface?.release()
        } catch (_: Exception) {
        }
        previewSurface = null
    }

    suspend fun captureFrameBitmap(): Bitmap? {
        if (cameraDevice == null) return null
        val deferred = CompletableDeferred<Bitmap?>()
        pendingCapture.getAndSet(deferred)?.cancel()

        val imageReaderBitmap = withTimeoutOrNull(1800L) {
            deferred.await()
        }
        if (imageReaderBitmap != null) return imageReaderBitmap

        pendingCapture.compareAndSet(deferred, null)
        // Fallback to TextureView bitmap on Main thread if ImageReader wasn't active
        return withContext(Dispatchers.Main) {
            val tv = textureViewRef ?: return@withContext null
            if (!tv.isAvailable || tv.width <= 0 || tv.height <= 0) return@withContext null
            val raw = tv.getBitmap() ?: return@withContext null
            scaleBitmapIfNeeded(raw)
        }
    }

    private fun chooseOptimalSize(sizes: Array<Size>?): Size {
        if (sizes.isNullOrEmpty()) return Size(640, 480)
        // Prefer ~640x480 or closest 4:3 / 16:9 size under 960px wide for fast AI inference & USB UVC stability
        val candidates = sizes.filter { it.width in 320..960 && it.height in 240..720 }
        val pool = candidates.ifEmpty { sizes.toList() }
        return pool.minByOrNull { abs(it.width - 640) + abs(it.height - 480) } ?: Size(640, 480)
    }

    @Suppress("DEPRECATION")
    private fun getDisplayRotationDegrees(): Int {
        return when (windowManager.defaultDisplay.rotation) {
            Surface.ROTATION_0 -> 0
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
    }

    private fun configureTransform(viewWidth: Int, viewHeight: Int) {
        val tv = textureViewRef ?: return
        if (viewWidth <= 0 || viewHeight <= 0) return
        val rotation = getDisplayRotationDegrees()
        val matrix = Matrix()
        val centerX = viewWidth / 2f
        val centerY = viewHeight / 2f

        val bufferWidth = chosenSize.width.toFloat()
        val bufferHeight = chosenSize.height.toFloat()

        if (rotation == 90 || rotation == 270) {
            val scaleX = viewHeight.toFloat() / bufferWidth
            val scaleY = viewWidth.toFloat() / bufferHeight
            val scale = maxOf(scaleX, scaleY)
            matrix.postScale(
                (bufferWidth * scale) / viewWidth,
                (bufferHeight * scale) / viewHeight,
                centerX,
                centerY
            )
            matrix.postRotate((rotation - 180).toFloat(), centerX, centerY)
            if (rotation == 90) {
                matrix.setRectToRect(
                    android.graphics.RectF(0f, 0f, viewWidth.toFloat(), viewHeight.toFloat()),
                    android.graphics.RectF(0f, 0f, viewWidth.toFloat(), viewHeight.toFloat()),
                    Matrix.ScaleToFit.FILL
                )
                matrix.postRotate(-90f, centerX, centerY)
                matrix.postScale(viewHeight.toFloat() / viewWidth, viewWidth.toFloat() / viewHeight, centerX, centerY)
            } else {
                matrix.postRotate(90f, centerX, centerY)
                matrix.postScale(viewHeight.toFloat() / viewWidth, viewWidth.toFloat() / viewHeight, centerX, centerY)
            }
        } else {
            // Portrait (0 or 180): adjust aspect ratio nicely without stretching
            val previewAspect = if (sensorOrientation == 90 || sensorOrientation == 270) {
                bufferHeight / bufferWidth
            } else {
                bufferWidth / bufferHeight
            }
            val viewAspect = viewWidth.toFloat() / viewHeight.toFloat()
            if (viewAspect > previewAspect) {
                matrix.setScale(1f, viewAspect / previewAspect, centerX, centerY)
            } else {
                matrix.setScale(previewAspect / viewAspect, 1f, centerX, centerY)
            }
            if (rotation == 180) {
                matrix.postRotate(180f, centerX, centerY)
            }
        }
        tv.setTransform(matrix)
    }

    private fun imageToRotatedBitmap(image: Image): Bitmap? {
        val width = image.width
        val height = image.height
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBuffer = yPlane.buffer
        val uBuffer = uPlane.buffer
        val vBuffer = vPlane.buffer

        val nv21 = ByteArray(width * height * 3 / 2)

        val yRowStride = yPlane.rowStride
        val yPixelStride = yPlane.pixelStride
        var pos = 0
        if (yPixelStride == 1 && yRowStride == width) {
            yBuffer.get(nv21, 0, width * height)
            pos = width * height
        } else {
            for (row in 0 until height) {
                for (col in 0 until width) {
                    nv21[pos++] = yBuffer.get(row * yRowStride + col * yPixelStride)
                }
            }
        }

        val chromaHeight = height / 2
        val chromaWidth = width / 2
        val vRowStride = vPlane.rowStride
        val vPixelStride = vPlane.pixelStride
        val uRowStride = uPlane.rowStride
        val uPixelStride = uPlane.pixelStride

        for (row in 0 until chromaHeight) {
            for (col in 0 until chromaWidth) {
                nv21[pos++] = vBuffer.get(row * vRowStride + col * vPixelStride)
                nv21[pos++] = uBuffer.get(row * uRowStride + col * uPixelStride)
            }
        }

        val yuvImage = YuvImage(nv21, ImageFormat.NV21, width, height, null)
        val out = ByteArrayOutputStream()
        yuvImage.compressToJpeg(Rect(0, 0, width, height), 78, out)
        val jpegBytes = out.toByteArray()
        val rawBitmap = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size) ?: return null

        val rotationDegrees = computeJpegRotationDegrees()
        val rotated = if (rotationDegrees != 0) {
            val m = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
            val result = Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, m, true)
            if (result !== rawBitmap) rawBitmap.recycle()
            result
        } else {
            rawBitmap
        }
        return scaleBitmapIfNeeded(rotated)
    }

    private fun computeJpegRotationDegrees(): Int {
        if (currentFacing == CameraCharacteristics.LENS_FACING_EXTERNAL) {
            // External USB-C UVC cameras normally deliver upright landscape frames
            return sensorOrientation
        }
        val deviceRotation = getDisplayRotationDegrees()
        return if (currentFacing == CameraCharacteristics.LENS_FACING_FRONT) {
            (sensorOrientation + deviceRotation) % 360
        } else {
            (sensorOrientation - deviceRotation + 360) % 360
        }
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap): Bitmap {
        val maxDim = maxOf(bitmap.width, bitmap.height)
        if (maxDim <= TARGET_FRAME_MAX_DIM) return bitmap
        val scale = TARGET_FRAME_MAX_DIM.toFloat() / maxDim.toFloat()
        val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }
}
