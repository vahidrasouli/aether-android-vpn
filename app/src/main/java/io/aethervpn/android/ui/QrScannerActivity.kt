package io.aethervpn.android.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.util.Size
import android.view.Surface
import android.view.TextureView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import io.aethervpn.android.core.QrCodeHelper
import io.aethervpn.android.databinding.ActivityQrScannerBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Self-contained, offline-capable Camera2 + ZXing QR code scanner with runtime CAMERA
 * permission handling, torch toggle, proper TextureView orientation transform, and gallery fallback.
 */
class QrScannerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityQrScannerBinding

    private var cameraThread: HandlerThread? = null
    private var cameraHandler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var imageReader: ImageReader? = null
    private var previewRequestBuilder: CaptureRequest.Builder? = null
    private var cameraId: String? = null
    private var previewSize: Size = Size(1280, 720)
    private var sensorOrientation: Int = 90
    private var flashSupported: Boolean = false
    private var torchEnabled: Boolean = false
    private val decodedOnce = AtomicBoolean(false)
    private var lastFrameAnalyzeMs = 0L

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            binding.tvQrScannerHint.text = "Align QR code inside the frame"
            tryOpenCameraIfReady()
        } else {
            binding.tvQrScannerHint.text = "Camera permission denied — use QR Image below"
        }
    }

    private val pickGalleryLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) {
                QrCodeHelper.decodeQrFromUri(contentResolver, uri)
            }
            if (res.isSuccess) {
                deliverDecodedResult(res.getOrThrow())
            } else {
                Toast.makeText(this@QrScannerActivity, "No QR code found in selected image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val surfaceListener = object : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
            configureTransform(width, height)
            tryOpenCameraIfReady()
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityQrScannerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        EdgeToEdgeHelper.apply(
            activity = this,
            rootView = binding.qrScannerRoot,
            topBarView = binding.layoutQrTopBar,
            bottomContentView = binding.layoutQrBottomBar
        )

        binding.btnQrCloseScanner.setOnClickListener { finish() }
        binding.btnQrToggleFlash.setOnClickListener { toggleTorch() }
        binding.btnQrPickFromGallery.setOnClickListener {
            pickGalleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    override fun onResume() {
        super.onResume()
        startCameraThread()
        if (binding.textureQrPreview.isAvailable) {
            configureTransform(binding.textureQrPreview.width, binding.textureQrPreview.height)
            tryOpenCameraIfReady()
        } else {
            binding.textureQrPreview.surfaceTextureListener = surfaceListener
        }
    }

    override fun onPause() {
        closeCamera()
        stopCameraThread()
        super.onPause()
    }

    private fun startCameraThread() {
        if (cameraThread != null) return
        cameraThread = HandlerThread("QrCameraThread").apply { start() }
        cameraHandler = Handler(cameraThread!!.looper)
    }

    private fun stopCameraThread() {
        cameraThread?.quitSafely()
        runCatching { cameraThread?.join(500) }
        cameraThread = null
        cameraHandler = null
    }

    private fun tryOpenCameraIfReady() {
        if (!binding.textureQrPreview.isAvailable || cameraDevice != null) return
        val hasPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            return
        }
        openBackCamera()
    }

    @SuppressLint("MissingPermission")
    private fun openBackCamera() {
        val manager = getSystemService(CameraManager::class.java) ?: return
        runCatching {
            val selectedId = selectBackCameraId(manager) ?: run {
                binding.tvQrScannerHint.text = "No camera found — use QR Image below"
                return
            }
            cameraId = selectedId
            val chars = manager.getCameraCharacteristics(selectedId)
            sensorOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
            flashSupported = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            binding.btnQrToggleFlash.isEnabled = flashSupported
            binding.btnQrToggleFlash.alpha = if (flashSupported) 1.0f else 0.4f

            val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val yuvSizes = map?.getOutputSizes(ImageFormat.YUV_420_888).orEmpty()
            previewSize = chooseOptimalSize(yuvSizes)

            configureTransform(binding.textureQrPreview.width, binding.textureQrPreview.height)

            imageReader?.close()
            imageReader = ImageReader.newInstance(
                previewSize.width,
                previewSize.height,
                ImageFormat.YUV_420_888,
                2
            ).apply {
                setOnImageAvailableListener({ reader ->
                    val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                    try {
                        if (decodedOnce.get()) return@setOnImageAvailableListener
                        val now = System.currentTimeMillis()
                        if (now - lastFrameAnalyzeMs < 120L) return@setOnImageAvailableListener
                        lastFrameAnalyzeMs = now

                        val yPlane = image.planes.firstOrNull() ?: return@setOnImageAvailableListener
                        val rowStride = yPlane.rowStride
                        val w = image.width
                        val h = image.height
                        val buffer = yPlane.buffer
                        val yBytes = ByteArray(w * h)
                        if (rowStride == w) {
                            buffer.get(yBytes, 0, w * h)
                        } else {
                            for (row in 0 until h) {
                                buffer.position(row * rowStride)
                                buffer.get(yBytes, row * w, w)
                            }
                        }
                        val decoded = QrCodeHelper.decodeQrFromYuv(yBytes, w, h)
                        if (decoded != null && decodedOnce.compareAndSet(false, true)) {
                            runOnUiThread { deliverDecodedResult(decoded) }
                        }
                    } finally {
                        image.close()
                    }
                }, cameraHandler)
            }

            manager.openCamera(selectedId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    cameraDevice = camera
                    createPreviewSession(camera)
                }

                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    cameraDevice = null
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    camera.close()
                    cameraDevice = null
                    runOnUiThread {
                        binding.tvQrScannerHint.text = "Camera unavailable — use QR Image below"
                    }
                }
            }, cameraHandler)
        }.onFailure {
            binding.tvQrScannerHint.text = "Unable to start camera — use QR Image below"
        }
    }

    private fun createPreviewSession(camera: CameraDevice) {
        val texture = binding.textureQrPreview.surfaceTexture ?: return
        texture.setDefaultBufferSize(previewSize.width, previewSize.height)
        val previewSurface = Surface(texture)
        val analysisSurface = imageReader?.surface ?: return

        runCatching {
            val builder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                addTarget(previewSurface)
                addTarget(analysisSurface)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                set(
                    CaptureRequest.FLASH_MODE,
                    if (torchEnabled && flashSupported) CaptureRequest.FLASH_MODE_TORCH else CaptureRequest.FLASH_MODE_OFF
                )
            }
            previewRequestBuilder = builder

            @Suppress("DEPRECATION")
            camera.createCaptureSession(
                listOf(previewSurface, analysisSurface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (cameraDevice == null) return
                        captureSession = session
                        runCatching {
                            session.setRepeatingRequest(builder.build(), null, cameraHandler)
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        runOnUiThread {
                            binding.tvQrScannerHint.text = "Camera preview failed — use QR Image below"
                        }
                    }
                },
                cameraHandler
            )
        }
    }

    private fun toggleTorch() {
        if (!flashSupported) return
        torchEnabled = !torchEnabled
        val builder = previewRequestBuilder ?: return
        val session = captureSession ?: return
        runCatching {
            builder.set(
                CaptureRequest.FLASH_MODE,
                if (torchEnabled) CaptureRequest.FLASH_MODE_TORCH else CaptureRequest.FLASH_MODE_OFF
            )
            session.setRepeatingRequest(builder.build(), null, cameraHandler)
        }
    }

    private fun closeCamera() {
        runCatching { captureSession?.close() }
        captureSession = null
        runCatching { cameraDevice?.close() }
        cameraDevice = null
        runCatching { imageReader?.close() }
        imageReader = null
        previewRequestBuilder = null
    }

    private fun selectBackCameraId(manager: CameraManager): String? {
        val ids = manager.cameraIdList
        return ids.firstOrNull { id ->
            manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) ==
                CameraCharacteristics.LENS_FACING_BACK
        } ?: ids.firstOrNull()
    }

    private fun chooseOptimalSize(choices: Array<out Size>): Size {
        val preferred = choices
            .filter { it.width in 640..1920 && it.height in 480..1080 }
            .sortedBy { kotlin.math.abs(it.width * it.height - 1280 * 720) }
        return preferred.firstOrNull() ?: choices.firstOrNull() ?: Size(1280, 720)
    }

    private fun configureTransform(viewWidth: Int, viewHeight: Int) {
        if (viewWidth <= 0 || viewHeight <= 0) return
        val rotation = windowManager.defaultDisplay.rotation
        val matrix = Matrix()
        val viewRect = RectF(0f, 0f, viewWidth.toFloat(), viewHeight.toFloat())
        val bufferRect = RectF(0f, 0f, previewSize.height.toFloat(), previewSize.width.toFloat())
        val centerX = viewRect.centerX()
        val centerY = viewRect.centerY()
        if (rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270) {
            bufferRect.offset(centerX - bufferRect.centerX(), centerY - bufferRect.centerY())
            matrix.setRectToRect(viewRect, bufferRect, Matrix.ScaleToFit.FILL)
            val scale = maxOf(
                viewHeight.toFloat() / previewSize.height,
                viewWidth.toFloat() / previewSize.width
            )
            matrix.postScale(scale, scale, centerX, centerY)
            matrix.postRotate((90 * (rotation - 2)).toFloat(), centerX, centerY)
        } else if (rotation == Surface.ROTATION_180) {
            matrix.postRotate(180f, centerX, centerY)
        }
        binding.textureQrPreview.setTransform(matrix)
    }

    private fun deliverDecodedResult(qrText: String) {
        setResult(RESULT_OK, Intent().putExtra(EXTRA_QR_TEXT, qrText))
        finish()
    }

    companion object {
        const val EXTRA_QR_TEXT = "extra_qr_text"
    }
}
