package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.R
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

private const val TAG = "AudioDecoder"

data class DecodedAudioBuffer(
    val stereoPcm: ShortArray,
    val sampleRate: Int = 44100
) {
    val frameCount: Int get() = stereoPcm.size / 2
    val durationMs: Long get() = (frameCount * 1000L) / sampleRate.coerceAtLeast(1)
}

object AudioDecoder {

    /**
     * Reads metadata from a user-selected SAF audio URI (zero storage permissions required).
     */
    fun extractTrackMetadata(context: Context, uri: Uri): AudioTrackItem {
        var title = queryDisplayName(context, uri)?.substringBeforeLast('.') ?: "Imported Audio"
        var artist = "Local Library"
        var album = "Device Audio"
        var genre = "Custom Audio"
        var durationMs = 180_000L

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }?.let { title = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }?.let { artist = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() }?.let { album = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                ?.takeIf { it.isNotBlank() }?.let { genre = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.takeIf { it > 0L }?.let { durationMs = it }
        } catch (e: Exception) {
            Log.w(TAG, "Metadata extraction fallback for $uri", e)
        } finally {
            runCatching { retriever.release() }
        }

        val covers = listOf(
            R.drawable.img_cover_midnight_1796547672439,
            R.drawable.img_cover_velvet_1796547684682,
            R.drawable.img_cover_neon_1796547673737,
            R.drawable.img_cover_ethereal_1796547674967
        )
        val palette = listOf(
            0xFF4CEBFFL to 0xFF8C5EFFL,
            0xFFFFB86BL to 0xFFD96BFFL,
            0xFFFF4FD8L to 0xFF2CEEF0L,
            0xFF64FFDAL to 0xFF7B9CFFL
        )
        val idx = (title.hashCode() and 0x7FFFFFFF) % covers.size
        return AudioTrackItem(
            id = "imported_${System.currentTimeMillis()}_${idx}",
            title = title,
            artist = artist,
            album = album,
            genre = genre,
            bpm = 110,
            musicalKey = "Auto",
            durationMs = durationMs,
            coverResId = covers[idx],
            accentHex = palette[idx].first,
            secondaryHex = palette[idx].second,
            contentUri = uri.toString(),
            isSynthesizedDemo = false
        )
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }

    /**
     * Loads a stereo 16-bit PCM buffer from either a local WAV file or any Android audio URI
     * decoded via MediaExtractor + MediaCodec.
     */
    fun decodeTrackToStereoPcm(context: Context, track: AudioTrackItem): DecodedAudioBuffer? {
        if (!track.filePath.isNullOrBlank()) {
            val file = File(track.filePath)
            if (file.exists()) {
                if (file.name.endsWith(".wav", ignoreCase = true)) {
                    readWavFile(file)?.let { return it }
                }
                return decodeWithMediaCodec(context, Uri.fromFile(file))
            }
        }
        if (!track.contentUri.isNullOrBlank()) {
            return decodeWithMediaCodec(context, Uri.parse(track.contentUri))
        }
        return null
    }

    private fun readWavFile(file: File): DecodedAudioBuffer? {
        return try {
            val bytes = FileInputStream(file).use { it.readBytes() }
            if (bytes.size < 44) return null
            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val channels = bb.getShort(22).toInt().coerceIn(1, 2)
            val sampleRate = bb.getInt(24).coerceIn(8000, 96000)

            // Locate "data" chunk reliably
            var offset = 12
            var dataOffset = 44
            var dataSize = bytes.size - 44
            while (offset + 8 <= bytes.size) {
                val id = String(bytes, offset, 4, Charsets.US_ASCII)
                val size = bb.getInt(offset + 4)
                if (id == "data") {
                    dataOffset = offset + 8
                    dataSize = min(size, bytes.size - dataOffset)
                    break
                }
                offset += 8 + size.coerceAtLeast(0)
            }

            val sampleCount = dataSize / 2
            val raw = ShortArray(sampleCount)
            val dataBuf = ByteBuffer.wrap(bytes, dataOffset, dataSize).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until sampleCount) {
                raw[i] = dataBuf.short
            }
            val stereo = if (channels == 1) {
                ShortArray(sampleCount * 2).also { s ->
                    for (i in 0 until sampleCount) {
                        s[i * 2] = raw[i]
                        s[i * 2 + 1] = raw[i]
                    }
                }
            } else {
                raw
            }
            DecodedAudioBuffer(stereo, sampleRate)
        } catch (e: Exception) {
            Log.e(TAG, "Failed reading WAV ${file.absolutePath}", e)
            null
        }
    }

    private fun decodeWithMediaCodec(context: Context, uri: Uri): DecodedAudioBuffer? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIdx = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIdx = i
                    format = f
                    break
                }
            }
            if (audioTrackIdx < 0 || format == null) return null

            extractor.selectTrack(audioTrackIdx)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            var sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else {
                44100
            }
            var channelCount = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else {
                2
            }

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            // Cap decode at 3.5 minutes stereo PCM to keep memory safe on all devices
            val maxStereoShorts = 44100 * 2 * 210
            val chunks = ArrayList<ShortArray>()
            var totalShorts = 0
            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone && totalShorts < maxStereoShorts) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val read = extractor.readSampleData(inBuf, 0)
                            if (read < 0) {
                                codec.queueInputBuffer(
                                    inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, read, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                when {
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val shortCount = bufferInfo.size / 2
                            val temp = ShortArray(shortCount)
                            outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(temp)

                            val stereoChunk = when {
                                channelCount == 1 -> ShortArray(shortCount * 2).also { s ->
                                    for (i in 0 until shortCount) {
                                        s[i * 2] = temp[i]
                                        s[i * 2 + 1] = temp[i]
                                    }
                                }
                                channelCount == 2 -> temp
                                else -> {
                                    val frames = shortCount / channelCount
                                    ShortArray(frames * 2).also { s ->
                                        for (f in 0 until frames) {
                                            s[f * 2] = temp[f * channelCount]
                                            s[f * 2 + 1] = temp[f * channelCount + 1]
                                        }
                                    }
                                }
                            }
                            chunks.add(stereoChunk)
                            totalShorts += stereoChunk.size
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val newFmt = codec.outputFormat
                        if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channelCount = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                    }
                }
            }

            if (totalShorts == 0) return null
            val merged = ShortArray(totalShorts)
            var pos = 0
            for (c in chunks) {
                System.arraycopy(c, 0, merged, pos, c.size)
                pos += c.size
            }
            return DecodedAudioBuffer(merged, sampleRate)
        } catch (e: Exception) {
            Log.e(TAG, "MediaCodec decode failed for $uri", e)
            return null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }
}
