package cz.promptlab.h3video.data

import android.content.Context
import android.content.SharedPreferences

class AppSettings(ctx: Context) {

    private val sp: SharedPreferences =
        ctx.getSharedPreferences("h3video", Context.MODE_PRIVATE)

    private val secrets: SharedPreferences =
        ctx.getSharedPreferences("h3secrets", Context.MODE_PRIVATE)

    init {

        sp.getString("githubToken", null)?.let { old ->
            if (old.isNotBlank() && secrets.getString("githubToken", "").isNullOrBlank()) {
                secrets.edit().putString("githubToken", old).apply()
            }
            sp.edit().remove("githubToken").apply()
        }

        if (!sp.getBoolean("navigaceOdkryta_3_59", false)) {
            sp.edit()
                .putBoolean("skryvatNavigaci", false)
                .putBoolean("navigaceOdkryta_3_59", true)
                .apply()
        }

        if (!sp.getBoolean("uklidOsy_5_78", false)) {
            sp.edit()
                .remove("timelineScene")
                .remove("tlProject")
                .remove("spectrum")
                .remove("crf")
                .remove("prompt_TIMELINE")
                .putBoolean("uklidOsy_5_78", true)
                .apply()
            runCatching { java.io.File(ctx.filesDir, "timeline").deleteRecursively() }
        }
    }

    var serverUrl: String

        get() = serverUrlRaw.let { if (it.isNotBlank() && serverPocket) "$it/comfy" else it }
        set(v) = sp.edit().putString("server", normalizeUrl(v)).apply()

    val serverUrlRaw: String get() = sp.getString("server", "")!!.ifBlank { DEFAULT_SERVER }

    var serverPocket: Boolean
        get() = sp.getBoolean("server_pocket", false)
        set(v) = sp.edit().putBoolean("server_pocket", v).apply()

    val serverConfigured: Boolean get() = serverUrlRaw.isNotBlank()

    var githubToken: String
        get() = secrets.getString("githubToken", "")!!
        set(v) = secrets.edit().putString("githubToken", v.trim()).apply()

    val githubTokenRaw: String get() = secrets.getString("githubToken", "")!!

    var higgsUrl: String
        get() = sp.getString("higgs", "")!!.ifBlank { defaultHiggsUrl() }

        set(v) = sp.edit().putString("higgs", normalizeHiggsUrl(v)).apply()

    val higgsUrlRaw: String get() = sp.getString("higgs", "")!!

    private fun defaultHiggsUrl(): String {
        val raw = serverUrlRaw
        if (raw.isBlank()) return ""

        if (serverPocket) return "$raw/studio"
        val host = raw.substringAfter("://").substringBefore('/').substringBefore(':')
        return if (host.isBlank()) "" else "http://$host:$HIGGS_PORT"
    }

    var higgsToken: String
        get() = secrets.getString("higgsToken", "")!!
        set(v) = secrets.edit().putString("higgsToken", v.trim()).apply()

    var autoSaveToGallery: Boolean
        get() = sp.getBoolean("autoSave", false)
        set(v) = sp.edit().putBoolean("autoSave", v).apply()

    var velkeNaDatech: Boolean
        get() = sp.getBoolean("velkeNaDatech", true)
        set(v) = sp.edit().putBoolean("velkeNaDatech", v).apply()

    var vyberZeSouboru: Boolean
        get() = sp.getBoolean("vyber_ze_souboru", false)
        set(v) = sp.edit().putBoolean("vyber_ze_souboru", v).apply()

    var doplnkovyPrepisovac: Boolean
        get() = sp.getBoolean("doplnkovyPrepisovac", true)
        set(v) = sp.edit().putBoolean("doplnkovyPrepisovac", v).apply()

    var claudeZapnuty: Boolean
        get() = sp.getBoolean("claudePise", false)
        set(v) = sp.edit().putBoolean("claudePise", v).apply()

    var pisarMistni: Boolean
        get() = sp.getBoolean("pisarMistni", false)
        set(v) = sp.edit().putBoolean("pisarMistni", v).apply()

    val claudePise: Boolean get() = claudeZapnuty || pisarMistni

    var claudePokyny: String
        get() = sp.getString("claudePokyny", "")!!
        set(v) = sp.edit().putString("claudePokyny", v.take(cz.promptlab.h3video.data.ClaudePisar.POKYNY_MAX)).apply()

    var hledatNaInternetu: Boolean
        get() = sp.getBoolean("hledat_na_internetu", true)
        set(v) = sp.edit().putBoolean("hledat_na_internetu", v).apply()

    var emoceVHlasu: Boolean
        get() = sp.getBoolean("emoce_v_hlasu", true)
        set(v) = sp.edit().putBoolean("emoce_v_hlasu", v).apply()

    var jazyk: String
        get() = sp.getString("jazyk", Jazyk.Volba.SYSTEM.kod)!!
        set(v) = sp.edit().putString("jazyk", v).apply()

    var extraLoras: List<LoraEntry>
        get() = runCatching {
            val arr = org.json.JSONArray(sp.getString("extraLoras", "[]"))
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                LoraEntry(o.getString("name"), o.optBoolean("on", true), o.optDouble("s", 1.0).toFloat())
            }
        }.getOrDefault(emptyList())
        set(v) {
            val arr = org.json.JSONArray()
            v.forEach {
                arr.put(
                    org.json.JSONObject()
                        .put("name", it.name).put("on", it.enabled).put("s", it.strength.toDouble())
                )
            }
            sp.edit().putString("extraLoras", arr.toString()).apply()
        }

    var activePromptId: String?
        get() = sp.getString("activePromptId", null)
        set(v) = sp.edit().putString("activePromptId", v).apply()

    var activeLabel: String
        get() = sp.getString("activeLabel", "")!!
        set(v) = sp.edit().putString("activeLabel", v).apply()

    var cekajiciFronta: String
        get() = sp.getString("cekajiciFronta", "")!!
        set(v) = sp.edit().putString("cekajiciFronta", v).apply()

    var activePrompt: String
        get() = sp.getString("activePrompt", "")!!
        set(v) = sp.edit().putString("activePrompt", v).apply()
    var activeSeed: Long
        get() = sp.getLong("activeSeed", 0L)
        set(v) = sp.edit().putLong("activeSeed", v).apply()
    var activeMode: String
        get() = sp.getString("activeMode", "")!!
        set(v) = sp.edit().putString("activeMode", v).apply()

    var activeAio: Boolean
        get() = sp.getBoolean("activeAio", false)
        set(v) = sp.edit().putBoolean("activeAio", v).apply()

    var activeEdit: Boolean
        get() = sp.getBoolean("activeEdit", false)
        set(v) = sp.edit().putBoolean("activeEdit", v).apply()

    var activeUpscale: Boolean
        get() = sp.getBoolean("activeUpscale", false)
        set(v) = sp.edit().putBoolean("activeUpscale", v).apply()

    var activeT2i: Boolean
        get() = sp.getBoolean("activeT2i", false)
        set(v) = sp.edit().putBoolean("activeT2i", v).apply()

    var activeMusic: Boolean
        get() = sp.getBoolean("activeMusic", false)
        set(v) = sp.edit().putBoolean("activeMusic", v).apply()

    var vzhled: String
        get() = sp.getString("vzhled", "")!!
        set(v) = sp.edit().putString("vzhled", v).apply()

    var skryteVolby: Set<String>
        get() = sp.getStringSet("skryteVolby", emptySet())!!.toSet()
        set(v) = sp.edit().putStringSet("skryteVolby", v.toSet()).apply()

    var hlasyOblibene: Set<String>
        get() = sp.getStringSet("hlasyOblibene", emptySet())!!.toSet()
        set(v) = sp.edit().putStringSet("hlasyOblibene", v.toSet()).apply()

    var hlasyNaposledy: List<String>
        get() = sp.getString("hlasyNaposledy", "")!!.split('\n').filter { it.isNotBlank() }
        set(v) = sp.edit().putString("hlasyNaposledy", v.joinToString("\n")).apply()

    var obsazeniPamet: String
        get() = sp.getString("obsazeniPamet", "")!!
        set(v) = sp.edit().putString("obsazeniPamet", v).apply()

    var skryteKarty: Set<String>
        get() = sp.getStringSet("skryteKarty", emptySet())!!.toSet()
        set(v) = sp.edit().putStringSet("skryteKarty", v.toSet()).apply()

    var sdileneKartyZmeneno: Long
        get() = sp.getLong("sdileneKartyZmeneno", 0L)
        set(v) = sp.edit().putLong("sdileneKartyZmeneno", v).apply()

    var sdileneKartyCeka: Boolean
        get() = sp.getBoolean("sdileneKartyCeka", false)
        set(v) = sp.edit().putBoolean("sdileneKartyCeka", v).apply()

    var sdileneKartyServer: Long
        get() = sp.getLong("sdileneKartyServer", 0L)
        set(v) = sp.edit().putLong("sdileneKartyServer", v).apply()

    var sdileneVolbyZname: Boolean
        get() = sp.getBoolean("sdileneVolbyZname", false)
        set(v) = sp.edit().putBoolean("sdileneVolbyZname", v).apply()

    var sdileneKartyCizi: Set<String>
        get() = sp.getStringSet("sdileneKartyCizi", emptySet())!!.toSet()
        set(v) = sp.edit().putStringSet("sdileneKartyCizi", v.toSet()).apply()

    var activeMusicCover: Boolean
        get() = sp.getBoolean("activeMusicCover", false)
        set(v) = sp.edit().putBoolean("activeMusicCover", v).apply()

    var activeRestore: Boolean
        get() = sp.getBoolean("activeRestore", false)
        set(v) = sp.edit().putBoolean("activeRestore", v).apply()

    var activeAngle: Boolean
        get() = sp.getBoolean("activeAngle", false)
        set(v) = sp.edit().putBoolean("activeAngle", v).apply()

    var activeSwap: Boolean
        get() = sp.getBoolean("activeSwap", false)
        set(v) = sp.edit().putBoolean("activeSwap", v).apply()

    var skryvatNavigaci: Boolean
        get() = sp.getBoolean("skryvatNavigaci", false)
        set(v) = sp.edit().putBoolean("skryvatNavigaci", v).apply()

    var activeInpaint: Boolean
        get() = sp.getBoolean("activeInpaint", false)
        set(v) = sp.edit().putBoolean("activeInpaint", v).apply()

    var activeLong: Boolean
        get() = sp.getBoolean("activeLong", false)
        set(v) = sp.edit().putBoolean("activeLong", v).apply()

    var activeModel3d: Boolean
        get() = sp.getBoolean("activeModel3d", false)
        set(v) = sp.edit().putBoolean("activeModel3d", v).apply()

    var activeDruh: String
        get() = sp.getString("activeDruh", "") ?: ""
        set(v) = sp.edit().putString("activeDruh", v).apply()

    fun promptFor(mode: Mode): String = sp.getString("prompt_${mode.name}", "")!!

    fun aspectFor(mode: Mode): Aspect? =
        sp.getString("aspect_${mode.name}", null)?.let { runCatching { Aspect.valueOf(it) }.getOrNull() }

    private fun migrateToUltra() {
        if (sp.getBoolean(MIGRATED, false)) return
        val d = GenParams()
        sp.edit()
            .putInt("steps", d.steps)
            .putString("sampler", d.sampler)
            .putString("scheduler", d.scheduler)
            .putFloat("shiftVideo", d.shiftVideo)
            .putFloat("shiftAudio", d.shiftAudio)
            .putString("pozornost", d.pozornost.name)
            .putBoolean("qwen21_2k", d.qwen21Dvak)
            .putBoolean("qwen21_detailer", d.qwen21Detailer)
            .putBoolean("turbo", true)
            .putBoolean(MIGRATED, true)
            .apply()
    }

    private fun migrateFullProfile() {
        if (sp.getBoolean(MIGRATED_FULL, false)) return
        if (sp.getString("profile", "") == Profile.FULL.name) {
            val d = Profile.FULL
            sp.edit()
                .putString("sampler", d.sampler)
                .putString("scheduler", d.scheduler)
                .putFloat("shiftVideo", d.shiftVideo)
                .apply()
        }
        sp.edit().putBoolean(MIGRATED_FULL, true).apply()
    }

    private fun migrateTurbo643() {
        if (sp.getBoolean(MIGRATED_TURBO, false)) return
        if (sp.getString("profile", Profile.TURBO.name) in setOf(Profile.TURBO.name, "V2_TURBO", "TURBO8")) {
            val d = Profile.TURBO
            sp.edit()
                .putString("profile", d.name)
                .putString("turboLora", d.lora)
                .putBoolean("turboLoraOn", true)
                .putInt("steps", d.steps)
                .putString("sampler", d.sampler)
                .putString("scheduler", d.scheduler)
                .putFloat("shiftVideo", d.shiftVideo)
                .apply()
        }
        sp.edit().putBoolean(MIGRATED_TURBO, true).apply()
    }

    fun load(): GenParams {
        migrateToUltra()
        migrateFullProfile()
        migrateTurbo643()

        val mode = runCatching { Mode.valueOf(sp.getString("mode", Mode.ALLINONE.name)!!) }

            .map { if (it == Mode.H3IMAGE) Mode.IMAGE else it }
            .getOrDefault(Mode.ALLINONE)
        val defaults = GenParams()
        val ulozenyObrazek = sp.getString("zimageModel", "") ?: ""

        val storyboardVObrazku = ulozenyObrazek == cz.promptlab.h3video.comfy.T2iModel.STORYBOARD.id ||
            cz.promptlab.h3video.comfy.T2iModel.entries.none { it.id == ulozenyObrazek }
        val profile = runCatching { Profile.valueOf(sp.getString("profile", defaults.profile.name)!!) }
            .getOrDefault(defaults.profile)
        return GenParams(
            mode = mode,
            profile = profile,
            turboLora = sp.getString("turboLora", defaults.turboLora)!!,

            turboLoraOn = sp.getBoolean("turboLoraOn", defaults.turboLoraOn),
            turboLoraStrength = sp.getFloat("turboLoraStrength", defaults.turboLoraStrength),
            prompt = promptFor(mode),
            seconds = sp.getInt("seconds", defaults.seconds),
            aspect = runCatching { Aspect.valueOf(sp.getString("aspect", defaults.aspect.name)!!) }
                .getOrDefault(defaults.aspect),
            megapixels = sp.getFloat("megapixels", defaults.megapixels),
            refImageSize = sp.getString("refSize", defaults.refImageSize)!!,

            unetFl2va = cz.promptlab.h3video.data.unetJenFl2va(sp.getString("unetFl2va", defaults.unetFl2va)!!),
            steps = sp.getInt("steps", defaults.steps),
            sampler = sp.getString("sampler", defaults.sampler)!!,
            scheduler = sp.getString("scheduler", defaults.scheduler)!!,
            seed = sp.getLong("seed", 604429284680317L),
            randomSeed = sp.getBoolean("randomSeed", defaults.randomSeed),
            shiftVideo = sp.getFloat("shiftVideo", defaults.shiftVideo),
            shiftAudio = sp.getFloat("shiftAudio", defaults.shiftAudio),

            pozornost = sp.getString("pozornost", null)
                ?.let { runCatching { Pozornost.valueOf(it) }.getOrNull() } ?: Pozornost.KITCHEN,
            qwen21Dvak = sp.getBoolean("qwen21_2k", defaults.qwen21Dvak),
            qwen21Detailer = sp.getBoolean("qwen21_detailer", defaults.qwen21Detailer),
            flux3Pup = sp.getBoolean("flux3_pup", defaults.flux3Pup),
            flux3PupOdvazany = sp.getBoolean("flux3_pup_odvazany", defaults.flux3PupOdvazany),
            qwen21Vylepsit = sp.getBoolean("qwen21_vylepsit", defaults.qwen21Vylepsit),
            sensenovaTurbo = sp.getBoolean("sensenova_turbo", defaults.sensenovaTurbo),
            sbListModel = sp.getString("sb_list_model", defaults.sbListModel) ?: defaults.sbListModel,
            sensenovaVylepsit = sp.getBoolean("sensenova_vylepsit", defaults.sensenovaVylepsit),
            sensenovaSamooprava = sp.getBoolean("sensenova_samooprava", defaults.sensenovaSamooprava),
            obrazekVylepsit = sp.getBoolean("obrazek_vylepsit", defaults.obrazekVylepsit),
            tkMpx = sp.getFloat("tk_mpx", defaults.tkMpx),
            tkZvetseni = sp.getFloat("tk_zvetseni", defaults.tkZvetseni),
            tkKroky = sp.getInt("tk_kroky", defaults.tkKroky),
            tkSampler = sp.getString("tk_sampler", defaults.tkSampler)!!,
            tkScheduler = sp.getString("tk_scheduler", defaults.tkScheduler)!!,
            tkShiftObraz = sp.getFloat("tk_shift_obraz", defaults.tkShiftObraz),
            tkShiftZvuk = sp.getFloat("tk_shift_zvuk", defaults.tkShiftZvuk),
            tkUnet = sp.getString("tk_unet", defaults.tkUnet)!!,
            tkVernost = sp.getString("tk_vernost", defaults.tkVernost)!!,
            livePreview = sp.getBoolean("livePreview", defaults.livePreview),
            teaCache = if (sp.contains("kvalita_539")) sp.getBoolean("teaCache", defaults.teaCache) else false,

            zimageModel = if (storyboardVObrazku) defaults.zimageModel
            else sp.getString("zimageModel", defaults.zimageModel)!!,
            zimageKroky = if (storyboardVObrazku) defaults.zimageKroky else sp.getInt("zimageKroky", defaults.zimageKroky),
            zimageCfg = if (storyboardVObrazku) defaults.zimageCfg else sp.getFloat("zimageCfg", defaults.zimageCfg),
            sbListKroky = sp.getInt("sbListKroky", defaults.sbListKroky),
            sbListCfg = sp.getFloat("sbListCfg", defaults.sbListCfg),
            imageLoras = ImageLoras.decode(sp.getString("imageLoras", "{}") ?: "{}"),
            rewriteHudba = sp.getBoolean("rewriteHudba", defaults.rewriteHudba),
            extraLoras = extraLoras,
            detaily = sp.getBoolean("aio_detaily", defaults.detaily),
            detailySila = sp.getFloat("aio_detailySila", defaults.detailySila)
                .takeIf { it.isFinite() }?.coerceIn(cz.promptlab.h3video.comfy.DetailyLora.MIN, cz.promptlab.h3video.comfy.DetailyLora.MAX)
                ?: defaults.detailySila,

            clipName = profile.clip,
        )
    }

    fun save(p: GenParams) {
        sp.edit().apply {
            putString("mode", p.mode.name)
            putString("profile", p.profile.name)
            putString("turboLora", p.turboLora)
            putBoolean("turboLoraOn", p.turboLoraOn)
            putFloat("turboLoraStrength", p.turboLoraStrength)
            putString("prompt_${p.mode.name}", p.prompt)
            putInt("seconds", p.seconds)
            putString("aspect", p.aspect.name)
            putString("aspect_${p.mode.name}", p.aspect.name)
            putFloat("megapixels", p.megapixels)
            putString("refSize", p.refImageSize)
            putString("unetFl2va", p.unetFl2va)
            putInt("steps", p.steps)
            putString("sampler", p.sampler)
            putString("scheduler", p.scheduler)
            putLong("seed", p.seed)
            putBoolean("randomSeed", p.randomSeed)
            putFloat("shiftVideo", p.shiftVideo)
            putFloat("shiftAudio", p.shiftAudio)
            putString("pozornost", p.pozornost.name)
            putBoolean("kvalita_539", true)
            putBoolean("qwen21_2k", p.qwen21Dvak)
            putBoolean("qwen21_detailer", p.qwen21Detailer)
            putBoolean("flux3_pup", p.flux3Pup)
            putBoolean("flux3_pup_odvazany", p.flux3PupOdvazany)
            putBoolean("qwen21_vylepsit", p.qwen21Vylepsit)
            putBoolean("sensenova_turbo", p.sensenovaTurbo)
            putString("sb_list_model", p.sbListModel)
            putBoolean("sensenova_vylepsit", p.sensenovaVylepsit)
            putBoolean("sensenova_samooprava", p.sensenovaSamooprava)
            putBoolean("obrazek_vylepsit", p.obrazekVylepsit)
            putFloat("tk_mpx", p.tkMpx)
            putFloat("tk_zvetseni", p.tkZvetseni)
            putInt("tk_kroky", p.tkKroky)
            putString("tk_sampler", p.tkSampler)
            putString("tk_scheduler", p.tkScheduler)
            putFloat("tk_shift_obraz", p.tkShiftObraz)
            putFloat("tk_shift_zvuk", p.tkShiftZvuk)
            putString("tk_unet", p.tkUnet)
            putString("tk_vernost", p.tkVernost)
            putBoolean("livePreview", p.livePreview)
            putBoolean("teaCache", p.teaCache)
            putString("zimageModel", p.zimageModel)
            putInt("zimageKroky", p.zimageKroky)
            putFloat("zimageCfg", p.zimageCfg)
            putInt("sbListKroky", p.sbListKroky)
            putFloat("sbListCfg", p.sbListCfg)
            putString("imageLoras", ImageLoras.encode(p.imageLoras))
            putBoolean("rewriteHudba", p.rewriteHudba)
            putBoolean("aio_detaily", p.detaily)
            putFloat("aio_detailySila", p.detailySila)
        }.apply()
        extraLoras = p.extraLoras
    }

    companion object {

        private const val MIGRATED = "migratedUltra"

        private const val MIGRATED_FULL = "migratedFullProfile2"
        private const val MIGRATED_TURBO = "migratedTurbo643"

        val DEFAULT_SERVER: String
            get() = cz.promptlab.h3video.BuildConfig.DEFAULT_SERVER

        const val HIGGS_PORT = 7860

        val SUGGESTED: List<Pair<String, String>>
            get() = parsePresets(cz.promptlab.h3video.BuildConfig.SERVER_PRESETS)

        fun parsePresets(raw: String): List<Pair<String, String>> = raw
            .split(';')
            .mapNotNull { part ->
                val p = part.split('|')
                val url = p.getOrNull(0)?.trim().orEmpty()
                if (url.isBlank()) null
                else url to (p.getOrNull(1)?.trim().orEmpty().ifBlank { url })
            }

        fun normalizeHiggsUrl(raw: String): String {
            var s = raw.trim().trimEnd('/')
            if (s.isEmpty()) return ""
            if (!s.startsWith("http://") && !s.startsWith("https://")) s = "http://$s"
            if (!s.substringAfter("://").contains(':')) s = "$s:$HIGGS_PORT"
            return s
        }

        fun normalizeUrl(raw: String, default: String = DEFAULT_SERVER): String {
            var s = bezPriponyComfy(raw.trim().trimEnd('/'))
            if (s.isEmpty()) return ""
            if (!s.startsWith("http://") && !s.startsWith("https://")) s = "http://$s"
            if (!s.substringAfter("://").contains(':')) {
                val host = s.substringAfter("://")
                val defHost = default.substringAfter("://").substringBefore(':')
                val defPort = default.substringAfterLast(':').toIntOrNull()
                s = if (defPort != null && host == defHost) "$s:$defPort" else "$s:8188"
            }
            return s
        }

        const val POCKET_PORT = 8197

        fun bezPortu(raw: String): Boolean {
            val s = bezPriponyComfy(raw.trim().trimEnd('/'))
            if (s.isEmpty()) return false
            return !s.substringAfter("://").substringBefore('/').contains(':')
        }

        fun sPortemPocket(raw: String): String {
            val s = normalizeUrl(raw, default = "")
            if (s.isEmpty()) return ""
            return s.substringBeforeLast(':') + ":$POCKET_PORT"
        }

        private fun bezPriponyComfy(s: String): String =
            if (s.endsWith("/comfy", ignoreCase = true)) s.dropLast("/comfy".length).trimEnd('/') else s
    }
}
