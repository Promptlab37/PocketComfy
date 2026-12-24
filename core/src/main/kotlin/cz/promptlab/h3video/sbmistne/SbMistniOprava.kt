package cz.promptlab.h3video.sbmistne

import cz.promptlab.h3video.util.ZdrojeRegistr
import org.json.JSONObject
import kotlin.math.sqrt

interface SbMistniOprava {

    val id: String

    val potrebnyModel: String

    fun vstup(w0: Int, h0: Int): Pair<Int, Int>

    fun pokyn(anglicky: String): String

    fun graf(obrazek: String, pokyn: String, seed: Long): JSONObject
}

object SbMistniOpravaQwen : SbMistniOprava {
    override val id = "qwen21_vyrez"
    override val potrebnyModel = "qwen_image_2.1_int8_convrot.safetensors"

    const val PLOCHA = 1.05e6
    const val NASOBEK = 16
    const val DOVETEK = "Keep everything else exactly the same."
    const val SABLONA = "workflow_qwen21_edit"
    const val PREDPONA_VYSTUPU = "H3Video_sbmistne_oprava"

    override fun vstup(w0: Int, h0: Int): Pair<Int, Int> {
        require(w0 > 0 && h0 > 0)
        val m = sqrt(PLOCHA / (w0.toDouble() * h0))
        fun strana(x: Int) = (Math.rint(x * m / NASOBEK).toInt() * NASOBEK).coerceAtLeast(NASOBEK)
        return strana(w0) to strana(h0)
    }

    override fun pokyn(anglicky: String): String {
        val veta = anglicky.trim().trimEnd('.', ' ')
        require(veta.isNotEmpty()) { "pokyn opravy je prázdný" }
        return "$veta. $DOVETEK"
    }

    override fun graf(obrazek: String, pokyn: String, seed: Long): JSONObject = graf(ZdrojeRegistr.text(SABLONA), obrazek, pokyn, seed)

    fun graf(sablona: String, obrazek: String, pokyn: String, seed: Long): JSONObject {
        val g = JSONObject(sablona)
        fun vstupy(id: String) = g.getJSONObject(id).getJSONObject("inputs")
        vstupy("100").put("image", obrazek)
        vstupy("10").put("prompt", pokyn)
        vstupy("20").put("seed", seed)
        vstupy("40").put("filename_prefix", PREDPONA_VYSTUPU)
        return g
    }
}
