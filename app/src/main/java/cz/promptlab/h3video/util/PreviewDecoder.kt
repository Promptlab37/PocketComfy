package cz.promptlab.h3video.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.media.MediaDataSource
import android.media.MediaMetadataRetriever
import android.os.Build
import java.nio.ByteBuffer

sealed interface Preview {

    data class Frames(val frames: List<Bitmap>, val fps: Int) : Preview

    data class Animated(val drawable: Drawable) : Preview
}

object PreviewDecoder {

    private const val MAX_FRAMES = 24

    fun decode(raw: ByteArray, mime: String?, fps: Int): Preview? {
        val safeFps = fps.coerceIn(1, 30)

        if (mime.equals("video/mp4", ignoreCase = true)) {
            val frames = videoFrames(raw)
            if (frames.isNotEmpty()) return Preview.Frames(frames, safeFps)
            return null
        }

        if (mime.equals("image/webp", ignoreCase = true) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
        ) {
            animated(raw)?.let { return it }
        }

        val single = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return null
        return Preview.Frames(listOf(single), safeFps)
    }

    private fun videoFrames(raw: ByteArray): List<Bitmap> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(ByteArraySource(raw))
            val count = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)
                ?.toIntOrNull() ?: 0
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && count > 1 ->
                    retriever.getFramesAtIndex(0, minOf(count, MAX_FRAMES))

                else -> listOfNotNull(retriever.getFrameAtTime(0))
            }
        } catch (_: Exception) {
            emptyList()
        } finally {
            runCatching { retriever.release() }
        }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.P)
    private fun animated(raw: ByteArray): Preview.Animated? = try {
        val source = ImageDecoder.createSource(ByteBuffer.wrap(raw))
        when (val drawable = ImageDecoder.decodeDrawable(source)) {
            is AnimatedImageDrawable -> {
                drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                Preview.Animated(drawable)
            }
            else -> null
        }
    } catch (_: Exception) {
        null
    }

    private class ByteArraySource(private val data: ByteArray) : MediaDataSource() {
        override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
            if (position >= data.size) return -1
            val length = minOf(size.toLong(), data.size - position).toInt()
            System.arraycopy(data, position.toInt(), buffer, offset, length)
            return length
        }

        override fun getSize(): Long = data.size.toLong()
        override fun close() {}
    }
}
