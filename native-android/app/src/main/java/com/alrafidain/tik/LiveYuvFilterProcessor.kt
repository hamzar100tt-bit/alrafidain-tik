package com.alrafidain.tik

import io.livekit.android.room.track.video.ChainVideoProcessor
import livekit.org.webrtc.JavaI420Buffer
import livekit.org.webrtc.VideoFrame
import java.nio.ByteBuffer
import kotlin.math.roundToInt

/**
 * Lightweight real-time YUV filter for frames sent through a LiveKit local video track.
 * This runs in the publishing pipeline (not as a Compose preview overlay).
 *
 * Color looks only in this lightweight processor; no face geometry or hair segmentation.
 * Face reshaping and selective hair masks are intentionally not simulated here; those
 * require landmark/segmentation models and are a separate processing stage.
 */
class LiveYuvFilterProcessor : ChainVideoProcessor() {

    enum class Look { NATURAL, WARM, COOL, PINK, CINEMA, BRIGHT, SOFT }

    @Volatile
    var look: Look = Look.NATURAL

    override fun onFrameCaptured(frame: VideoFrame) {
        val selectedLook = look
        if (selectedLook == Look.NATURAL) {
            continueChain(frame)
            return
        }

        val input = frame.buffer.toI420() ?: run {
            // Some camera frames may not expose an I420 view; pass them through unchanged.
            continueChain(frame)
            return
        }
        val width = input.width
        val height = input.height
        val output = JavaI420Buffer.allocate(width, height)
        try {
            transformPlane(
                input.dataY, input.strideY, output.dataY, output.strideY,
                width, height, selectedLook, Plane.LUMA
            )
            val chromaWidth = (width + 1) / 2
            val chromaHeight = (height + 1) / 2
            transformPlane(
                input.dataU, input.strideU, output.dataU, output.strideU,
                chromaWidth, chromaHeight, selectedLook, Plane.U
            )
            transformPlane(
                input.dataV, input.strideV, output.dataV, output.strideV,
                chromaWidth, chromaHeight, selectedLook, Plane.V
            )
            val filtered = VideoFrame(output, frame.rotation, frame.timestampNs)
            try {
                continueChain(filtered)
            } finally {
                filtered.release()
            }
        } finally {
            // VideoFrame(filtered) owns the output buffer and releases it via filtered.release().
            // Releasing output here as well would decrement the same ref-count twice.
            input.release()
        }
    }

    private enum class Plane { LUMA, U, V }

    private fun transformPlane(
        source: ByteBuffer,
        sourceStride: Int,
        destination: ByteBuffer,
        destinationStride: Int,
        width: Int,
        height: Int,
        selectedLook: Look,
        plane: Plane
    ) {
        for (y in 0 until height) {
            val srcRow = y * sourceStride
            val dstRow = y * destinationStride
            for (x in 0 until width) {
                val value = source.get(srcRow + x).toInt() and 0xFF
                val adjusted = when (plane) {
                    Plane.LUMA -> when (selectedLook) {
                        Look.WARM -> value + 5
                        Look.COOL -> value - 3
                        Look.PINK -> value + 3
                        Look.CINEMA -> ((value - 16) * 1.08f + 16f).roundToInt()
                        Look.BRIGHT -> value + 18
                        Look.SOFT -> ((value - 16) * 0.94f + 16f + 5f).roundToInt()
                        Look.NATURAL -> value
                    }
                    Plane.U -> when (selectedLook) {
                        Look.WARM -> value - 4
                        Look.COOL -> value + 6
                        Look.PINK -> value - 6
                        Look.CINEMA -> ((value - 128) * 1.08f + 128f).roundToInt()
                        Look.BRIGHT, Look.SOFT, Look.NATURAL -> value
                    }
                    Plane.V -> when (selectedLook) {
                        Look.WARM -> value + 8
                        Look.COOL -> value - 3
                        Look.PINK -> value + 5
                        Look.CINEMA -> ((value - 128) * 1.08f + 128f).roundToInt()
                        Look.BRIGHT, Look.SOFT, Look.NATURAL -> value
                    }
                }
                destination.put(dstRow + x, adjusted.coerceIn(0, 255).toByte())
            }
        }
    }
}
