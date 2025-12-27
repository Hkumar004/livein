package com.livein.tenant.core.utils



import android.content.Context
import android.media.*
import android.net.Uri
import androidx.core.net.toUri
import java.io.File

object VideoCompressor {

    fun compress(
        context: Context,
        inputUri: Uri,
        onSuccess: (Uri) -> Unit,
        onFailure: (Throwable) -> Unit
    ) {
        try {
            val outputFile = File(
                context.cacheDir,
                "video_${System.currentTimeMillis()}.mp4"
            )

            val extractor = MediaExtractor()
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

            val outputFormat = MediaFormat.createVideoFormat(
                MediaFormat.MIMETYPE_VIDEO_AVC,
                targetWidth,
                targetHeight
            ).apply {
                setInteger(MediaFormat.KEY_BIT_RATE, 2_000_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, 30)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
                setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                )
            }

            val encoder = MediaCodec.createEncoderByType(
                MediaFormat.MIMETYPE_VIDEO_AVC
            )
            encoder.configure(outputFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = encoder.createInputSurface()
            encoder.start()

            val muxer = MediaMuxer(
                outputFile.absolutePath,
                MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
            )

            val decoder = MediaCodec.createDecoderByType(
                inputFormat.getString(MediaFormat.KEY_MIME)!!
            )
            decoder.configure(inputFormat, inputSurface, null, 0)
            decoder.start()

            drainEncoder(encoder, muxer)

            decoder.stop()
            decoder.release()
            encoder.stop()
            encoder.release()
            muxer.stop()
            muxer.release()
            extractor.release()

            onSuccess(outputFile.toUri())

        } catch (e: Exception) {
            onFailure(e)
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

    private fun drainEncoder(
        encoder: MediaCodec,
        muxer: MediaMuxer
    ) {
        val bufferInfo = MediaCodec.BufferInfo()
        var trackIndex = -1
        var muxerStarted = false

        while (true) {
            val outputBufferId = encoder.dequeueOutputBuffer(bufferInfo, 10_000)

            when {
                outputBufferId == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (muxerStarted) break
                }

                outputBufferId == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    trackIndex = muxer.addTrack(encoder.outputFormat)
                    muxer.start()
                    muxerStarted = true
                }

                outputBufferId >= 0 -> {
                    val encodedData = encoder.getOutputBuffer(outputBufferId) ?: continue

                    if (bufferInfo.size > 0 && muxerStarted) {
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
    }
}
