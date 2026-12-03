package cz.promptlab.h3video.data

object H3LoraTriggery {

    const val REALISMUS = "r34l1sm"

    data class Zaznam(val soubor: String, val spoustec: String, val sha256: String, val zdroj: String)

    val ZAZNAMY: List<Zaznam> = listOf(


        Zaznam(cz.promptlab.h3video.comfy.RealismusLora.SOUBOR, REALISMUS,
            "acc529601d2da117fb81179e76c56e488a3beab1171659d305f04fa3655b787e",
            "https://huggingface.co/fal/MiniMax-H3-Realism-People-LoRA"),

        Zaznam("h3_character_swap_pro4500_1000.safetensors", "",
            "4b2a3f420ae804c0aa3422761ff84dbd1bf52eef6900ffab6d2e66df63cb4e79",
            "https://huggingface.co/akatz-ai/MiniMax-H3-Character-Swap-LoRA"),

        Zaznam("h3/ref2VA_Motion_v2.safetensors", "dynv2",
            "b48cf96ebb14985789528449fe61985babf786feb658740a82a88ac685167fd9",
            "https://civitai.com/models/2840146?modelVersionId=3246346"),

        Zaznam("h3/H3_VBVR_Pro_attn_only.safetensors", "",
            "9c20efa6d207f1a843443b741a2f6bc0d1993f938cef743e7e8a250d62baa1e0",
            "https://civitai.com/models/2497207?modelVersionId=3306139"),
    )

    private fun cesta(soubor: String) = soubor.replace('\\', '/')

    private val PODLE_CESTY: Map<String, String> = ZAZNAMY.associate { cesta(it.soubor) to it.spoustec }

    fun pro(soubor: String?): String? =
        soubor?.takeIf { it.isNotBlank() }?.let { PODLE_CESTY[cesta(it)] }?.takeIf { it.isNotBlank() }
}
