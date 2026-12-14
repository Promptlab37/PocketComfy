package cz.promptlab.h3video.beh

import cz.promptlab.h3video.comfy.AioBuilder
import cz.promptlab.h3video.comfy.AngleBuilder
import cz.promptlab.h3video.comfy.ComfyException
import cz.promptlab.h3video.comfy.DlssBuilder
import cz.promptlab.h3video.comfy.FaceSwapBuilder
import cz.promptlab.h3video.comfy.InpaintBuilder
import cz.promptlab.h3video.comfy.LongVideoBuilder
import cz.promptlab.h3video.comfy.RestoreBuilder
import cz.promptlab.h3video.comfy.SeedVr2Builder
import cz.promptlab.h3video.comfy.Trellis2Builder
import cz.promptlab.h3video.comfy.ZImageBuilder
import cz.promptlab.h3video.comfy.nabidka
import cz.promptlab.h3video.data.EditMotor
import cz.promptlab.h3video.data.InpaintRezim
import cz.promptlab.h3video.data.Mode
import cz.promptlab.h3video.data.t
import org.json.JSONObject
import java.io.File
import kotlin.random.Random

object StavbaGrafu {

    const val CHYBI_SEEDVC =
        "Na serveru chybí balík ComfyUI_Seed-VC a jeho modely v models/TTS – nainstaluj je a restartuj ComfyUI."

    const val CHYBI_PREVIS =
        "Na serveru chybí balík ComfyUI-PocketPrevis – nainstaluj ho v ComfyUI a restartuj server."

    private const val CHYBI_REFMODS =
        "Server neumí postavy z počítače ve filmu. Nahraj na něj záplatu server/patches/Minimax-H3-Latent-Continuation a restartuj ComfyUI."

    suspend fun sestav(
        z: ZadaniBehu,
        effective: cz.promptlab.h3video.data.GenParams,
        n: NahraneSoubory,
        uzly: UzlyServeru,
        platforma: PlatformaBehu,
        sablona: String? = null,
    ): HotovyGraf {
        val seed = effective.seed
        val params = z.params
        val names = n.obrazky
        val sbListRun = z.sbListRun

        val sbStopy = z.stopy { it.exists() || it in n.sbNahravky.keys }
        var vylepseneZadani: String? = null

        val editScene = z.editScene
        val t2i = z.t2i
        val h3ImageScene = z.h3ImageScene

        editScene?.selectedLora?.takeIf { it.name.isNotBlank() && it.strength > 0f }?.let { lora ->
            val compatibility = cz.promptlab.h3video.data.EditLoras.compatibility(
                editScene.motor, lora.name, uzly.loraMetadata(lora.name),
            )
            if (compatibility == cz.promptlab.h3video.data.LoraCompatibility.INCOMPATIBLE ||
                compatibility == cz.promptlab.h3video.data.LoraCompatibility.BUILT_IN
            ) throw ComfyException(t("Vybraná LoRA nepatří k tomuto editačnímu modelu nebo ji již používá základní workflow."))
        }

        val q21 = cz.promptlab.h3video.comfy.T2iModel.QWEN21
        val qwenUprava = editScene?.motor == EditMotor.QWEN21 && editScene.qwen21Vylepsit && editScene.prompt.isNotBlank()
        val qwenObrazek = editScene == null && t2i && effective.qwen21Vylepsit &&
            cz.promptlab.h3video.comfy.T2iModel.zId(effective.zimageModel) == q21 && effective.prompt.isNotBlank()

        val f3 = cz.promptlab.h3video.comfy.T2iModel.FLUX3
        val flux3UpravaOdv = editScene?.motor == EditMotor.FLUX3 && editScene.flux3Pup && editScene.prompt.isNotBlank()

        val flux3ObrazekOdv = editScene == null && t2i && effective.flux3Pup &&
            cz.promptlab.h3video.comfy.T2iModel.zId(effective.zimageModel) == f3 && effective.prompt.isNotBlank()
        val qwenVylepsovac: Pair<String, String>? = if (!qwenUprava && !qwenObrazek && !flux3UpravaOdv && !flux3ObrazekOdv) null else {
            val ip = cz.promptlab.h3video.comfy.ImagePromptBuilder

            val vstupy = uzly.objectInfo(ip.LOADER_CLASS)?.optJSONObject("input")?.optJSONObject("required")
            fun nab(k: String) = vstupy?.nabidka(k).orEmpty()
            val model = if (vstupy == null) null else ip.vyberModel(nab("model"))
            if (model == null) {
                platforma.vylepseniPreskoceno(
                    if (vstupy == null) cz.promptlab.h3video.data.VylepseniZadani.PRESKOCENO_UZLY
                    else cz.promptlab.h3video.data.VylepseniZadani.PRESKOCENO_MODEL,
                )
                null
            } else model to ip.vyberMmproj(model, nab("mmproj"))
        }

        val spoustece: List<String> by lazy {
            z.sbSpoustece.ifEmpty { LoryKaret.spousteceListu(z) { uzly.loraMetadata(it) } }
        }
        val h3ListPrompt: String? = if (h3ImageScene?.storyboard == true)
            cz.promptlab.h3video.data.SbList.seSpoustecem(
                navrhniListH3(uzly, platforma, h3ImageScene).also { vylepseneZadani = it }, spoustece,
            ) else null

        val sensenovaRun = (editScene?.motor == EditMotor.SENSENOVA && editScene.sensenovaVylepsit) ||
            (editScene == null && h3ImageScene == null && t2i && !sbListRun &&
                cz.promptlab.h3video.comfy.T2iModel.zId(effective.zimageModel) == cz.promptlab.h3video.comfy.T2iModel.SENSENOVA &&
                effective.sensenovaVylepsit)
        val sensenovaPe = if (!sensenovaRun) null else runCatching {
            uzly.objectInfo("CLIPLoader")?.optJSONObject("input")?.optJSONObject("required")?.nabidka("clip_name")
        }.getOrNull()?.let { cz.promptlab.h3video.comfy.H3ImagePe.odvazanyPe(it) }

        val h3Vylepsene: String? = if (h3ImageScene == null || h3ImageScene.storyboard || !h3ImageScene.vylepsit ||
            h3ImageScene.prompt.isBlank()) null else vylepsiH3PredBehem(uzly, platforma, h3ImageScene, names)
                ?.also { vylepseneZadani = it }
        val ipbV = cz.promptlab.h3video.comfy.ImagePromptBuilder
        val t2iModelV = cz.promptlab.h3video.comfy.T2iModel.zId(effective.zimageModel)
        val t2iPrompt: String = if (editScene == null && h3ImageScene == null && t2i && !sbListRun &&
            effective.obrazekVylepsit && effective.prompt.isNotBlank() &&
            (t2iModelV == cz.promptlab.h3video.comfy.T2iModel.KLEIN || t2iModelV == cz.promptlab.h3video.comfy.T2iModel.ERNIE ||
                t2iModelV == cz.promptlab.h3video.comfy.T2iModel.MING)
        ) {
            val model = llamaModelProVylepseni(uzly, platforma)
            if (model == null) effective.prompt
            else ipbV.ocisti(platforma.navrhAPockej(ipbV.proObrazek(t2iModelV, effective.prompt, model, Random.nextLong(1, 0xFFFFFFFFL)), 0.04f))
                .takeIf { it.isNotBlank() }?.also { vylepseneZadani = it } ?: effective.prompt
        } else effective.prompt

        val kleinEdit = if ((editScene?.motor == EditMotor.KLEIN || editScene?.motor == EditMotor.MING) &&
            editScene.vylepsit && editScene.prompt.isNotBlank()) llamaModelProVylepseni(uzly, platforma)?.let { model ->
            val vstupy = uzly.objectInfo(ipbV.LOADER_CLASS)?.optJSONObject("input")?.optJSONObject("required")
            val mmproj = vstupy?.nabidka("mmproj")?.let { ipbV.vyberMmproj(model, it) } ?: "None"
            val text = ipbV.drzTvar(ipbV.ocisti(platforma.navrhAPockej(ipbV.buildUprava(
                editScene.prompt.trim(), model, Random.nextLong(1, 0xFFFFFFFFL), pocetPredloh = names.size,
                mmproj = mmproj, obrazky = if (mmproj == "None") emptyList() else names,
            ), 0.04f)))
            if (text.isNotBlank()) { vylepseneZadani = text; editScene.copy(prompt = text) } else editScene
        } ?: editScene else editScene

        fun umi(trida: String): Boolean = runCatching { uzly.objectInfo(trida) != null }.getOrDefault(false)
        fun refModyNaServeru() {
            val kontext = runCatching { uzly.objectInfo("MiniMaxH3EasyContextSegments_SatoDive") }.getOrNull()
            if (kontext?.optJSONObject("input")?.optJSONObject("optional")?.has("refmods") != true ||
                runCatching { uzly.objectInfo("MiniMaxH3RefModStack") }.getOrNull() == null
            ) throw ComfyException("refmods chybi", t(CHYBI_REFMODS))
        }

        val sbHudba = z.sbHudba
        val talkFilm = z.talkFilm
        val sbFilmScene = z.sbFilmScene
        val interpScene = z.interpScene
        val inpaintScene = z.inpaintScene
        val workflow: JSONObject = when {

            h3ImageScene != null -> cz.promptlab.h3video.comfy.H3ImageBuilder.build(
                h3ImageScene, seed, if (h3ImageScene.storyboard) emptyList() else names,
                zadani = h3ListPrompt ?: h3Vylepsene ?: h3ImageScene.prompt.trim(),
            )

            editScene != null -> when (editScene.motor) {
                EditMotor.KLEIN -> cz.promptlab.h3video.comfy.KleinEditBuilder.build(kleinEdit ?: editScene, seed, names)
                EditMotor.QWEN21 -> cz.promptlab.h3video.comfy.Qwen21EditBuilder.build(editScene, seed, names)
                EditMotor.FLUX3 -> cz.promptlab.h3video.comfy.Flux3EditBuilder.build(editScene, seed, names,

                    pupSystem = if (editScene.flux3Pup && (!flux3UpravaOdv || qwenVylepsovac != null))
                        cz.promptlab.h3video.comfy.Flux3Pup.systemovy("i2i") else null,
                    pupOdvazany = if (flux3UpravaOdv) qwenVylepsovac else null)

                EditMotor.H3IMAGE -> cz.promptlab.h3video.comfy.H3ImageBuilder.build(editScene.jakoH3Image(), seed, names)
                EditMotor.MING -> cz.promptlab.h3video.comfy.MingBuilder.edit((kleinEdit ?: editScene).prompt.trim(), names, seed)
                EditMotor.SENSENOVA -> cz.promptlab.h3video.comfy.SenseNovaBuilder.edit(
                    editScene.prompt.trim(), names, seed,
                    cz.promptlab.h3video.comfy.SenseNovaBuilder.Volby(
                        turbo = editScene.sensenovaTurbo, vylepsit = editScene.sensenovaVylepsit,
                        samooprava = editScene.sensenovaSamooprava, odvazanyPe = sensenovaPe,
                    ),
                )
            }

            z.upscaleScene != null -> when (z.upscaleScene.metoda) {
                cz.promptlab.h3video.data.UpscaleMetoda.DLSS -> DlssBuilder.build(z.upscaleScene, names)
                cz.promptlab.h3video.data.UpscaleMetoda.CHYTRE ->
                    cz.promptlab.h3video.comfy.SmartUpscaleBuilder.build(z.upscaleScene, seed, names)
                cz.promptlab.h3video.data.UpscaleMetoda.REALNA -> cz.promptlab.h3video.comfy.RealFotoBuilder.build(z.upscaleScene, names)
                cz.promptlab.h3video.data.UpscaleMetoda.KANDINSKY -> cz.promptlab.h3video.comfy.KandinskySrBuilder.build(z.upscaleScene, names)
                else -> SeedVr2Builder.build(z.upscaleScene, seed, names)
            }

            t2i && sbListRun -> ZImageBuilder.buildStoryboard(
                navrhniList(uzly, platforma, effective, spoustece),
                cz.promptlab.h3video.comfy.T2iModel.STORYBOARD.pomerProBeh(effective.aspect), seed,
                userLoras = cz.promptlab.h3video.data.ImageLoras.selected(effective),
                kroky = ZImageBuilder.vzorkovani(effective).first,
                cfg = ZImageBuilder.vzorkovani(effective).second,
            )

            t2i -> ZImageBuilder.build(
                t2iPrompt, effective.aspect, seed,
                model = effective.zimageModel,
                userLoras = cz.promptlab.h3video.data.ImageLoras.selected(effective),
                kroky = ZImageBuilder.vzorkovani(effective).first,
                cfg = ZImageBuilder.vzorkovani(effective).second,
                qwen2k = effective.qwen21Dvak,
                qwenDetailer = effective.qwen21Detailer,
                sensenova = cz.promptlab.h3video.comfy.SenseNovaBuilder.Volby(
                    turbo = effective.sensenovaTurbo, vylepsit = effective.sensenovaVylepsit,
                    samooprava = effective.sensenovaSamooprava, odvazanyPe = sensenovaPe,
                ),

                flux3Pup = effective.flux3Pup && (!flux3ObrazekOdv || qwenVylepsovac != null),
                flux3PupOdvazany = if (flux3ObrazekOdv) qwenVylepsovac else null,

                flux3Encoder = if (cz.promptlab.h3video.comfy.T2iModel.zId(effective.zimageModel) != f3) null
                else runCatching {
                    uzly.objectInfo("CLIPLoader")?.optJSONObject("input")?.optJSONObject("required")?.nabidka("clip_name")
                }.getOrNull()?.let { ZImageBuilder.odvazanyEncoderFlux3(it) },
            )

            effective.mode == Mode.THREESTEP -> cz.promptlab.h3video.comfy.ThreeStepBuilder.build(
                effective.prompt, effective.seconds.toDouble(), effective.aspect, seed,
                rychlaPozornost = effective.pozornost != cz.promptlab.h3video.data.Pozornost.PLNA,
                lory = effective.extraLoras,
                reference = names,
                nastaveni = cz.promptlab.h3video.comfy.ThreeStepBuilder.Nastaveni.z(effective),
            )

            sbHudba != null -> {
                val dialogySoubor = sbHudba.dialogySoubor.ifBlank { sbHudba.soubor }
                val dialogySlozka = if (sbHudba.dialogySoubor.isBlank()) sbHudba.slozka else sbHudba.dialogySlozka
                for ((soubor, slozka) in listOf(sbHudba.soubor to sbHudba.slozka, dialogySoubor to dialogySlozka)) {
                    val url = uzly.viewUrl(soubor, slozka, "output")
                    if (uzly.existuje(url) == false) throw ComfyException("film chybi", t("Film už na serveru není."))
                }
                for (trida in listOf(cz.promptlab.h3video.comfy.SbHudbaBuilder.DUCK_CLASS, cz.promptlab.h3video.comfy.SbHudbaBuilder.SPOJ_CLASS)) {
                    if (uzly.objectInfo(trida) == null)
                        throw ComfyException("chybi $trida", t(cz.promptlab.h3video.comfy.SbHudbaBuilder.CHYBI_BALIK))
                }
                cz.promptlab.h3video.comfy.SbHudbaBuilder.build(
                    cz.promptlab.h3video.comfy.SbHudbaBuilder.zVystupu(sbHudba.soubor, sbHudba.slozka),
                    cz.promptlab.h3video.comfy.SbHudbaBuilder.zVystupu(dialogySoubor, dialogySlozka),
                    sbHudba.styl, sbHudba.sekundy, sbHudba.podReciDb, sbHudba.seed, sbHudba.prefix,
                )
            }

            talkFilm != null -> {
                if (talkFilm.refMody.isNotEmpty()) refModyNaServeru()
                vylepseneZadani = cz.promptlab.h3video.data.NahledZadani.zUseku(talkFilm.zadani)
                val grafFilmu = cz.promptlab.h3video.comfy.SbFilmBuilder.buildFilm(
                    talkFilm.scena, talkFilm.useky, talkFilm.zadani, names,
                    talkFilm.scena.pomer.kod, seed,
                    stopy = sbStopy,
                    pozornost = effective.pozornost, shiftZvuk = effective.shiftAudio.toDouble(),
                    vyrovnatZvuk = umi(cz.promptlab.h3video.comfy.SbHudbaBuilder.DUCK_CLASS),
                )
                if (talkFilm.scenar != null) cz.promptlab.h3video.data.ScenarFilm.doGrafu(grafFilmu, talkFilm, n.sbNahravky)
                else cz.promptlab.h3video.data.TalkFilm.doGrafu(grafFilmu, talkFilm, n.sbNahravky)
            }

            sbFilmScene != null -> {
                cz.promptlab.h3video.data.SbPromptyTok.rozporyPanelu(sbFilmScene) { it.exists() || it in n.sbNahravky.keys }.firstOrNull()?.let {
                    throw ComfyException("prompt nesedi", t("Prompt nesedí se storyboardem — %s Napiš prompty znovu.").format(it))
                }
                if (sbFilmScene.uploadImages.any { it.absolutePath in sbFilmScene.refModFotek }) refModyNaServeru()
                val sbScena = if (sbFilmScene.lory.isEmpty()) sbFilmScene else {
                    val naServeru = runCatching { uzly.loraNames() }.getOrNull()
                    if (naServeru == null) sbFilmScene
                    else sbFilmScene.copy(lory = cz.promptlab.h3video.data.SbLory.platne(sbFilmScene.lory, naServeru))
                }
                val hlavyListu = platforma.hlavyNaListu(sbScena, names)
                vylepseneZadani = cz.promptlab.h3video.data.NahledZadani.zUseku(sbFilmScene.zadaniUseku)
                cz.promptlab.h3video.data.SbDialogy.doplnGraf(
                    cz.promptlab.h3video.comfy.SbFilmBuilder.buildFilm(
                        sbScena, sbFilmScene.useky, sbFilmScene.zadaniUseku, names,
                        sbFilmScene.pomer.kod, seed,
                        stopy = sbStopy,
                        hlavy = hlavyListu,
                        rozmazatTvareNaServeru = hlavyListu.isEmpty() && cz.promptlab.h3video.data.SbTvareListu.plati(sbScena) &&
                            runCatching { cz.promptlab.h3video.data.SbTvareListu.UZLY.all { uzly.objectInfo(it) != null } }.getOrDefault(false),
                        pozornost = effective.pozornost, shiftZvuk = effective.shiftAudio.toDouble(),
                        vyrovnatZvuk = umi(cz.promptlab.h3video.comfy.SbHudbaBuilder.DUCK_CLASS),
                        dvaPruchodyNaServeru = (sbScena.model != cz.promptlab.h3video.data.SbModel.SINGULARITY || runCatching {
                            uzly.objectInfo(cz.promptlab.h3video.comfy.SbFilmBuilder.REFINE_CLASS)?.getJSONObject("input")
                                ?.getJSONObject("required")?.nabidka("latent_upscale_model")
                                ?.contains(cz.promptlab.h3video.comfy.SbFilmBuilder.ZVETSOVAC_LATENTU) == true
                        }.getOrDefault(false)).also { ok ->
                            if (!ok) throw ComfyException("singularity chybi", t(cz.promptlab.h3video.comfy.SbFilmBuilder.CHYBI_DVA_PRUCHODY))
                        },
                        adalnRef2va = cz.promptlab.h3video.comfy.SbFilmBuilder.drziHlasMoznost(sbScena) && sbScena.drziHlas && runCatching {
                            uzly.objectInfo(cz.promptlab.h3video.comfy.SbFilmBuilder.ADALN_CLASS)?.getJSONObject("input")
                                ?.getJSONObject("required")?.nabidka("ref2va")?.contains(cz.promptlab.h3video.comfy.SbFilmBuilder.ADALN_REF2VA) == true
                        }.getOrDefault(false),
                    ),
                    sbStopy, n.sbNahravky,
                    cz.promptlab.h3video.comfy.SbFilmBuilder.N_KONTEXT, cz.promptlab.h3video.comfy.SbFilmBuilder.N_MEDIA,
                    zamcena = sbFilmScene.zamcenaStopa,
                    idMluvcich = cz.promptlab.h3video.data.SbFilmPrepis.idMluvcich(sbFilmScene.panely),
                )
            }

            z.longMmScene != null -> {
                val longMmScene = z.longMmScene.copy(
                    pozornost = when (effective.pozornost) {
                        cz.promptlab.h3video.data.Pozornost.SAGE -> cz.promptlab.h3video.data.LongMmPozornost.SAGE
                        cz.promptlab.h3video.data.Pozornost.KITCHEN -> cz.promptlab.h3video.data.LongMmPozornost.KITCHEN
                        cz.promptlab.h3video.data.Pozornost.PLNA -> cz.promptlab.h3video.data.LongMmPozornost.PLNA
                    },
                    shiftZvuk = effective.shiftAudio.toDouble(),
                )
                if (longMmScene.rezim == cz.promptlab.h3video.data.LongMmRezim.PRVNI)
                    cz.promptlab.h3video.comfy.LongMmBuilder.buildPrvni(longMmScene, seed, names)
                else cz.promptlab.h3video.comfy.LongMmBuilder.buildDalsi(longMmScene, seed, n.video.orEmpty(), names)
            }

            z.danceScene != null ->
                cz.promptlab.h3video.comfy.DanceBuilder.build(z.danceScene, seed, names.firstOrNull().orEmpty(), n.danceHudba)

            z.berniniScene != null ->
                cz.promptlab.h3video.comfy.BerniniBuilder.build(z.berniniScene, seed, n.berniniVideo, names.firstOrNull())

            z.previsScene != null -> {
                if (!umi(cz.promptlab.h3video.comfy.H3ControlNetBuilder.PREVIS_CLASS)) throw ComfyException("previs chybi", t(CHYBI_PREVIS))
                cz.promptlab.h3video.comfy.H3ControlNetBuilder.buildPrevis(z.previsScene, seed, names, pozornost = effective.pozornost)
            }

            z.cnScene != null ->
                cz.promptlab.h3video.comfy.H3ControlNetBuilder.build(z.cnScene, seed, n.cnVideo, pozornost = effective.pozornost)

            z.scailScene != null ->
                cz.promptlab.h3video.comfy.ScailBuilder.build(z.scailScene, seed, names.firstOrNull().orEmpty(), n.scailVideo)

            interpScene != null && interpScene.rezim == cz.promptlab.h3video.data.VylepseniRezim.OBNOVIT ->
                cz.promptlab.h3video.comfy.ObnovaDetailuBuilder.build(interpScene, n.interpVideo, seed)
            interpScene != null -> cz.promptlab.h3video.comfy.InterpolaceBuilder.build(interpScene, n.interpVideo)

            z.hlasScene != null -> {
                if (!umi(cz.promptlab.h3video.comfy.HlasBuilder.CLASS)) throw ComfyException("seedvc chybi", t(CHYBI_SEEDVC))
                if (!umi(cz.promptlab.h3video.comfy.HlasBuilder.ZVUK_DO_VIDEA)) throw ComfyException("previs chybi", t(CHYBI_PREVIS))
                cz.promptlab.h3video.comfy.HlasBuilder.build(n.hlasVideo, n.hlasUkazka)
            }

            z.rychlostScene != null -> {
                if (!umi(cz.promptlab.h3video.comfy.RychlostBuilder.CLASS))
                    throw ComfyException("rychlost chybi", t(cz.promptlab.h3video.comfy.RychlostBuilder.CHYBI_BALIK))
                cz.promptlab.h3video.comfy.RychlostBuilder.build(z.rychlostScene, n.rychlostVideo)
            }

            z.animateScene != null ->
                cz.promptlab.h3video.comfy.AnimateBuilder.build(z.animateScene, seed, names.firstOrNull().orEmpty(), n.animateVideo)

            z.musicScene != null -> cz.promptlab.h3video.comfy.HudbaBuilder.build(z.musicScene, seed, n.hudbaPredloha)

            z.angleScene != null -> AngleBuilder.build(
                seed, names, azimut = z.angleScene.azimut, vyska = z.angleScene.vyska, odstup = z.angleScene.odstup,
            )

            z.restoreScene != null -> RestoreBuilder.build(
                seed, names, pokyn = z.restoreScene.pokyn, doostrit = z.restoreScene.doostrit,
                nasobek = z.restoreScene.doostritNasobek, verne = z.restoreScene.verne,
            )

            z.swapScene != null -> FaceSwapBuilder.build(
                z.swapScene.motor, seed, names, telo = z.swapScene.cast == cz.promptlab.h3video.data.SwapCast.TELO,
            )

            z.model3dScene != null -> Trellis2Builder.build(z.model3dScene, seed, names, umi(Trellis2Builder.TRIDA_UKLIDU))

            z.longScene != null -> LongVideoBuilder.build(z.longScene, effective, seed, n.video, names)

            inpaintScene?.rezim == InpaintRezim.ODSTRANIT -> InpaintBuilder.buildOdstraneni(seed, names)

            inpaintScene != null && !inpaintScene.rezim.chceMasku -> {
                val (w, h) = rozmerZ(platforma, inpaintScene.source)
                InpaintBuilder.buildRozsireni(inpaintScene, seed, names, w, h)
            }

            inpaintScene != null -> InpaintBuilder.build(
                inpaintScene.model, inpaintScene.prompt, seed, names,
                lora = inpaintScene.lora.takeIf {
                    cz.promptlab.h3video.data.loryProModel(inpaintScene.model, listOf(it)).isNotEmpty()
                }.orEmpty(),
                loraSila = inpaintScene.loraSila,
                sila = inpaintScene.sila,
            )

            z.aioScene != null && z.aioScene.mode == cz.promptlab.h3video.data.AioMode.UPSCALE &&
                z.aioScene.upscaler == cz.promptlab.h3video.data.Upscaler.RECAVSR ->
                cz.promptlab.h3video.comfy.RecavsrBuilder.build(z.aioScene, n.video)

            z.aioScene != null -> AioBuilder.build(
                sablona ?: throw ComfyException("sablona chybi", t("Chybí šablona balíku All in One.")),
                effective, z.aioScene, names, n.video, audios = n.talkZvuky,
            )

            params.mode == Mode.TALK -> AioBuilder.buildTalk(
                sablona ?: throw ComfyException("sablona chybi", t("Chybí šablona balíku All in One.")), effective,
                prompt = effective.prompt, frames = effective.frames, images = names, audios = n.talkZvuky,
                refMods = z.talkRefMods,
            )

            else -> throw ComfyException(t("Tahle karta už v aplikaci není."))
        }

        qwenVylepsovac?.takeIf { qwenUprava || qwenObrazek }?.let { (model, mmproj) ->
            val v = cz.promptlab.h3video.comfy.Qwen21Vylepsovac
            if (qwenUprava) v.zapoj(
                workflow, cz.promptlab.h3video.comfy.Qwen21EditBuilder.N_TEXT, editScene!!.prompt,
                v.system(uprava = true), seed, model, mmproj, names.filter { it.isNotBlank() },
            ) else v.zapoj(
                workflow, ZImageBuilder.N_Q21_TEXT, effective.prompt,
                v.system(uprava = false), seed, model, mmproj,
            )
        }
        val planovaneKroky = when {
            h3ImageScene != null -> cz.promptlab.h3video.comfy.H3ImageBuilder.STEPS
            z.model3dScene != null -> Trellis2Builder.STEPS_CELKEM
            z.restoreScene != null -> RestoreBuilder.STEPS
            z.angleScene != null -> AngleBuilder.STEPS
            editScene?.motor == EditMotor.QWEN21 -> editScene.qwen21Steps
            editScene?.motor == EditMotor.FLUX3 -> cz.promptlab.h3video.comfy.Flux3EditBuilder.KROKY
            editScene?.motor == EditMotor.SENSENOVA -> cz.promptlab.h3video.comfy.SenseNovaBuilder.kroky(editScene.sensenovaTurbo)
            editScene?.motor == EditMotor.MING -> cz.promptlab.h3video.comfy.MingBuilder.KROKY
            sbFilmScene != null -> sbFilmScene.kroky * sbFilmScene.useky.size
            talkFilm != null -> talkFilm.scena.kroky * talkFilm.useky.size
            sbHudba != null -> cz.promptlab.h3video.comfy.SbHudbaBuilder.STEPS
            z.musicScene != null -> z.musicScene.kroky
            else -> effective.steps
        }
        var tridy = tridyUzlu(z, workflow)

        val nahled = cz.promptlab.h3video.comfy.NahledQwen21
        if (nahled.jeQwen21(workflow) && nahled.serverUmi(runCatching { uzly.objectInfo("ModelPreviewOverrideKJ") }.getOrNull())) {
            val pred = workflow.keys().asSequence().toSet()
            nahled.vloz(workflow)
            val nove = workflow.keys().asSequence().filter { it !in pred }.associateWith { "ModelPreviewOverrideKJ" }
            if (tridy.isNotEmpty()) tridy = tridy + nove
        }
        return HotovyGraf(workflow, seed, planovaneKroky, tridy, vylepseneZadani)
    }

    fun tridyUzlu(z: ZadaniBehu, workflow: JSONObject): Map<String, String> {
        var nodeClasses: Map<String, String> = emptyMap()
        if (z.jedeNaAio) nodeClasses = AioBuilder.nodeClasses(workflow)
        z.editScene?.let { e ->
            nodeClasses = when (e.motor) {
                EditMotor.KLEIN -> cz.promptlab.h3video.comfy.KleinEditBuilder.nodeClasses(workflow)
                EditMotor.QWEN21 -> cz.promptlab.h3video.comfy.Qwen21EditBuilder.nodeClasses(workflow)
                EditMotor.FLUX3 -> cz.promptlab.h3video.comfy.Flux3EditBuilder.nodeClasses(workflow)
                EditMotor.H3IMAGE -> cz.promptlab.h3video.comfy.H3ImageBuilder.nodeClasses(workflow)
                EditMotor.SENSENOVA, EditMotor.MING -> ZImageBuilder.nodeClasses(workflow)
            }
        }
        if (z.upscaleScene != null) nodeClasses = SeedVr2Builder.nodeClasses(workflow)
        if (z.t2i) nodeClasses = ZImageBuilder.nodeClasses(workflow)
        if (z.h3ImageScene != null) nodeClasses = cz.promptlab.h3video.comfy.H3ImageBuilder.nodeClasses(workflow)
        if (z.musicScene != null) nodeClasses = cz.promptlab.h3video.comfy.HudbaBuilder.nodeClasses(workflow)
        if (z.restoreScene != null) nodeClasses = RestoreBuilder.nodeClasses(workflow)
        if (z.angleScene != null) nodeClasses = AngleBuilder.nodeClasses(workflow)
        if (z.swapScene != null) nodeClasses = FaceSwapBuilder.nodeClasses(workflow)
        if (z.inpaintScene != null) nodeClasses = InpaintBuilder.nodeClasses(workflow)
        if (z.longScene != null) nodeClasses = LongVideoBuilder.nodeClasses(workflow)
        if (z.model3dScene != null) nodeClasses = Trellis2Builder.nodeClasses(workflow)
        if (z.danceScene != null) nodeClasses = cz.promptlab.h3video.comfy.DanceBuilder.nodeClasses(workflow)
        if (z.longMmScene != null) nodeClasses = cz.promptlab.h3video.comfy.LongMmBuilder.nodeClasses(workflow)
        if (z.sbFilmScene != null || z.talkFilm != null || z.sbHudba != null) nodeClasses =
            cz.promptlab.h3video.comfy.SbFilmBuilder.nodeClasses(workflow)
        if (z.animateScene != null) nodeClasses = cz.promptlab.h3video.comfy.AnimateBuilder.nodeClasses(workflow)
        if (z.hlasScene != null) nodeClasses = cz.promptlab.h3video.comfy.HlasBuilder.nodeClasses(workflow)

        if (z.rychlostScene != null) nodeClasses = cz.promptlab.h3video.comfy.InterpolaceBuilder.nodeClasses(workflow)
        if (z.interpScene != null) nodeClasses =
            if (z.interpScene.rezim == cz.promptlab.h3video.data.VylepseniRezim.OBNOVIT)
                cz.promptlab.h3video.comfy.ObnovaDetailuBuilder.nodeClasses(workflow)
            else cz.promptlab.h3video.comfy.InterpolaceBuilder.nodeClasses(workflow)
        if (z.scailScene != null) nodeClasses = cz.promptlab.h3video.comfy.ScailBuilder.nodeClasses(workflow)
        if (z.cnScene != null || z.previsScene != null) nodeClasses =
            cz.promptlab.h3video.comfy.H3ControlNetBuilder.nodeClasses(workflow)
        if (z.berniniScene != null) nodeClasses = cz.promptlab.h3video.comfy.BerniniBuilder.nodeClasses(workflow)
        return nodeClasses
    }

    private fun rozmerZ(platforma: PlatformaBehu, f: File?): Pair<Int, Int> =
        f?.let { platforma.rozmeryObrazku(it) } ?: (0 to 0)

    fun llamaModelProVylepseni(uzly: UzlyServeru, platforma: PlatformaBehu): String? {
        val ipb = cz.promptlab.h3video.comfy.ImagePromptBuilder
        val spec = uzly.objectInfo(ipb.LOADER_CLASS)
            ?: return null.also { platforma.vylepseniPreskoceno(cz.promptlab.h3video.data.VylepseniZadani.PRESKOCENO_UZLY) }
        return ipb.vyberModel(spec.optJSONObject("input")?.optJSONObject("required")?.nabidka("model").orEmpty())
            ?: return null.also { platforma.vylepseniPreskoceno(cz.promptlab.h3video.data.VylepseniZadani.PRESKOCENO_MODEL) }
    }

    suspend fun vylepsiH3PredBehem(
        uzly: UzlyServeru, platforma: PlatformaBehu, s: cz.promptlab.h3video.data.H3ImageScene, jmena: List<String>,
    ): String? {
        val pe = cz.promptlab.h3video.comfy.H3ImagePe
        val ipb = cz.promptlab.h3video.comfy.ImagePromptBuilder
        val prompty = cz.promptlab.h3video.comfy.H3ImageBuilder.prompty()
        val zadani = s.prompt.trim()
        val fotky = s.uploadImages
        val pomery = fotky.map { f -> platforma.rozmeryObrazku(f) ?: (0 to 0) }
        val fotkyJmena = jmena.take(fotky.size)
        platforma.faze(t("Vylepšuji zadání"), 0.03f)
        val heretic = runCatching {
            uzly.objectInfo("CLIPLoader")?.optJSONObject("input")?.optJSONObject("required")?.nabidka("clip_name")
        }.getOrNull()?.let { pe.odvazanyPe(it) }
        val vysledek = if (heretic != null) {
            var text: String? = null
            for (pokus in 0 until pe.POKUSU) {
                val wf = pe.grafOficialni(prompty, zadani, pomery, fotkyJmena, heretic, Random.nextLong(1, 0xFFFFFFFFL))
                text = pe.popis(platforma.navrhAPockej(wf, 0.04f + 0.02f * pokus))
                if (text != null) break
            }
            text
        } else {
            val model = llamaModelProVylepseni(uzly, platforma)
                ?: return null.also { platforma.konecPredkroku() }
            val vstupy = uzly.objectInfo(ipb.LOADER_CLASS)?.optJSONObject("input")?.optJSONObject("required")
            val mmproj = if (fotky.isEmpty()) "None" else vstupy?.nabidka("mmproj")?.let { ipb.vyberMmproj(model, it) } ?: "None"
            val wf = ipb.graf(
                pe.zadani(prompty, zadani, pomery), model, Random.nextLong(1, 0xFFFFFFFFL), pe.system(prompty, fotky.isNotEmpty()),
                maxTokens = pe.MAX_TOKENU, teplota = 0.7, mmproj = mmproj,
                obrazky = if (mmproj == "None") emptyList() else fotkyJmena,
                nCtx = if (fotky.isEmpty()) pe.KONTEXT_T2I else pe.KONTEXT_EDIT,
            )
            pe.popis(platforma.navrhAPockej(wf, 0.04f))
        }
        platforma.konecPredkroku()
        return vysledek
    }

    suspend fun navrhniListH3(uzly: UzlyServeru, platforma: PlatformaBehu, s: cz.promptlab.h3video.data.H3ImageScene): String {
        val ipb = cz.promptlab.h3video.comfy.ImagePromptBuilder
        val list = cz.promptlab.h3video.data.H3ImageList
        val n = s.panely.pocet
        platforma.faze(t("Krok 1 ze 2: navrhuji %d záběrů z děje").format(n), 0.03f)
        val spec = uzly.objectInfo(ipb.LOADER_CLASS) ?: throw ComfyException(
            "llama uzel chybi", t("Server nemá uzly llama.cpp — bez nich návrh záběrů nejede."),
        )
        val nabidka = spec.optJSONObject("input")?.optJSONObject("required")?.nabidka("model").orEmpty()
        val model = ipb.vyberModel(nabidka) ?: throw ComfyException(
            "zadny model", t("V models/LLM není žádný GGUF model, ze kterého by šlo psát."),
        )
        var prompt: String? = null
        for (pokus in 0 until 3) {
            val wf = ipb.graf(
                list.zadaniNavrhu(s.dej, s.panely), model, Random.nextLong(1, 0xFFFFFFFFL),
                cz.promptlab.h3video.data.SbFilmPlan.SYSTEM_NAVRH, maxTokens = list.maxTokenu(s.panely), teplota = 0.7,
                nCtx = 8192,
            )
            val text = platforma.navrhAPockej(wf, 0.04f + 0.03f * pokus)
            if (text.contains(cz.promptlab.h3video.data.NezletiliPojistka.ZNACKA)) throw ComfyException(
                "minor refused", cz.promptlab.h3video.data.NezletiliPojistka.HLASKA,
            )
            prompt = list.precti(text, s.panely)?.let { list.prompt(it, s.panely, s.tvarPanelu) }
            if (prompt != null) break
        }
        platforma.konecPredkroku()
        platforma.faze(t("Krok 2 ze 2: kreslím storyboard"), null)
        return prompt ?: throw ComfyException(
            "navrh bez $n zaberu", t("Návrh nemá %d záběrů pro storyboard. Zkus to znovu.").format(n),
        )
    }

    suspend fun navrhniList(
        uzly: UzlyServeru, platforma: PlatformaBehu, p: cz.promptlab.h3video.data.GenParams, spoustece: List<String>,
    ): String {
        val ipb = cz.promptlab.h3video.comfy.ImagePromptBuilder
        platforma.faze(t("Krok 1 ze 2: navrhuji 9 záběrů z děje"), 0.03f)
        val spec = uzly.objectInfo(ipb.LOADER_CLASS) ?: throw ComfyException(
            "llama uzel chybi", t("Server nemá uzly llama.cpp — bez nich návrh záběrů nejede."),
        )
        val nabidka = spec.optJSONObject("input")?.optJSONObject("required")?.nabidka("model").orEmpty()
        val model = ipb.vyberModel(nabidka) ?: throw ComfyException(
            "zadny model", t("V models/LLM není žádný GGUF model, ze kterého by šlo psát."),
        )
        val pomer = cz.promptlab.h3video.comfy.T2iModel.STORYBOARD.pomerProBeh(p.aspect).label
        var prompt: String? = null
        for (pokus in 0 until 2) {
            val text = platforma.navrhAPockej(ipb.buildNavrhListu(p.prompt, model, Random.nextLong(1, 0xFFFFFFFFL)),
                if (pokus == 0) 0.04f else 0.09f)
            if (text.contains(cz.promptlab.h3video.data.NezletiliPojistka.ZNACKA)) throw ComfyException(
                "minor refused", cz.promptlab.h3video.data.NezletiliPojistka.HLASKA,
            )
            prompt = cz.promptlab.h3video.data.SbList.promptZNavrhu(text, p.prompt, pomer)
                ?.let { cz.promptlab.h3video.data.SbList.seSpoustecem(it, spoustece) }
            if (prompt != null) break
        }
        platforma.konecPredkroku()
        platforma.faze(t("Krok 2 ze 2: kreslím storyboard"), null)
        return prompt ?: throw ComfyException(
            "navrh bez 9 zaberu", t("Návrh nemá 9 záběrů pro storyboard. Zkus to znovu."),
        )
    }
}
