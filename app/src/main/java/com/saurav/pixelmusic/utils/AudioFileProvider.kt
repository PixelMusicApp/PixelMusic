package com.saurav.pixelmusic.utils

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer

object AudioFileProvider {

    private const val TIMEOUT_US = 1000L

    suspend fun getWavFile(context: Context, uri: Uri): Result<File> = withContext(Dispatchers.IO) {
        var extractor: MediaExtractor? = null
        var decoder: MediaCodec? = null
        var fileOutputStream: FileOutputStream? = null
        var tempWavFile: File? = null

        try {
                extractor = MediaExtractor().apply { setDataSource(context, uri, null) }
                val trackIndex = findAudioTrack(extractor)
                if (trackIndex == -1) {
                    error("No audio track found.")
                }
                extractor.selectTrack(trackIndex)
                val format = extractor.getTrackFormat(trackIndex)

                val mime = format.getString(MediaFormat.KEY_MIME) ?: error("MIME type not found.")
                decoder = MediaCodec.createDecoderByType(mime).apply {
                    configure(format, null, null, 0)
                    start()
                }

                tempWavFile = File.createTempFile("input_mono", ".wav", context.cacheDir)
                fileOutputStream = FileOutputStream(tempWavFile)
                val wavHeader = WavHeader(0, 0, 0, 0, 1)
                fileOutputStream.write(wavHeader.asByteArray())

                var totalBytesWritten = 0
                val bufferInfo = MediaCodec.BufferInfo()
                var isEndOfStream = false
                var channelCount = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                } else {
                    2
                }
                var sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                } else {
                    44100
                }

                while (!isEndOfStream) {
                    currentCoroutineContext().ensureActive()
                    val inputBufferIndex = decoder.dequeueInputBuffer(TIMEOUT_US)
                    if (inputBufferIndex >= 0) {
                        val inputBuffer = decoder.getInputBuffer(inputBufferIndex)
                        if (inputBuffer == null) {
                            Log.w("AudioFileProvider", "Decoder input buffer was null, ending decode early")
                            decoder.queueInputBuffer(inputBufferIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            isEndOfStream = true
                            continue
                        }
                        val sampleSize = extractor.readSampleData(inputBuffer, 0)
                        if (sampleSize < 0) {
                            decoder.queueInputBuffer(inputBufferIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            isEndOfStream = true
                        } else {
                            decoder.queueInputBuffer(inputBufferIndex, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }

                    var outputBufferIndex = decoder.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                    while (outputBufferIndex >= 0 || outputBufferIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        if (outputBufferIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                            val outFmt = decoder.outputFormat
                            if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                channelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                            }
                            if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            outputBufferIndex = decoder.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                            continue
                        }
                        val outputBuffer = decoder.getOutputBuffer(outputBufferIndex)
                        if (outputBuffer == null || bufferInfo.size <= 0) {
                            decoder.releaseOutputBuffer(outputBufferIndex, false)
                            outputBufferIndex = decoder.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                            continue
                        }
                        outputBuffer.position(bufferInfo.offset)
                        outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                        val chunk = ByteArray(bufferInfo.size)
                        outputBuffer.get(chunk)

                        val monoChunk = pcm16ToMono(chunk, channelCount)
                        if (monoChunk.isNotEmpty()) {
                            fileOutputStream.write(monoChunk)
                            totalBytesWritten += monoChunk.size
                        }

                        decoder.releaseOutputBuffer(outputBufferIndex, false)
                        outputBufferIndex = decoder.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                    }
                }

                fileOutputStream.close()
                fileOutputStream = null
                val finalHeader = WavHeader(
                    fileSize = totalBytesWritten + 36,
                    subchunk2Size = totalBytesWritten,
                    sampleRate = sampleRate,
                    bitsPerSample = 16,
                    numChannels = 1
                )
                finalHeader.updateHeader(tempWavFile)

                Log.d("AudioFileProvider", "Mono WAV file created at: ${tempWavFile.absolutePath}")
                Result.success(tempWavFile)
            } catch (e: CancellationException) {
                tempWavFile?.takeIf { it.exists() }?.delete()
                throw e
            } catch (e: Throwable) {
                tempWavFile?.takeIf { it.exists() }?.delete()
                Result.failure(e)
            } finally {
                runCatching { fileOutputStream?.close() }
                runCatching { decoder?.stop(); decoder?.release() }
                runCatching { extractor?.release() }
            }
    }

    private fun findAudioTrack(extractor: MediaExtractor): Int {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            if (format.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                return i
            }
        }
        return -1
    }

    // Downmixes 16-bit little-endian PCM of arbitrary channel count to mono without out-of-bounds reads
    private fun pcm16ToMono(pcm: ByteArray, channels: Int): ByteArray {
        val safeChannels = channels.coerceAtLeast(1)
        if (safeChannels == 1) {
            val alignedSize = pcm.size and 1.inv()
            return if (alignedSize == pcm.size) pcm else pcm.copyOf(alignedSize)
        }
        val frameBytes = safeChannels * 2
        val frameCount = pcm.size / frameBytes
        if (frameCount <= 0) return ByteArray(0)
        val monoPcm = ByteArray(frameCount * 2)
        var srcIndex = 0
        var dstIndex = 0
        for (frame in 0 until frameCount) {
            var sum = 0
            for (ch in 0 until safeChannels) {
                val sample = ((pcm[srcIndex].toInt() and 0xFF) or (pcm[srcIndex + 1].toInt() shl 8)).toShort()
                sum += sample.toInt()
                srcIndex += 2
            }
            val avg = (sum / safeChannels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            monoPcm[dstIndex] = (avg and 0xFF).toByte()
            monoPcm[dstIndex + 1] = (avg shr 8 and 0xFF).toByte()
            dstIndex += 2
        }
        return monoPcm
    }
}
