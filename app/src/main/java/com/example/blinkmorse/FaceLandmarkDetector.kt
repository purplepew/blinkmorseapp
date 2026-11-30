package com.example.blinkmorse

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.ImageProcessingOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult
import java.nio.ByteBuffer

class FaceLandmarkDetector(
    private val context: Context,
    private val listener: Listener
) {
    interface Listener {
        fun onResults(result: FaceLandmarkerResult, isFaceDetected: Boolean, ear: Float?)
        fun onError(error: String)
    }

    private data class BitmapFrameSlot(
        val bitmap: Bitmap,
        val compactPixels: ByteBuffer,
    )

    private var faceLandmarker: FaceLandmarker? = null
    private var lastFrameTimeMs: Long = -1L
    private val inFlightGate = FrameInFlightGate()
    private val imageProcessingOptionsByRotation = listOf(0, 90, 180, 270).associateWith { rotation ->
        ImageProcessingOptions.builder()
            .setRotationDegrees(rotation)
            .build()
    }
    private var frameSlots: Array<BitmapFrameSlot> = emptyArray()
    private var nextFrameSlot = 0

    init {
        setupFaceLandmarker()
    }

    private fun setupFaceLandmarker() {
        try {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath("face_landmarker.task")
                .build()

            val options = FaceLandmarker.FaceLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setMinFaceDetectionConfidence(0.5f)
                .setMinFacePresenceConfidence(0.5f)
                .setMinTrackingConfidence(0.5f)
                .setNumFaces(1)
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setResultListener { result: FaceLandmarkerResult, inputImage: MPImage ->
                    try {
                        val faceLandmarksList = result.faceLandmarks()
                        val faceDetected = faceLandmarksList.isNotEmpty()
                        val ear = if (faceDetected) {
                            EarCalculator.calculateAverageEar(
                                faceLandmarksList[0],
                                inputImage.width,
                                inputImage.height,
                            )
                        } else null

                        listener.onResults(result, faceDetected, ear)
                    } finally {
                        inFlightGate.release(result.timestampMs())
                    }
                }
                .setErrorListener { error: RuntimeException ->
                    try {
                        listener.onError(error.message ?: "Unknown MediaPipe error")
                    } finally {
                        inFlightGate.release()
                    }
                }
                .build()

            faceLandmarker = FaceLandmarker.createFromOptions(context, options)
        } catch (e: Exception) {
            listener.onError("Failed to initialize FaceLandmarker: ${e.message}")
        }
    }

    fun detectLiveStream(imageProxy: ImageProxy) {
        try {
            val landmarker = faceLandmarker ?: return
            val candidateFrameTimeMs = maxOf(SystemClock.uptimeMillis(), lastFrameTimeMs + 1)
            if (!inFlightGate.tryAcquire(candidateFrameTimeMs)) return
            lastFrameTimeMs = candidateFrameTimeMs

            try {
                val slot = frameSlot(imageProxy.width, imageProxy.height)
                copyRgbaFrame(imageProxy, slot)
                val mpImage = BitmapImageBuilder(slot.bitmap).build()
                val normalizedRotation = ((imageProxy.imageInfo.rotationDegrees % 360) + 360) % 360
                val imageProcessingOptions =
                    imageProcessingOptionsByRotation[normalizedRotation]
                        ?: ImageProcessingOptions.builder()
                            .setRotationDegrees(normalizedRotation)
                            .build()
                landmarker.detectAsync(mpImage, imageProcessingOptions, candidateFrameTimeMs)
            } catch (e: Exception) {
                inFlightGate.release(candidateFrameTimeMs)
                listener.onError("Error processing frame: ${e.message}")
            }
        } finally {
            imageProxy.close()
        }
    }

    private fun frameSlot(width: Int, height: Int): BitmapFrameSlot {
        if (frameSlots.isEmpty() || frameSlots.any { it.bitmap.isRecycled } ||
            frameSlots[0].bitmap.width != width ||
            frameSlots[0].bitmap.height != height
        ) {
            frameSlots = Array(2) {
                BitmapFrameSlot(
                    bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888),
                    compactPixels = ByteBuffer.allocateDirect(width * height * 4),
                )
            }
            nextFrameSlot = 0
        }
        return frameSlots[nextFrameSlot++ % frameSlots.size]
    }

    private fun copyRgbaFrame(imageProxy: ImageProxy, slot: BitmapFrameSlot) {
        val plane = imageProxy.planes.single()
        val buffer = plane.buffer
        val baseOffset = buffer.position()
        val width = imageProxy.width
        val height = imageProxy.height
        val rowBytes = width * plane.pixelStride
        require(plane.pixelStride >= 4 && plane.rowStride >= rowBytes) {
            "Invalid RGBA frame strides"
        }

        if (plane.pixelStride == 4 && plane.rowStride == rowBytes) {
            val pixels = buffer.duplicate()
            pixels.position(baseOffset)
            pixels.limit(baseOffset + width * height * 4)
            slot.bitmap.copyPixelsFromBuffer(pixels)
            return
        }

        val compactPixels = slot.compactPixels
        compactPixels.clear()
        if (plane.pixelStride == 4) {
            val rowSlice = buffer.duplicate()
            rowSlice.clear()
            for (row in 0 until height) {
                val rowStart = baseOffset + row * plane.rowStride
                rowSlice.limit(rowStart + rowBytes)
                rowSlice.position(rowStart)
                compactPixels.put(rowSlice)
            }
            compactPixels.flip()
            slot.bitmap.copyPixelsFromBuffer(compactPixels)
            return
        }

        for (row in 0 until height) {
            val rowStart = baseOffset + row * plane.rowStride
            for (column in 0 until width) {
                val pixelStart = rowStart + column * plane.pixelStride
                repeat(4) { channel ->
                    compactPixels.put(buffer.get(pixelStart + channel))
                }
            }
        }
        compactPixels.flip()
        slot.bitmap.copyPixelsFromBuffer(compactPixels)
    }

    fun clear() {
        try {
            faceLandmarker?.close()
        } finally {
            faceLandmarker = null
            inFlightGate.reset()
            frameSlots = emptyArray()
        }
    }
}
