package com.alrafidain.tik

import android.content.Context
import android.graphics.Matrix
import android.opengl.GLES20
import android.os.Handler
import android.util.Log
import com.uyali.beauty.UyaliBeautyTextureInput
import com.uyali.beauty.UyaliBeautyTextureProcessor
import io.livekit.android.room.track.video.ChainVideoProcessor
import livekit.org.webrtc.RendererCommon
import livekit.org.webrtc.TextureBufferImpl
import livekit.org.webrtc.VideoFrame

/**
 * Runs Uyali on LiveKit's camera GL thread and publishes a separately-owned
 * texture buffer. The copy is important: Uyali reuses its output texture on
 * subsequent frames, while WebRTC may still be encoding the previous frame.
 */
class UyaliLiveVideoProcessor(
    private val appContext: Context,
    private val frontCamera: Boolean = true,
) : ChainVideoProcessor() {

    @Volatile
    private var closed = false

    @Volatile
    private var lastGlHandler: Handler? = null

    private var textureProcessor: UyaliBeautyTextureProcessor? = null
    private var framebufferId = 0

    override fun onFrameCaptured(frame: VideoFrame) {
        if (closed) {
            continueChain(frame)
            return
        }

        val source = frame.buffer as? VideoFrame.TextureBuffer
        val sourceImpl = frame.buffer as? TextureBufferImpl
        if (source == null || sourceImpl == null) {
            continueChain(frame)
            return
        }

        lastGlHandler = sourceImpl.toI420Handler
        var emitted = false
        var ownedTextureId = 0

        try {
            val processor = textureProcessor ?: UyaliBeautyTextureProcessor(appContext).also {
                it.setCameraFacing(frontCamera)
                it.setInputMirrored(false)
                it.setOutputMirrored(false)
                // These two controls are available for free commercial use in Uyali.
                it.engine().setParameter("white", defaultWhiteLevel)
                it.engine().setParameter("skin", defaultSkinLevel)
                textureProcessor = it
            }

            val width = source.width
            val height = source.height
            if (width <= 0 || height <= 0) {
                continueChain(frame)
                return
            }

            val input = when (source.type) {
                VideoFrame.TextureBuffer.Type.OES -> {
                    val transform = RendererCommon.convertMatrixFromAndroidGraphicsMatrix(
                        source.transformMatrix
                    )
                    UyaliBeautyTextureInput.externalOes(
                        source.textureId,
                        transform,
                        width,
                        height,
                        width,
                        height,
                        false,
                        frame.timestampNs,
                        true,
                    )
                }
                VideoFrame.TextureBuffer.Type.RGB -> {
                    UyaliBeautyTextureInput.texture2d(
                        source.textureId,
                        width,
                        height,
                        width,
                        height,
                        false,
                        frame.timestampNs,
                    )
                }
                else -> {
                    continueChain(frame)
                    return
                }
            }

            val output = processor.process(input)
            if (output == null || !output.isValid) {
                continueChain(frame)
                return
            }

            ownedTextureId = copyOutputTexture(output.textureId(), output.width(), output.height())
            if (ownedTextureId == 0) {
                continueChain(frame)
                return
            }

            val textureToRelease = ownedTextureId
            val outputBuffer = TextureBufferImpl(
                output.width(),
                output.height(),
                VideoFrame.TextureBuffer.Type.RGB,
                ownedTextureId,
                Matrix(),
                sourceImpl.toI420Handler,
                sourceImpl.yuvConverter,
                Runnable {
                    val ids = intArrayOf(textureToRelease)
                    GLES20.glDeleteTextures(1, ids, 0)
                },
            )
            ownedTextureId = 0 // ownership transferred to TextureBufferImpl

            val filteredFrame = VideoFrame(outputBuffer, frame.rotation, frame.timestampNs)
            emitted = true
            try {
                continueChain(filteredFrame)
            } finally {
                filteredFrame.release()
            }
        } catch (error: Exception) {
            Log.w(TAG, "Uyali frame processing failed; forwarding the original frame", error)
            if (!emitted) {
                if (ownedTextureId != 0) {
                    GLES20.glDeleteTextures(1, intArrayOf(ownedTextureId), 0)
                }
                continueChain(frame)
            }
        }
    }

    /**
     * Must be called while the LiveKit capture EGL context is still alive.
     * The cleanup is posted to the same GL handler used by WebRTC texture buffers.
     */
    fun close() {
        if (closed) return
        closed = true
        val handler = lastGlHandler
        if (handler == null) {
            textureProcessor = null
            return
        }
        handler.post {
            textureProcessor?.release()
            textureProcessor = null
            if (framebufferId != 0) {
                GLES20.glDeleteFramebuffers(1, intArrayOf(framebufferId), 0)
                framebufferId = 0
            }
        }
    }

    private fun copyOutputTexture(sourceTextureId: Int, width: Int, height: Int): Int {
        if (sourceTextureId == 0 || width <= 0 || height <= 0) return 0

        val previousFramebuffer = IntArray(1)
        val previousTexture = IntArray(1)
        GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, previousFramebuffer, 0)
        GLES20.glGetIntegerv(GLES20.GL_TEXTURE_BINDING_2D, previousTexture, 0)

        var destinationTextureId = 0
        try {
            while (GLES20.glGetError() != GLES20.GL_NO_ERROR) { /* clear stale GL errors */ }
            if (framebufferId == 0) {
                val framebuffers = IntArray(1)
                GLES20.glGenFramebuffers(1, framebuffers, 0)
                framebufferId = framebuffers[0]
            }

            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebufferId)
            GLES20.glFramebufferTexture2D(
                GLES20.GL_FRAMEBUFFER,
                GLES20.GL_COLOR_ATTACHMENT0,
                GLES20.GL_TEXTURE_2D,
                sourceTextureId,
                0,
            )
            if (GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) != GLES20.GL_FRAMEBUFFER_COMPLETE) {
                return 0
            }

            val textures = IntArray(1)
            GLES20.glGenTextures(1, textures, 0)
            destinationTextureId = textures[0]
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, destinationTextureId)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glCopyTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 0, 0, width, height, 0)

            val error = GLES20.glGetError()
            if (error != GLES20.GL_NO_ERROR) {
                GLES20.glDeleteTextures(1, textures, 0)
                destinationTextureId = 0
            }
            return destinationTextureId
        } finally {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, previousTexture[0])
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, previousFramebuffer[0])
        }
    }

    private companion object {
        const val TAG = "UyaliLiveVideo"

        // Values are selected on the broadcast preparation screen before capture starts.
        @Volatile var defaultWhiteLevel: Float = 12f
        @Volatile var defaultSkinLevel: Float = 28f
    }
}
