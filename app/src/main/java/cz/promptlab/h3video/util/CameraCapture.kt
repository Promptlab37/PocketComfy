package cz.promptlab.h3video.util

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

object CameraCapture {

    private const val DIR = "fotky"

    private const val KEEP_MS = 24L * 60 * 60 * 1000

    fun newPhotoUri(ctx: Context): Uri? = runCatching {
        val dir = File(ctx.cacheDir, DIR).apply { mkdirs() }
        cleanUp(dir)
        val file = File(dir, "foto_${cz.promptlab.h3video.util.jedinecnyCas()}.jpg")
        FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
    }.getOrNull()

    private fun cleanUp(dir: File) {
        val limit = System.currentTimeMillis() - KEEP_MS
        dir.listFiles()?.forEach { if (it.lastModified() < limit) it.delete() }
    }
}
