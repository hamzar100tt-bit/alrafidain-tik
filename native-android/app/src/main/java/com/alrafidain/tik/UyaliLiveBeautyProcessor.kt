package com.alrafidain.tik

import android.content.Context
import android.graphics.Matrix
import android.opengl.GLES20
import io.livekit.android.room.track.video.ChainVideoProcessor
import com.uyali.beauty.UyaliBeautyTextureInput
import com.uyali.beauty.UyaliBeautyTextureProcessor
import livekit.org.webrtc.RendererCommon
import livekit.org.webrtc.TextureBufferImpl
import livekit.org.webrtc.VideoFrame

/**
 * Applies Uyali's GPU skin smoothing/whitening to LiveKit camera frames.
 *
 * The incoming WebRTC OES texture is processed on the camera capture GL thread.
 * Uyali's output texture is copied into an independently-owned RGB texture so
 * that the SDK can safely reuse its internal output texture on the next frame.
 */
class UyaliLiveBeautyProcessor(
    private val context: Context,
    initialLook: LiveYuvFilterProcessor.Look = LiveYuvFilterProcessor.Look.NATURAL,
    initialSkin: Int = 40,
    initialWhite: Int = 20,
) : ChainVideoProcessor() {

    val colorProcessor = LiveYuvFilterProcessor().apply { look = initialLook }

    @Volatile
    var skinStrength: Int = initialSkin.coerceIn(0, 100)

    @Volatile
    var whiteStrength: Int = initialWhite.coerceIn(0, 100)

    @Volatile
    private var beauty: UyaliBeautyTextureProcessor? = null

    @Volatile
    private var glHandler: android.os.Handler? = null

    private var framebufferId: Int = 0
    private var appliedSkin: Int = -1
    private var appliedWhite: Int = -1

    init {
        childVideoProcessor = colorProcessor
    }

    override fun onFrameCaptured(frame: VideoFrame) {
        val input = frame.buffer as? TextureBufferImpl
        if (input == null || input.type != VideoFrame.TextureBuffer.Type.OES) {
            continueChain(frame)
            return
        }

        try {
            glHandler = input.toI420Handler
            val processor = beauty ?: UyaliBeautyTextureProcessor(context).also {
                beauty = it
                appliedSkin = -1
                appliedWhite = -1
            }

            val skin = skinStrength.coerceIn(0, 100)
            val white = whiteStrength.coerceIn(0, 100)
            if (skin != appliedSkin) {
                processor.engine().setSkinDelta(skin.toFloat())
                appliedSkin = skin
            }
            if (white != appliedWhite) {
                processor.engine().setWhiteDelta(white.toFloat())
                appliedWhite = white
            }

            val width = input.width
            val height = input.height
            val transform = RendererCommon.convertMatrixFromAndroidGraphicsMatrix(input.transformMatrix)
            val output = processor.process(
                UyaliBeautyTextureInput.externalOes(
                    input.textureId,
                    transform,
                    width,
                    height,
                    width,
                    height,
                    false,
                    frame.timestampNs,
                    true,
                )
            )

            if (output == null || !output.isValid()) {
                continueChain(frame)
                return
            }

            val outputBuffer = copyOutputTexture(
                sourceTextureId = output.textureId(),
                width = output.width(),
                height = output.height(),
                inputBuffer = input,
            )
            if (outputBuffer == null) {
                continueChain(frame)
                return
            }

            val processedFrame = VideoFrame(outputBuffer, frame.rotation, frame.timestampNs)
            try {
                continueChain(processedFrame)
            } finally {
                processedFrame.release()
            }
        } catch (_: Exception) {
            // Beauty must never take the live camera down; pass through the original frame.
            continueChain(frame)
        }
    }

    private fun copyOutputTexture(
        sourceTextureId: Int,
        width: Int,
        height: Int,
        inputBuffer: TextureBufferImpl,
    ): TextureBufferImpl? {
        if (sourceTextureId == 0 || width <= 0 || height <= 0) return null

        val previousFramebuffer = IntArray(1)
        val previousTexture = IntArray(1)
        GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, previousFramebuffer, 0)
        GLES20.glGetIntegerv(GLES20.GL_TEXTURE_BINDING_2D, previousTexture, 0)

        val destinationTexture = IntArray(1)
        var success = false
        try {
            if (framebufferId == 0) {
                val framebuffers = IntArray(1)
                GLES20.glGenFramebuffers(1, framebuffers, 0)
                framebufferId = framebuffers[0]
            }
            if (framebufferId == 0) return null

            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebufferId)
            GLES20.glFramebufferTexture2D(
                GLES20.GL_FRAMEBUFFER,
                GLES20.GL_COLOR_ATTACHMENT0,
                GLES20.GL_TEXTURE_2D,
                sourceTextureId,
                0,
            )
            if (GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) != GLES20.GL_FRAMEBUFFER_COMPLETE) {
                return null
            }

            GLES20.glGenTextures(1, destinationTexture, 0)
            if (destinationTexture[0] == 0) return null
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, destinationTexture[0])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glCopyTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 0, 0, width, height, 0)
            if (GLES20.glGetError() != GLES20.GL_NO_ERROR) return null
            success = true

            val handler = inputBuffer.toI420Handler
            val textureId = destinationTexture[0]
            return TextureBufferImpl(
                width,
                height,
                VideoFrame.TextureBuffer.Type.RGB,
                textureId,
                Matrix(),
                handler,
                inputBuffer.yuvConverter,
            ) {
                val releaseTexture = Runnable {
                    GLES20.glDeleteTextures(1, intArrayOf(textureId), 0)
                }
                if (handler.looper.thread === Thread.currentThread()) {
                    releaseTexture.run()
                } else {
                    handler.post(releaseTexture)
                }
            }
        } finally {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, previousTexture[0])
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, previousFramebuffer[0])
            if (!success && destinationTexture[0] != 0) {
                GLES20.glDeleteTextures(1, destinationTexture, 0)
            }
        }
    }

    override fun onCapturerStopped() {
        val handler = glHandler
        if (handler != null) {
            handler.post {
                runCatching { beauty?.release() }
                beauty = null
                appliedSkin = -1
                appliedWhite = -1
                if (framebufferId != 0) {
                    GLES20.glDeleteFramebuffers(1, intArrayOf(framebufferId), 0)
                    framebufferId = 0
                }
            }
        }
        super.onCapturerStopped()
    }
}
