package cz.promptlab.h3video.data

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import java.io.File

fun rozmerObrazku(f: File?): Pair<Int, Int> {
    if (f == null || !f.exists()) return 0 to 0
    val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    runCatching { android.graphics.BitmapFactory.decodeFile(f.absolutePath, o) }
    return maxOf(0, o.outWidth) to maxOf(0, o.outHeight)
}
