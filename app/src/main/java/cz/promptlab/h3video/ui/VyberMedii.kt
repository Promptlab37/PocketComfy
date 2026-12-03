package cz.promptlab.h3video.ui

import android.content.Context
import android.content.Intent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia

object VyberFotek {
    @Volatile var zeSouboru: Boolean = false

    @Volatile var hledatNaInternetu: Boolean = true
}

private fun sVolbou(input: PickVisualMediaRequest): Boolean =
    VyberFotek.hledatNaInternetu && input.mediaType is PickVisualMedia.ImageOnly

private fun typy(input: PickVisualMediaRequest): Array<String> = when (val t = input.mediaType) {
    is PickVisualMedia.ImageOnly -> arrayOf("image/*")
    is PickVisualMedia.VideoOnly -> arrayOf("video/*")
    is PickVisualMedia.SingleMimeType -> arrayOf(t.mimeType)
    else -> arrayOf("image/*", "video/*")
}

private fun dokument(input: PickVisualMediaRequest, vice: Boolean): Intent {
    val t = typy(input)
    return Intent(Intent.ACTION_OPEN_DOCUMENT)
        .addCategory(Intent.CATEGORY_OPENABLE)
        .setType(if (t.size == 1) t[0] else "*/*")
        .apply {
            if (t.size > 1) putExtra(Intent.EXTRA_MIME_TYPES, t)
            if (vice) putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
}

class VyberMedii : PickVisualMedia() {
    override fun createIntent(context: Context, input: PickVisualMediaRequest): Intent {
        val zdroj = if (VyberFotek.zeSouboru) dokument(input, vice = false)
        else super.createIntent(context, input)
        return if (sVolbou(input)) VyberObrazkuActivity.intent(context, zdroj, max = 1) else zdroj
    }
}

class VyberViceMedii(private val max: Int) : PickMultipleVisualMedia(max) {
    override fun createIntent(context: Context, input: PickVisualMediaRequest): Intent {
        val zdroj = if (VyberFotek.zeSouboru) dokument(input, vice = true)
        else super.createIntent(context, input)
        return if (sVolbou(input)) VyberObrazkuActivity.intent(context, zdroj, max) else zdroj
    }
}
