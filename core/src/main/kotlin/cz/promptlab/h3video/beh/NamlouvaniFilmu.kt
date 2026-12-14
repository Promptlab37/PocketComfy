package cz.promptlab.h3video.beh

import cz.promptlab.h3video.comfy.ComfyException
import cz.promptlab.h3video.data.DramaPodani
import cz.promptlab.h3video.data.HlasovyModel
import cz.promptlab.h3video.data.ObsazeniHlasu
import cz.promptlab.h3video.data.SbDialogy
import cz.promptlab.h3video.data.SbFilmPrepis
import cz.promptlab.h3video.data.SbFilmScene
import cz.promptlab.h3video.data.SbNamlouvani
import cz.promptlab.h3video.data.SbZpev
import cz.promptlab.h3video.data.VoiceSource
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.higgs.HiggsClient
import cz.promptlab.h3video.higgs.HiggsEmoce
import org.json.JSONObject
import java.io.File

object NamlouvaniFilmu {

    interface Hlasy {

        suspend fun higgs(text: String, hlas: VoiceSource, nastaveni: HiggsEmoce.Nastaveni, jazyk: String, cil: File): File

        suspend fun drama(voiceId: String, text: String, smer: String, seed: Long, cil: File): File

        suspend fun nahraj(f: File): String

        fun delkaS(f: File): Double = 0.0
    }

    data class Vysledek(val scena: SbFilmScene, val nahravka: SbDialogy.Nahravka, val klic: String, val jmeno: String)

    suspend fun namluv(
        s: SbFilmScene, panel: Int, index: Int, hlasy: Hlasy, slozka: File,
        existuje: (File) -> Boolean = { it.exists() },
    ): Vysledek {
        val r = SbNamlouvani.fronta(s, panel, index, existuje).firstOrNull { it.panel == panel && it.index == index }
            ?: throw ComfyException("replika", t("Replika %d v panelu %d neexistuje.").format(index + 1, panel))
        val hlas = SbDialogy.hlasMluvciho(s, r.kdo)
            ?: throw ComfyException("hlas", t("Vyber hlas pro %s.").format(r.kdo))
        val pokus = SbDialogy.pokusRepliky(s, r, hlas.klic)
        val podani = SbDialogy.podaniKNamluveni(s, r)

        val text = SbZpev.bezNot(r.text)
        val cil = File(slozka, "replika_${r.panel}_${r.index}_${cz.promptlab.h3video.util.jedinecnyCas()}.wav")
        val n = if (SbDialogy.modelRepliky(s, r.panel, r.index) == HlasovyModel.DRAMA) {
            val lib = hlas as? VoiceSource.Library
                ?: throw ComfyException("drama", t("Drama umí jen hlasy z knihovny (k vlastnímu vzorku chybí přepis). Vyber hlas z knihovny, nebo repliku namluv Higgsem."))
            val smer = SbDialogy.dramaSmer(s, r)
            hlasy.drama(lib.voiceId, text, smer, DramaPodani.seed(r.text, hlas.klic, pokus), cil)
            SbNamlouvani.zmerNahravku(cil, r.text, hlas.klic, pokus, zHiggse = true, delkaS = hlasy::delkaS)
                ?.copy(tagy = SbDialogy.otiskDramy(smer), model = HlasovyModel.DRAMA.klic, teplota = 1.0)
                ?: throw ComfyException("drama ticho", t("Drama vrátila nahrávku bez řeči, namluv znovu."))
        } else {
            val jazyk = HiggsClient.jazykProHiggs(ObsazeniHlasu.kodJazyka(SbFilmPrepis.jazykFilmu(s)))
            val nastaveni = HiggsEmoce.nastaveni(r.text, hlas.klic, podani, pokus, null, emoce = true)
            hlasy.higgs(text, hlas, nastaveni, jazyk, cil)
            SbNamlouvani.zmerNahravku(cil, r.text, hlas.klic, pokus, zHiggse = true, delkaS = hlasy::delkaS)
                ?.copy(tagy = podani.otisk())
                ?: throw ComfyException("higgs ticho", t("Higgs vrátil nahrávku bez řeči, namluv znovu."))
        }
        val jmeno = hlasy.nahraj(n.soubor)
        val ulozena = n.copy(soubor = File(jmeno))
        val jmenoSouboru = File(jmeno).name
        val ex: (File) -> Boolean = { it.name == jmenoSouboru || existuje(it) }
        val klic = SbDialogy.klic(r.panel, r.index)
        val s2 = SbNamlouvani.uloz(s, r.panel, r.index, ulozena, ex)

        val zapis = JSONObject(s2.nahravky.getValue(klic)).put("soubor", jmeno).toString()
        val s3 = s2.copy(nahravky = s2.nahravky + (klic to zapis))
        return Vysledek(PredkrokyFilmu.prepoctiZadani(s3, ex), ulozena, klic, jmeno)
    }
}
