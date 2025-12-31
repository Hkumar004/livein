package com.livein.tenant.core.utils

import android.content.Context
import android.media.*
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object VideoCompressor {

    private const val TAG = "VideoCompressor"
    private const val TIMEOUT_USEC = 10000L
    private const val MAX_ITERATIONS = 10000 // Prevent infinite loops

    /**
     * Compress video on background thread using coroutines
     * @return Uri of compressed video file
     * @throws Exception if compression fails
     */
    suspend fun compress(
        context: Context,
        inputUri: Uri,
        onProgress: ((Int) -> Unit)? = null
    ): Uri = withContext(Dispatchers.IO) {
        var extractor: MediaExtractor? = null
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var inputSurface: android.view.Surface? = null

        try {
            val outputFile = File(
                context.cacheDir,
                "video_${System.currentTimeMillis()}.mp4"
            )

            extractor = MediaExtractor()
            extractor.setDataSource(context, inputUri, null)

            val videoTrackIndex = selectVideoTrack(extractor)
                ?: throw IllegalStateException("No video track found")

            extractor.selectTrack(videoTrackIndex)
            val inputFormat = extractor.getTrackFormat(videoTrackIndex)

            val width = inputFormat.getInteger(MediaFormat.KEY_WIDTH)
            val height = inputFormat.getInteger(MediaFormat.KEY_HEIGHT)

            // Scale down to 720p max
            val targetWidth: Int
            val targetHeight: Int
            if (width >= height) {
                targetWidth = 1280
                targetHeight = (height * 1280f / width).toInt()
            } else {
                targetHeight = 1280
                targetWidth = (width * 1280f / height).toInt()
            }

            // Ensure dimensions are even (required for some codecs)
            val finalWidth = targetWidth and 0xFFFFFFFE.toInt()
            val finalHeight = targetHeight and 0xFFFFFFFE.toInt()

            val outputFormat = MediaFormat.createVideoFormat(
                MediaFormat.MIMETYPE_VIDEO_AVC,
                finalWidth,
                finalHeight
            ).apply {
                setInteger(MediaFormat.KEY_BIT_RATE, 2_000_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, 30)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
                setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                )
            }

            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(outputFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = encoder.createInputSurface()
            encoder.start()

            muxer = MediaMuxer(
                outputFile.absolutePath,
                MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
            )

            val mimeType = inputFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalStateException("No MIME type found")

            decoder = MediaCodec.createDecoderByType(mimeType)
            decoder.configure(inputFormat, inputSurface, null, 0)
            decoder.start()

            // Process video frames
            var muxerStarted = false
            var videoTrackIndexMuxer = -1
            val bufferInfo = MediaCodec.BufferInfo()
            var inputEOS = false
            var outputEOS = false
            var encoderEOSSignaled = false
            var iterationCount = 0
            var lastProgressUpdate = 0L
            val progressUpdateInterval = 500L // Update progress every 500ms

            // Get video duration for progress calculation
            var videoDurationUs = 0L
            var lastPresentationTimeUs = 0L
            try {
                val retriever = MediaMetadataRetriever()
                retriever.setDataSource(context, inputUri)
                val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                retriever.release()
                videoDurationUs = (durationStr?.toLongOrNull() ?: 0L) * 1000 // Convert ms to microseconds
                Log.d(TAG, "Video duration: ${videoDurationUs / 1000}ms")
            } catch (e: Exception) {
                Log.w(TAG, "Could not get video duration for progress", e)
                videoDurationUs = 0L
            }

            while (!outputEOS && iterationCount < MAX_ITERATIONS) {
                iterationCount++
                
                // Update progress periodically during compression
                val currentTime = System.currentTimeMillis()
                if (onProgress != null && currentTime - lastProgressUpdate > progressUpdateInterval) {
                    // Estimate progress based on presentation time or iterations
                    val estimatedProgress: Int = if (videoDurationUs > 0 && lastPresentationTimeUs > 0) {
                        ((lastPresentationTimeUs * 90L) / videoDurationUs).toInt().coerceAtMost(90) // Cap at 90% until done
                    } else if (MAX_ITERATIONS > 0) {
                        // Fallback: estimate based on iterations (very rough)
                        ((iterationCount * 80) / MAX_ITERATIONS).coerceAtMost(80) // Cap at 80% until done
                    } else {
                        5 // Show some progress
                    }
                    onProgress(estimatedProgress)
                    lastProgressUpdate = currentTime
                    if (estimatedProgress > 0) {
                        Log.d(TAG, "Compression progress: $estimatedProgress% (time: ${lastPresentationTimeUs / 1000}ms/${videoDurationUs / 1000}ms, iterations: $iterationCount)")
                    }
                }
                // Feed decoder with input
                if (!inputEOS) {
                    val inputBufferId = decoder.dequeueInputBuffer(TIMEOUT_USEC)
                    if (inputBufferId >= 0) {
                        val inputBuffer = decoder.getInputBuffer(inputBufferId)
                        if (inputBuffer != null) {
                            val sampleSize = extractor.readSampleData(inputBuffer, 0)
                            
                            if (sampleSize < 0) {
                                decoder.queueInputBuffer(
                                    inputBufferId, 0, 0, 0,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputEOS = true
                            } else {
                                val presentationTimeUs = extractor.sampleTime
                                lastPresentationTimeUs = presentationTimeUs // Track for progress
                                decoder.queueInputBuffer(
                                    inputBufferId, 0, sampleSize, presentationTimeUs, 0
                                )
                                extractor.advance()
                            }
                        }
                    }
                }

                // Drain decoder output (feeds encoder through surface)
                var decoderOutputBufferId = decoder.dequeueOutputBuffer(bufferInfo, TIMEOUT_USEC)
                when {
                    decoderOutputBufferId == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        // No output available yet - continue to encoder
                    }
                    decoderOutputBufferId == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        // Format changed, but we don't need to handle this for decoder
                    }
                    decoderOutputBufferId >= 0 -> {
                        val doRender = bufferInfo.size > 0
                        decoder.releaseOutputBuffer(decoderOutputBufferId, doRender)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            // Decoder is done - signal encoder (only once)
                            if (!encoderEOSSignaled) {
                                encoder.signalEndOfInputStream()
                                encoderEOSSignaled = true
                            }
                        }
                    }
                }

                // Drain encoder output
                var encoderOutputBufferId = encoder.dequeueOutputBuffer(bufferInfo, 0)
                when {
                    encoderOutputBufferId == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        // No output available yet
                    }
                    encoderOutputBufferId == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (!muxerStarted) {
                            videoTrackIndexMuxer = muxer.addTrack(encoder.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                    encoderOutputBufferId >= 0 -> {
                        val encodedData = encoder.getOutputBuffer(encoderOutputBufferId)
                        if (encodedData != null && bufferInfo.size > 0 && muxerStarted) {
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(videoTrackIndexMuxer, encodedData, bufferInfo)
                        }

                        encoder.releaseOutputBuffer(encoderOutputBufferId, false)

                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputEOS = true
                        }
                    }
                }
            }

            if (iterationCount >= MAX_ITERATIONS) {
                throw IllegalStateException("Video compression timeout: exceeded maximum iterations")
            }

            // Signal end of input stream if not already signaled
            if (!encoderEOSSignaled) {
                encoder.signalEndOfInputStream()
                encoderEOSSignaled = true
            }
            
            // Drain remaining encoder output
            var drainIterations = 0
            while (drainIterations < MAX_ITERATIONS) {
                drainIterations++
                val encoderOutputBufferId = encoder.dequeueOutputBuffer(bufferInfo, TIMEOUT_USEC)
                when {
                    encoderOutputBufferId == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        // Check if we've been draining for too long
                        if (drainIterations > 100) {
                            Log.w(TAG, "Encoder drain timeout, forcing completion")
                            break
                        }
                        // Continue trying
                        continue
                    }
                    encoderOutputBufferId >= 0 -> {
                        val encodedData = encoder.getOutputBuffer(encoderOutputBufferId)
                        if (encodedData != null && bufferInfo.size > 0 && muxerStarted) {
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(videoTrackIndexMuxer, encodedData, bufferInfo)
                        }
                        encoder.releaseOutputBuffer(encoderOutputBufferId, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            break
                        }
                    }
                }
            }

            if (drainIterations >= MAX_ITERATIONS) {
                Log.w(TAG, "Encoder drain exceeded max iterations, but continuing")
            }

            // Signal compression complete
            onProgress?.invoke(100)
            Log.d(TAG, "Video compression completed successfully: ${outputFile.absolutePath}")

            // Cleanup
            decoder.stop()
            decoder.release()
            encoder.stop()
            encoder.release()
            inputSurface?.release()
            muxer.stop()
            muxer.release()
            extractor.release()

            Log.d(TAG, "Video compression successful: ${outputFile.absolutePath}")
            outputFile.toUri()
        } catch (e: Exception) {
            Log.e(TAG, "Video compression failed", e)
            // Cleanup on error
            decoder?.stop()
            decoder?.release()
            encoder?.stop()
            encoder?.release()
            inputSurface?.release()
            muxer?.stop()
            muxer?.release()
            extractor?.release()
            throw e
        }
    }

    private fun selectVideoTrack(extractor: MediaExtractor): Int? {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("video/")) return i
        }
        return null
    }
}
