package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.Surface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min

enum class VideoAspect(val width: Int, val height: Int, val label: String) {
    PORTRAIT_9_16(720, 1280, "9:16"),
    LANDSCAPE_16_9(1280, 720, "16:9"),
    SQUARE_1_1(768, 768, "1:1")
}

enum class CameraMotionStyle {
    ZOOM_IN,
    PAN_ACROSS,
    CINEMATIC_DRIFT
}

object VideoMp4Synthesizer {

    private const val MIME_TYPE = MediaFormat.MIMETYPE_VIDEO_AVC
    private const val FRAME_RATE = 24
    private const val I_FRAME_INTERVAL = 1
    private const val BIT_RATE = 2_800_000

    suspend fun synthesizeMp4(
        context: Context,
        frames: List<Bitmap>,
        captions: List<String>,
        aspect: VideoAspect,
        motionStyle: CameraMotionStyle,
        durationSeconds: Int,
        outputFileName: String
    ): File = withContext(Dispatchers.Default) {
        require(frames.isNotEmpty()) { "At least one frame is required to synthesize video" }

        val outputFile = File(MediaExportHelper.galleryDirectory(context), outputFileName)
        if (outputFile.exists()) outputFile.delete()

        val width = aspect.width
        val height = aspect.height
        val totalFrames = (durationSeconds.coerceIn(3, 15)) * FRAME_RATE
        val segmentCount = frames.size

        val format = MediaFormat.createVideoFormat(MIME_TYPE, width, height).apply {
            setInteger(
                MediaFormat.KEY_COLOR_FORMAT,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
            )
            setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
            setInteger(MediaFormat.KEY_FRAME_RATE, FRAME_RATE)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, I_FRAME_INTERVAL)
        }

        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var inputSurface: Surface? = null
        var muxerStarted = false

        try {
            encoder = MediaCodec.createEncoderByType(MIME_TYPE)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = encoder.createInputSurface()
            encoder.start()

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            val bufferInfo = MediaCodec.BufferInfo()

            val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = (width * 0.042f).coerceIn(26f, 44f)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                setShadowLayer(6f, 0f, 2f, Color.argb(200, 0, 0, 0))
            }
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(190, 14, 17, 27)
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                color = Color.argb(210, 255, 193, 37)
            }

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) {
                    encoder.signalEndOfInputStream()
                }
                while (true) {
                    val outputBufferId = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                    if (outputBufferId == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        if (!endOfStream) break
                    } else if (outputBufferId == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        if (muxerStarted) error("Format changed twice")
                        trackIndex = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    } else if (outputBufferId >= 0) {
                        val encodedData = encoder.getOutputBuffer(outputBufferId)
                            ?: error("Encoder output buffer was null")
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            bufferInfo.size = 0
                        }
                        if (bufferInfo.size != 0 && muxerStarted) {
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                        }
                        encoder.releaseOutputBuffer(outputBufferId, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            break
                        }
                    }
                }
            }

            for (frameIdx in 0 until totalFrames) {
                val globalProgress = frameIdx.toFloat() / max(1, totalFrames - 1)
                val exactSeg = globalProgress * segmentCount
                val segIndex = min(segmentCount - 1, exactSeg.toInt())
                val segLocalProgress = (exactSeg - segIndex).coerceIn(0f, 1f)
                val nextIndex = min(segmentCount - 1, segIndex + 1)

                val canvas: Canvas = inputSurface.lockCanvas(null)
                try {
                    canvas.drawColor(Color.rgb(11, 14, 23))
                    drawKenBurnsBitmap(
                        canvas = canvas,
                        bitmap = frames[segIndex],
                        canvasW = width,
                        canvasH = height,
                        progress = segLocalProgress,
                        motionStyle = motionStyle,
                        segIndex = segIndex,
                        alpha = 255,
                        paint = bitmapPaint
                    )

                    if (nextIndex != segIndex && segLocalProgress > 0.78f) {
                        val blend = ((segLocalProgress - 0.78f) / 0.22f).coerceIn(0f, 1f)
                        drawKenBurnsBitmap(
                            canvas = canvas,
                            bitmap = frames[nextIndex],
                            canvasW = width,
                            canvasH = height,
                            progress = 0f,
                            motionStyle = motionStyle,
                            segIndex = nextIndex,
                            alpha = (blend * 255).toInt(),
                            paint = bitmapPaint
                        )
                    }

                    // Bottom gradient scrim for readability
                    scrimPaint.shader = LinearGradient(
                        0f, height * 0.62f,
                        0f, height.toFloat(),
                        Color.TRANSPARENT,
                        Color.argb(215, 11, 14, 23),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(0f, height * 0.62f, width.toFloat(), height.toFloat(), scrimPaint)

                    val caption = captions.getOrNull(segIndex)?.trim().orEmpty()
                    if (caption.isNotBlank()) {
                        val maxTextW = (width * 0.84f).toInt()
                        val staticLayout = StaticLayout.Builder
                            .obtain(caption, 0, caption.length, textPaint, maxTextW)
                            .setAlignment(Layout.Alignment.ALIGN_CENTER)
                            .setLineSpacing(4f, 1.1f)
                            .setMaxLines(3)
                            .build()

                        val boxPadX = 28f
                        val boxPadY = 18f
                        val boxW = maxTextW + boxPadX * 2
                        val boxH = staticLayout.height + boxPadY * 2
                        val left = (width - boxW) / 2f
                        val top = height - boxH - (height * 0.065f)
                        val rect = RectF(left, top, left + boxW, top + boxH)

                        canvas.drawRoundRect(rect, 22f, 22f, badgePaint)
                        canvas.drawRoundRect(rect, 22f, 22f, borderPaint)

                        canvas.save()
                        canvas.translate(left + boxPadX, top + boxPadY)
                        staticLayout.draw(canvas)
                        canvas.restore()
                    }
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
                drainEncoder(endOfStream = false)
            }

            drainEncoder(endOfStream = true)
            outputFile
        } finally {
            runCatching { inputSurface?.release() }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
        }
    }

    private fun drawKenBurnsBitmap(
        canvas: Canvas,
        bitmap: Bitmap,
        canvasW: Int,
        canvasH: Int,
        progress: Float,
        motionStyle: CameraMotionStyle,
        segIndex: Int,
        alpha: Int,
        paint: Paint
    ) {
        paint.alpha = alpha
        val bmpW = bitmap.width.toFloat()
        val bmpH = bitmap.height.toFloat()
        val baseScale = max(canvasW / bmpW, canvasH / bmpH)

        val zoomFactor = when (motionStyle) {
            CameraMotionStyle.ZOOM_IN -> 1.0f + 0.14f * progress
            CameraMotionStyle.PAN_ACROSS -> 1.12f
            CameraMotionStyle.CINEMATIC_DRIFT -> 1.06f + 0.08f * progress
        }

        val scaledW = bmpW * baseScale * zoomFactor
        val scaledH = bmpH * baseScale * zoomFactor
        val extraX = max(0f, scaledW - canvasW)
        val extraY = max(0f, scaledH - canvasH)

        val dir = if (segIndex % 2 == 0) 1f else -1f
        val offsetX = when (motionStyle) {
            CameraMotionStyle.ZOOM_IN -> -extraX * 0.5f
            CameraMotionStyle.PAN_ACROSS -> {
                val p = if (dir > 0) progress else (1f - progress)
                -extraX * p
            }
            CameraMotionStyle.CINEMATIC_DRIFT -> -extraX * (0.35f + 0.3f * progress)
        }
        val offsetY = -extraY * (0.4f + 0.2f * progress)

        val dst = RectF(offsetX, offsetY, offsetX + scaledW, offsetY + scaledH)
        val src = Rect(0, 0, bitmap.width, bitmap.height)
        canvas.drawBitmap(bitmap, src, dst, paint)
    }
}
