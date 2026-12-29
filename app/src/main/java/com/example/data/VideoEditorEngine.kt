package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.content.res.ResourcesCompat
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.R
import com.example.model.MusicTrackPreset
import com.example.model.VideoEditConfig
import com.example.model.VideoFilterPreset
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

private const val TAG = "VideoEditorEngine"

object VideoEditorEngine {

    @OptIn(UnstableApi::class)
    fun buildFilterEffects(preset: VideoFilterPreset): List<Effect> {
        return when (preset) {
            VideoFilterPreset.ORIGINAL -> emptyList()
            VideoFilterPreset.NEON_CYBER -> listOf(
                Contrast(0.22f),
                HslAdjustment.Builder()
                    .adjustSaturation(28f)
                    .adjustHue(-12f)
                    .build(),
                RgbAdjustment.Builder()
                    .setRedScale(0.95f)
                    .setGreenScale(1.08f)
                    .setBlueScale(1.22f)
                    .build()
            )
            VideoFilterPreset.CINEMA_WARM -> listOf(
                Contrast(0.18f),
                Brightness(-0.04f),
                HslAdjustment.Builder()
                    .adjustSaturation(15f)
                    .build(),
                RgbAdjustment.Builder()
                    .setRedScale(1.16f)
                    .setGreenScale(1.03f)
                    .setBlueScale(0.84f)
                    .build()
            )
            VideoFilterPreset.MAGENTA_PULSE -> listOf(
                Contrast(0.2f),
                HslAdjustment.Builder()
                    .adjustSaturation(25f)
                    .build(),
                RgbAdjustment.Builder()
                    .setRedScale(1.22f)
                    .setGreenScale(0.88f)
                    .setBlueScale(1.14f)
                    .build()
            )
            VideoFilterPreset.NOIR_BW -> listOf(
                HslAdjustment.Builder()
                    .adjustSaturation(-100f)
                    .build(),
                Contrast(0.32f),
                Brightness(-0.03f)
            )
            VideoFilterPreset.NIGHT_GLOW -> listOf(
                Brightness(-0.06f),
                Contrast(0.25f),
                RgbAdjustment.Builder()
                    .setRedScale(1.06f)
                    .setGreenScale(0.92f)
                    .setBlueScale(1.25f)
                    .build()
            )
        }
    }

    @OptIn(UnstableApi::class)
    fun buildPreviewAndExportEffects(
        context: Context,
        config: VideoEditConfig
    ): List<Effect> {
        val list = mutableListOf<Effect>()
        if (config.rotationDegrees != 0) {
            list += ScaleAndRotateTransformation.Builder()
                .setRotationDegrees(config.rotationDegrees.toFloat())
                .build()
        }
        list += buildFilterEffects(config.filterPreset)

        val badgeText = buildString {
            if (config.stickerEmoji.isNotBlank()) append(config.stickerEmoji).append(" ")
            if (config.overlayText.isNotBlank()) append(config.overlayText.trim())
        }.trim()

        if (badgeText.isNotEmpty()) {
            val bitmap = renderOverlayBadgeBitmap(context, badgeText, config.overlayColorHex)
            val overlay = BitmapOverlay.createStaticBitmapOverlay(
                bitmap,
                StaticOverlaySettings.Builder()
                    .setOverlayFrameAnchor(0f, 0f)
                    .setBackgroundFrameAnchor(0f, -0.58f)
                    .build()
            )
            list += OverlayEffect(listOf(overlay))
        }
        return list
    }

    private fun renderOverlayBadgeBitmap(
        context: Context,
        text: String,
        accentColorHex: Long
    ): Bitmap {
        val typeface = try {
            ResourcesCompat.getFont(context, R.font.cairo) ?: Typeface.DEFAULT_BOLD
        } catch (_: Exception) {
            Typeface.DEFAULT_BOLD
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 42f
            this.typeface = typeface
            textAlign = Paint.Align.CENTER
        }
        val textWidth = textPaint.measureText(text).coerceAtLeast(120f)
        val fm = textPaint.fontMetrics
        val textHeight = fm.descent - fm.ascent

        val padH = 44f
        val padV = 22f
        val width = (textWidth + padH * 2).toInt().coerceIn(200, 920)
        val height = (textHeight + padV * 2).toInt().coerceIn(84, 240)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 14, 15, 26)
            style = Paint.Style.FILL
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColorHex.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        val rect = RectF(4f, 4f, width - 4f, height - 4f)
        canvas.drawRoundRect(rect, 32f, 32f, bgPaint)
        canvas.drawRoundRect(rect, 32f, 32f, strokePaint)

        val centerY = height / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(text, width / 2f, centerY, textPaint)
        return bitmap
    }

    suspend fun extractVideoInfoAndThumbnail(
        context: Context,
        uriString: String
    ): Pair<Long, Bitmap?> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "http" || uri.scheme == "https") {
                retriever.setDataSource(uriString, emptyMap())
            } else {
                retriever.setDataSource(context, uri)
            }
            val durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 15_000L
            val frame = retriever.getFrameAtTime(
                500_000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            )
            val scaled = frame?.let {
                val targetW = 240
                val targetH = ((it.height.toFloat() / it.width.coerceAtLeast(1)) * targetW)
                    .toInt().coerceIn(180, 440)
                Bitmap.createScaledBitmap(it, targetW, targetH, true)
            }
            durationMs to scaled
        } catch (e: Exception) {
            Log.w(TAG, "Failed extracting metadata for $uriString: ${e.message}")
            15_000L to null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    fun bitmapToBase64Thumbnail(bitmap: Bitmap?): String {
        if (bitmap == null) return ""
        return try {
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 70, stream)
            val bytes = stream.toByteArray()
            if (bytes.size > 90_000) return ""
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            ""
        }
    }

    suspend fun ensureMusicWavFile(
        context: Context,
        track: MusicTrackPreset
    ): File? = withContext(Dispatchers.IO) {
        if (track == MusicTrackPreset.NONE) return@withContext null
        val musicDir = File(context.filesDir, "music").apply { mkdirs() }
        val outFile = File(musicDir, "${track.name.lowercase()}.wav")
        if (outFile.exists() && outFile.length() > 1024L) {
            return@withContext outFile
        }

        val sampleRate = 22050
        val durationSec = 12
        val totalSamples = sampleRate * durationSec
        val pcmBytes = ByteArray(totalSamples * 2)
        val beatSamples = (sampleRate * 60.0 / track.bpm.coerceAtLeast(60)).toInt()

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val beatPos = (i % beatSamples).toDouble() / beatSamples
            val envelope = (1.0 - beatPos).let { it * it }
            val step = (i / beatSamples) % 4
            val ratio = when (step) {
                0 -> 1.0
                1 -> 1.25
                2 -> 1.5
                else -> 1.125
            }
            val tone = sin(2.0 * PI * (track.baseFreqHz * ratio) * t)
            val subBass = sin(2.0 * PI * (track.baseFreqHz * 0.5) * t)
            val sampleVal = ((tone * 0.45 + subBass * 0.35) * envelope * 14000.0).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            pcmBytes[i * 2] = (sampleVal and 0xFF).toByte()
            pcmBytes[i * 2 + 1] = ((sampleVal shr 8) and 0xFF).toByte()
        }

        FileOutputStream(outFile).use { fos ->
            val dataSize = pcmBytes.size
            val chunkSize = 36 + dataSize
            val header = byteArrayOf(
                'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
                (chunkSize and 0xff).toByte(),
                ((chunkSize shr 8) and 0xff).toByte(),
                ((chunkSize shr 16) and 0xff).toByte(),
                ((chunkSize shr 24) and 0xff).toByte(),
                'W'.code.toByte(), 'A'.code.toByte(), 'V'.code.toByte(), 'E'.code.toByte(),
                'f'.code.toByte(), 'm'.code.toByte(), 't'.code.toByte(), ' '.code.toByte(),
                16, 0, 0, 0,
                1, 0,
                1, 0,
                (sampleRate and 0xff).toByte(),
                ((sampleRate shr 8) and 0xff).toByte(),
                ((sampleRate shr 16) and 0xff).toByte(),
                ((sampleRate shr 24) and 0xff).toByte(),
                ((sampleRate * 2) and 0xff).toByte(),
                (((sampleRate * 2) shr 8) and 0xff).toByte(),
                (((sampleRate * 2) shr 16) and 0xff).toByte(),
                (((sampleRate * 2) shr 24) and 0xff).toByte(),
                2, 0,
                16, 0,
                'd'.code.toByte(), 'a'.code.toByte(), 't'.code.toByte(), 'a'.code.toByte(),
                (dataSize and 0xff).toByte(),
                ((dataSize shr 8) and 0xff).toByte(),
                ((dataSize shr 16) and 0xff).toByte(),
                ((dataSize shr 24) and 0xff).toByte()
            )
            fos.write(header)
            fos.write(pcmBytes)
        }
        outFile
    }

    @OptIn(UnstableApi::class)
    suspend fun exportEditedVideo(
        context: Context,
        config: VideoEditConfig,
        onProgress: (Float) -> Unit
    ): Result<File> {
        val musicFile = ensureMusicWavFile(context, config.musicTrack)
        val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
        val outputFile = File(exportsDir, "nabd_${System.currentTimeMillis()}.mp4")
        if (outputFile.exists()) outputFile.delete()

        val mainHandler = Handler(Looper.getMainLooper())

        return suspendCancellableCoroutine { continuation ->
            mainHandler.post {
                try {
                    val safeStart = config.trimStartMs.coerceAtLeast(0L)
                    val safeEnd = config.trimEndMs.coerceAtLeast(safeStart + 1000L)

                    val mediaItem = MediaItem.Builder()
                        .setUri(Uri.parse(config.sourceUri))
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(safeStart)
                                .setEndPositionMs(safeEnd)
                                .build()
                        )
                        .build()

                    val videoEffects = buildPreviewAndExportEffects(context, config)
                    val editedVideoItem = EditedMediaItem.Builder(mediaItem)
                        .setRemoveAudio(config.muteOriginalAudio || musicFile != null)
                        .setEffects(Effects(emptyList(), videoEffects))
                        .build()

                    val videoSequence = EditedMediaItemSequence.Builder(editedVideoItem).build()

                    val sequences = mutableListOf(videoSequence)
                    if (musicFile != null) {
                        val audioMediaItem = MediaItem.fromUri(Uri.fromFile(musicFile))
                        val editedAudio = EditedMediaItem.Builder(audioMediaItem)
                            .setRemoveVideo(true)
                            .build()
                        sequences += EditedMediaItemSequence.Builder(editedAudio)
                            .setIsLooping(true)
                            .build()
                    }

                    val composition = Composition.Builder(sequences).build()
                    var finished = false
                    val progressHolder = ProgressHolder()
                    lateinit var transformer: Transformer

                    val progressRunnable = object : Runnable {
                        override fun run() {
                            if (finished) return
                            val state = transformer.getProgress(progressHolder)
                            if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                                onProgress((progressHolder.progress / 100f).coerceIn(0f, 0.99f))
                            }
                            if (!finished && state != Transformer.PROGRESS_STATE_NOT_STARTED) {
                                mainHandler.postDelayed(this, 200L)
                            }
                        }
                    }

                    transformer = Transformer.Builder(context)
                        .addListener(object : Transformer.Listener {
                            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                finished = true
                                onProgress(1f)
                                if (continuation.isActive) {
                                    continuation.resume(Result.success(outputFile))
                                }
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException
                            ) {
                                finished = true
                                Log.e(TAG, "Media3 Transformer export error", exportException)
                                if (continuation.isActive) {
                                    continuation.resume(Result.failure(exportException))
                                }
                            }
                        })
                        .build()

                    continuation.invokeOnCancellation {
                        finished = true
                        mainHandler.post {
                            try {
                                transformer.cancel()
                            } catch (_: Exception) {
                            }
                        }
                    }

                    transformer.start(composition, outputFile.absolutePath)
                    mainHandler.postDelayed(progressRunnable, 200L)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed starting Transformer", e)
                    if (continuation.isActive) {
                        continuation.resume(Result.failure(e))
                    }
                }
            }
        }
    }
}
