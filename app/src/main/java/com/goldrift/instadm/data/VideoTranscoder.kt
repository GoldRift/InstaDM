package com.goldrift.instadm.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface VideoTranscodePlan {
    data object PassThrough : VideoTranscodePlan
    data class Transcode(
        val targetShortEdge: Int,
        val videoBitrateBps: Int,
        val audioBitrateBps: Int,
    ) : VideoTranscodePlan

    data class TooLong(val maxDurationSeconds: Int) : VideoTranscodePlan
}

object VideoTranscodePolicy {
    const val MIN_VIDEO_BITRATE_BPS = 350_000
    const val MAX_VIDEO_BITRATE_BPS = 4_000_000
    const val AUDIO_BITRATE_BPS = 128_000
    const val LOW_AUDIO_BITRATE_BPS = 96_000
    private const val TARGET_BUDGET_RATIO = 0.88
    private const val DEFAULT_DURATION_SECONDS = 60.0

    fun plan(
        mimeType: String,
        sizeBytes: Long,
        width: Int,
        height: Int,
        durationMs: Int,
        maxBytes: Long = MediaPolicy.MAX_MEDIA_BYTES,
    ): VideoTranscodePlan {
        if (!MediaPolicy.isTranscodableVideo(mimeType)) {
            return VideoTranscodePlan.PassThrough
        }
        val fitsRaw = MediaPolicy.isAllowed(mimeType) && sizeBytes in 1..maxBytes
        if (fitsRaw) {
            return VideoTranscodePlan.PassThrough
        }

        val targetBytes = (maxBytes * TARGET_BUDGET_RATIO).toLong().coerceAtLeast(1L)
        val minTotalBps = MIN_VIDEO_BITRATE_BPS + LOW_AUDIO_BITRATE_BPS
        val maxDurationSeconds = ((targetBytes * 8L) / minTotalBps).toInt().coerceAtLeast(1)
        if (durationMs > 0 && durationMs > maxDurationSeconds * 1000L) {
            return VideoTranscodePlan.TooLong(maxDurationSeconds)
        }

        val durationSeconds = if (durationMs > 0) {
            (durationMs / 1000.0).coerceAtLeast(1.0)
        } else {
            DEFAULT_DURATION_SECONDS
        }
        val totalBps = ((targetBytes * 8.0) / durationSeconds).toLong()
        val audioBps = if (totalBps < 1_000_000L) LOW_AUDIO_BITRATE_BPS else AUDIO_BITRATE_BPS
        val videoBps = (totalBps - audioBps)
            .coerceIn(MIN_VIDEO_BITRATE_BPS.toLong(), MAX_VIDEO_BITRATE_BPS.toLong())
            .toInt()

        val resolutionCap = when {
            videoBps >= 2_500_000 -> 1080
            videoBps >= 1_000_000 -> 720
            else -> 480
        }
        val sourceShortEdge = if (width > 0 && height > 0) minOf(width, height) else 0
        val targetShortEdge = if (sourceShortEdge > 0) {
            minOf(sourceShortEdge, resolutionCap)
        } else {
            resolutionCap
        }

        return VideoTranscodePlan.Transcode(
            targetShortEdge = targetShortEdge,
            videoBitrateBps = videoBps,
            audioBitrateBps = audioBps,
        )
    }

    fun mp4FileName(originalName: String): String {
        val trimmed = originalName.trim().ifEmpty { "upload" }
        val dot = trimmed.lastIndexOf('.')
        val stem = if (dot > 0) trimmed.substring(0, dot) else trimmed
        return "$stem.mp4"
    }
}

internal data class TranscodedVideoResult(
    val width: Int,
    val height: Int,
    val durationMs: Int,
    val sizeBytes: Long,
)

internal object VideoTranscoder {
    @OptIn(UnstableApi::class)
    suspend fun transcodeToMp4(
        context: Context,
        uri: Uri,
        target: File,
        plan: VideoTranscodePlan.Transcode,
        maxBytes: Long = MediaPolicy.MAX_MEDIA_BYTES,
    ): TranscodedVideoResult? {
        withContext(Dispatchers.IO) {
            target.parentFile?.mkdirs()
            if (target.exists()) target.delete()
        }

        // Media3 Transformer requires start/cancel on a Looper thread; actual
        // decode/encode runs asynchronously on its internal worker threads.
        withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine { continuation ->
                val videoEncoderSettings = VideoEncoderSettings.Builder()
                    .setBitrate(plan.videoBitrateBps)
                    .build()
                val encoderFactory = DefaultEncoderFactory.Builder(context)
                    .setRequestedVideoEncoderSettings(videoEncoderSettings)
                    .build()

                val transformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .setEncoderFactory(encoderFactory)
                    .addListener(
                        object : Transformer.Listener {
                            override fun onCompleted(
                                composition: Composition,
                                exportResult: ExportResult,
                            ) {
                                if (continuation.isActive) {
                                    continuation.resume(Unit)
                                }
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException,
                            ) {
                                target.delete()
                                if (continuation.isActive) {
                                    continuation.resumeWithException(exportException)
                                }
                            }
                        },
                    )
                    .build()

                val editedItem = EditedMediaItem.Builder(MediaItem.fromUri(uri))
                    .setEffects(
                        Effects(
                            emptyList(),
                            listOf(Presentation.createForShortSide(plan.targetShortEdge)),
                        ),
                    )
                    .build()

                continuation.invokeOnCancellation {
                    transformer.cancel()
                    target.delete()
                }
                transformer.start(editedItem, target.absolutePath)
            }
        }

        return withContext(Dispatchers.IO) {
            val size = target.length()
            if (!target.isFile || size <= 0L || size > maxBytes) {
                target.delete()
                return@withContext null
            }
            probeOutput(target, size)
        }
    }

    private fun probeOutput(file: File, sizeBytes: Long): TranscodedVideoResult {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val rawWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val rawHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val (width, height) = if (rotation == 90 || rotation == 270) {
                rawHeight to rawWidth
            } else {
                rawWidth to rawHeight
            }
            TranscodedVideoResult(
                width = width,
                height = height,
                durationMs = durationMs,
                sizeBytes = sizeBytes,
            )
        } catch (_: Exception) {
            TranscodedVideoResult(width = 0, height = 0, durationMs = 0, sizeBytes = sizeBytes)
        } finally {
            runCatching { retriever.release() }
        }
    }
}
