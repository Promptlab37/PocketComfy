package cz.promptlab.h3video.data

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import java.io.File

class FaceSwapStore(private val ctx: Context) {

    fun dir(): File = File(ctx.filesDir, "faceswap").also { it.mkdirs() }

    fun targetFile(): File = File(dir(), "cil.png")
    fun faceFile(): File = File(dir(), "tvar.png")

    fun maskFile(): File = File(dir(), "maska.png")

    fun load(): FaceSwapScene {
        val target = targetFile().takeIf { it.exists() && it.length() > 0 }
        val face = faceFile().takeIf { it.exists() && it.length() > 0 }

        val mask = if (target != null) {
            maskFile().takeIf { it.exists() && it.length() > 0 }
        } else null
        val motor = runCatching { SwapMotor.valueOf(sp.getString(K_MOTOR, "")!!) }
            .getOrDefault(SwapMotor.QWEN21)
        val cast = runCatching { SwapCast.valueOf(sp.getString(K_CAST, "")!!) }
            .getOrDefault(SwapCast.HLAVA)
        return FaceSwapScene(target = target, mask = mask, face = face, motor = motor, cast = cast)
    }

    fun save(s: FaceSwapScene) {
        sp.edit().putString(K_MOTOR, s.motor.name).putString(K_CAST, s.cast.name).apply()
    }

    private val sp get() = ctx.getSharedPreferences("h3video", Context.MODE_PRIVATE)

    private companion object {
        const val K_MOTOR = "swapMotor"
        const val K_CAST = "swapCast"
    }
}
