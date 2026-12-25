package cz.promptlab.h3video.beh

import cz.promptlab.h3video.comfy.ComfyClient
import cz.promptlab.h3video.comfy.ComfyException
import cz.promptlab.h3video.comfy.ImagePromptBuilder
import cz.promptlab.h3video.comfy.LongMmPromptBuilder
import cz.promptlab.h3video.comfy.PromptRewriteBuilder
import cz.promptlab.h3video.comfy.nabidkaArr
import cz.promptlab.h3video.data.PrekladZadaniH3
import cz.promptlab.h3video.data.ProdlouzeniH3
import cz.promptlab.h3video.data.t
import org.json.JSONObject

object VylepseniTlacitkem {

    interface Server {
        fun objectInfo(trida: String): JSONObject?
        suspend fun nahraj(png: ByteArray, nazev: String): String

        suspend fun text(wf: JSONObject, uzel: String): String

        fun volnaVram(): Long? = null
    }

    fun nahodnySeed(): Long = kotlin.random.Random.nextLong(1, 0xFFFFFFFFL)

    private fun JSONObject.moznosti(pole: String): List<String> =
        nabidkaArr(pole).let { a -> (0 until a.length()).map { a.getString(it) } }

    suspend fun prelozProH3(sp: Server, zadani: String, sReferenci: Boolean, seed: Long = nahodnySeed()): String {
        val preklad = runCatching {
            val nabidka = sp.objectInfo(ImagePromptBuilder.LOADER_CLASS)
                ?.optJSONObject("input")?.optJSONObject("required")?.moznosti("model")
                ?: return zadani
            val model = PrekladZadaniH3.vyberModel(nabidka) ?: return zadani
            val wf = ImagePromptBuilder.graf(
                zadani, model, seed, PrekladZadaniH3.system(sReferenci),
                maxTokens = PrekladZadaniH3.MAX_TOKENU, teplota = 0.0,
                vramLimit = PrekladZadaniH3.vramLimit(sp.volnaVram()),
            )
            sp.text(wf, ImagePromptBuilder.N_PREVIEW)
        }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrNull()
        val p = PrekladZadaniH3.vysledek(preklad) ?: return zadani
        return if (PrekladZadaniH3.replikyZachovane(zadani, p)) p else zadani
    }

    suspend fun prepisovacH3(
        sp: Server,
        zadani: String,
        pomer: String,
        sekundy: Int,
        prvniSnimek: String? = null,
        posledniSnimek: String? = null,
        seed: Long = nahodnySeed(),
    ): String {
        val spec = sp.objectInfo(PromptRewriteBuilder.NODE_CLASS) ?: throw ComfyException(
            "rewriter chybi",
            t("Server nemá balík Prompt Rewriter — nainstaluj MiniMax-H3-Prompt-Rewriter-ComfyUI a restartuj ComfyUI."),
        )
        val req = spec.getJSONObject("input").getJSONObject("required")
        val model = PromptRewriteBuilder.vyberModel(req.moznosti("model")) ?: throw ComfyException(
            "zadny model", t("Přepisovač nenabízí žádný model — nahraj GGUF do models/LLM."),
        )
        val rozliseni = req.moznosti("resolution").let { en ->
            en.firstOrNull { it == pomer } ?: en.firstOrNull { it == "16:9" } ?: en.first()
        }
        val durCfg = req.getJSONArray("duration").optJSONObject(1)
        val delka = sekundy.coerceIn(durCfg?.optInt("min", 2) ?: 2, durCfg?.optInt("max", 60) ?: 60)
        val task = when {
            prvniSnimek != null && posledniSnimek != null -> "FL2VA"
            prvniSnimek != null -> "I2VA"
            else -> "T2VA"
        }
        val wf = PromptRewriteBuilder.build(
            prompt = zadani, model = model, task = task, resolution = rozliseni, durationSec = delka, seed = seed,
            firstImage = prvniSnimek, lastImage = if (prvniSnimek != null) posledniSnimek else null,
        )
        return sp.text(wf, PromptRewriteBuilder.N_PREVIEW)
    }

    fun doPole(text: String, sHudbou: Boolean): String =
        if (sHudbou) text.trim() else PromptRewriteBuilder.bezPodkresoveHudby(text.trim())

    private fun llama(sp: Server, chybi: String): Pair<String, List<String>> {
        val spec = sp.objectInfo(ImagePromptBuilder.LOADER_CLASS) ?: throw ComfyException("llama uzel chybi", chybi)
        val req = spec.getJSONObject("input").getJSONObject("required")
        val model = ImagePromptBuilder.vyberModel(req.moznosti("model")) ?: throw ComfyException(
            "zadny model", t("V models/LLM není žádný GGUF model, ze kterého by šlo psát."),
        )
        val mmproj = runCatching { req.moznosti("mmproj") }.getOrDefault(emptyList())
        return model to mmproj
    }

    suspend fun navazani(sp: Server, zadani: String, seed: Long = nahodnySeed()): String {
        val (model, _) = llama(sp, t("Server nemá uzly llama.cpp — bez nich se zadání navázání přepsat nedá."))
        val wf = LongMmPromptBuilder.build(zadani = zadani, model = model, seed = seed)
        return sp.text(wf, LongMmPromptBuilder.N_PREVIEW)
    }

    private fun modelLlm(sp: Server, preklad: Boolean): String {
        val spec = sp.objectInfo(ImagePromptBuilder.LOADER_CLASS) ?: throw ComfyException(
            "chybi uzel", t("Na serveru chybí balík ComfyUI-llama-cpp_vlm — bez něj překladač nepojede."),
        )
        val nabidka = spec.optJSONObject("input")?.optJSONObject("required")?.moznosti("model")
            ?: throw ComfyException("chybi model", t("Uzel nenabízí žádný model."))
        return ImagePromptBuilder.vyberModel(nabidka) ?: throw ComfyException(
            "zadny model", if (preklad) t("V models/LLM není žádný GGUF model, ze kterého by šlo překládat.")
            else t("V models/LLM není žádný GGUF model, ze kterého by šlo psát."),
        )
    }

    suspend fun preklad(sp: Server, text: String, seed: Long = nahodnySeed()): String =
        sp.text(ImagePromptBuilder.buildPreklad(text, modelLlm(sp, preklad = true), seed), ImagePromptBuilder.N_PREVIEW)

    suspend fun obrazek(sp: Server, obrazovy: cz.promptlab.h3video.comfy.T2iModel, zadani: String, seed: Long = nahodnySeed()): String =
        sp.text(ImagePromptBuilder.proObrazek(obrazovy, zadani, modelLlm(sp, preklad = false), seed), ImagePromptBuilder.N_PREVIEW)

    const val SNIMEK_KONEC = "rw_ext_konec.png"
    const val SNIMEK_ZACATEK = "rw_ext_zacatek.png"

    suspend fun prodlouzeniKarty(
        sp: Server,
        zadani: String,
        sekundyKarty: Float,
        extraLoras: List<cz.promptlab.h3video.data.LoraEntry>,
        snimky: suspend () -> Pair<ByteArray?, ByteArray?>,
    ): String {
        val zH3 = prelozProH3(sp, zadani, sReferenci = false)
        val zPov = cz.promptlab.h3video.data.PovLora.proPrepisovac(zH3, extraLoras)
        val noveSekundy = cz.promptlab.h3video.data.planExtend(sekundyKarty).third / 24.0
        return prodlouzeni(sp, noveSekundy, cz.promptlab.h3video.data.DialogyH3.proPrepisovac(zPov)) {
            val (konec, zacatek) = snimky()
            listOfNotNull(konec?.let { sp.nahraj(it, SNIMEK_KONEC) }, zacatek?.let { sp.nahraj(it, SNIMEK_ZACATEK) })
        }
    }

    suspend fun prodlouzeni(
        sp: Server,
        noveSekundy: Double,
        prani: String,
        snimky: suspend () -> List<String> = { emptyList() },
    ): String {
        val (model, mmprojNabidka) = llama(sp, t("Server nemá uzly llama.cpp — bez nich vylepšovač prodloužení nejede."))
        val mmproj = ImagePromptBuilder.vyberMmproj(model, mmprojNabidka)
        val obrazky = if (mmproj == "None") emptyList() else snimky()
        var text = ""
        repeat(3) {
            val wf = ImagePromptBuilder.graf(
                zadani = ProdlouzeniH3.zadani(prani, noveSekundy), model = model, seed = nahodnySeed(),
                system = ProdlouzeniH3.SYSTEM, maxTokens = 1200, teplota = 0.4, mmproj = mmproj, obrazky = obrazky,
            )
            text = sp.text(wf, ImagePromptBuilder.N_PREVIEW)
            if (!ProdlouzeniH3.spatneCasy(text, noveSekundy)) return text
        }
        return text
    }

    fun nadKlientem(client: ComfyClient, text: suspend (JSONObject, String) -> String): Server = object : Server {
        override fun objectInfo(trida: String): JSONObject? = client.objectInfo(trida)
        override suspend fun nahraj(png: ByteArray, nazev: String): String = client.uploadImage(png, nazev)
        override suspend fun text(wf: JSONObject, uzel: String): String = text(wf, uzel)
        override fun volnaVram(): Long? = runCatching { ComfyClient.vramZe(client.systemStats())?.first }.getOrNull()
    }
}
