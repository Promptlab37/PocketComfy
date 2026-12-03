package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.FotkaPostavy
import cz.promptlab.h3video.data.RoleFotky
import org.json.JSONArray
import org.json.JSONObject

object KnihovnaServer {

    const val LOAD = "OmnicharLoadCharacter"
    const val DECODE = "OmnicharDecodeCharacter"
    const val REF = "OmnicharCharacterReference"
    const val ENCODE = "OmnicharEncodeCharacter"
    const val SAVE = "OmnicharSaveCharacter"
    const val PREVIEW_TEXT = "PreviewAny"

    const val MAX_REFERENCI = 6

    fun seznam(objectInfo: JSONObject?): List<String>? {
        val uzel = objectInfo?.optJSONObject(LOAD) ?: objectInfo?.takeIf { it.has("input") } ?: return null
        val volby = uzel.optJSONObject("input")?.optJSONObject("required")?.optJSONArray("char") ?: return null
        val seznam = volby.optJSONArray(0) ?: return emptyList()
        return (0 until seznam.length()).map { seznam.optString(it) }.filter { it.endsWith(".char", ignoreCase = true) }
    }

    fun umiUlozit(encode: JSONObject?, save: JSONObject?): Boolean =
        (encode?.optJSONObject(ENCODE) ?: encode)?.has("input") == true && (save?.optJSONObject(SAVE) ?: save)?.has("input") == true

    private fun uzel(trida: String, nazev: String, vstupy: JSONObject) =
        JSONObject().put("class_type", trida).put("_meta", JSONObject().put("title", nazev)).put("inputs", vstupy)

    private fun odkaz(k: String, i: Int = 0) = JSONArray().put(k).put(i)

    const val N_LOAD = "1"
    const val N_DECODE = "2"
    const val N_POPIS = "3"

    fun nRef(i: Int) = (10 + i).toString()
    fun nObrazek(i: Int) = (20 + i).toString()
    fun nRole(i: Int) = (30 + i).toString()
    const val N_POCET = "40"

    fun grafPrevzeti(jmeno: String, indexy: List<Int>): JSONObject {
        val wf = JSONObject()
        wf.put(N_LOAD, uzel(LOAD, "Postava", JSONObject().put("char", jmeno)))
        wf.put(N_DECODE, uzel(DECODE, "Popis", JSONObject()
            .put("char", odkaz(N_LOAD)).put("style", "description-only").put("prompt", "")
            .put("arch", "originals").put("max_references", 0).put("size_from", "first").put("fit", "pad")
            .put("voice", "never").put("audio_position", 1)))
        wf.put(N_POPIS, uzel(PREVIEW_TEXT, "Popis", JSONObject().put("source", odkaz(N_DECODE, 4))))
        indexy.forEach { i ->
            wf.put(nRef(i), uzel(REF, "Reference ${i + 1}", JSONObject().put("refs", odkaz(N_DECODE, 2)).put("index", i)))
            wf.put(nObrazek(i), uzel("PreviewImage", "Obrázek ${i + 1}", JSONObject().put("images", odkaz(nRef(i), 0))))
            wf.put(nRole(i), uzel(PREVIEW_TEXT, "Role ${i + 1}", JSONObject().put("source", odkaz(nRef(i), 1))))
        }
        indexy.firstOrNull()?.let { wf.put(N_POCET, uzel(PREVIEW_TEXT, "Počet", JSONObject().put("source", odkaz(nRef(it), 2)))) }
        return wf
    }

    fun text(outputs: JSONObject?, uzel: String): String? =
        outputs?.optJSONObject(uzel)?.optJSONArray("text")?.let { a -> if (a.length() > 0) a.optString(0) else null }

    fun obrazek(outputs: JSONObject?, uzel: String): Triple<String, String, String>? =
        outputs?.optJSONObject(uzel)?.optJSONArray("images")?.optJSONObject(0)?.let {
            Triple(it.optString("filename"), it.optString("subfolder"), it.optString("type", "temp"))
        }?.takeIf { it.first.isNotBlank() }

    fun role(text: String?): RoleFotky = when (text?.trim()) {
        "body" -> RoleFotky.CELA
        "cloth" -> RoleFotky.OBLECENI
        else -> RoleFotky.TVAR
    }

    fun vyber(role: List<RoleFotky>): List<Int> {
        val pocet = mutableMapOf<RoleFotky, Int>()
        return role.withIndex().filter { (_, r) ->
            val max = when (r) { RoleFotky.TVAR -> RoleFotky.MAX_TVARI; RoleFotky.CELA -> RoleFotky.MAX_CELA; RoleFotky.OBLECENI -> RoleFotky.MAX_OBLECENI }
            ((pocet[r] ?: 0) < max).also { if (it) pocet[r] = (pocet[r] ?: 0) + 1 }
        }.map { it.index }
    }

    fun jmenoSouboru(jmeno: String): String {
        val n = java.text.Normalizer.normalize(jmeno, java.text.Normalizer.Form.NFD).replace(Regex("""\p{Mn}+"""), "")
            .replace(Regex("""[^A-Za-z0-9_-]+"""), "_").trim('_').take(60).ifBlank { "postava" }
        return "$n.char"
    }

    fun grafOdeslani(jmeno: String, popis: String, obrazky: List<Pair<String, RoleFotky>>, soubor: String = jmenoSouboru(jmeno)): JSONObject {
        val wf = JSONObject()
        val vstupy = JSONObject().put("name", jmeno).put("description", popis).put("resolution", 0)
        val pocty = mutableMapOf<String, Int>()
        obrazky.forEachIndexed { i, (img, role) ->
            val id = (100 + i).toString()
            wf.put(id, uzel("LoadImage", "Fotka ${i + 1}", JSONObject().put("image", img)))
            val slot = when (role) { RoleFotky.TVAR -> "face"; RoleFotky.CELA -> "body"; RoleFotky.OBLECENI -> "cloths" }
            val n = (pocty[slot] ?: 0) + 1
            if (n > 3) return@forEachIndexed
            pocty[slot] = n
            vstupy.put(if (n == 1) slot else "${slot}_$n", odkaz(id))
        }
        wf.put("2", uzel(ENCODE, "Postava", vstupy))
        wf.put("3", uzel(SAVE, "Uložit", JSONObject().put("char", odkaz("2")).put("filename", soubor).put("overwrite", true)))
        return wf
    }

    fun fotkyKOdeslani(fotky: List<FotkaPostavy>, varianta: String): List<FotkaPostavy> =
        fotky.filter { it.role == RoleFotky.TVAR } + fotky.filter { it.role == RoleFotky.CELA }.take(1) +
            fotky.filter { it.role == RoleFotky.OBLECENI && it.varianta == varianta }
}
