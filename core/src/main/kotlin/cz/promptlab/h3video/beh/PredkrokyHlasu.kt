package cz.promptlab.h3video.beh

import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.higgs.HiggsClient
import cz.promptlab.h3video.higgs.HiggsEmoce
import cz.promptlab.h3video.higgs.HiggsLauncher
import java.io.File

object PredkrokyHlasu {

    fun higgs(
        klient: HiggsClient,
        text: String,
        hlasId: String?,
        vzorek: File?,
        klicHlasu: String,
        pokus: Int,
        cil: File,
        podani: String = "",
        jazyk: String = "cs",
        prubeh: (Float) -> Unit = {},
    ): File {

        val nastaveni = HiggsEmoce.nastaveni(
            text, klicHlasu, HiggsEmoce.zPodani(podani), pokus, null, emoce = podani.isNotBlank(),
        )
        val jobId = when {
            hlasId != null -> klient.speak(text, hlasId, nastaveni)
            vzorek != null -> klient.clone(text, vzorek, nastaveni, jazyk)
            else -> throw IllegalStateException(t("Postava nemá vybraný hlas."))
        }

        repeat(450) {
            val job = klient.job(jobId)
            prubeh(job.progress)
            if (job.failed) throw IllegalStateException(job.error.ifBlank { t("Namluvení se nepovedlo.") })
            if (job.done) {
                klient.downloadAudio(jobId, cil)
                return cil
            }
            Thread.sleep(2_000)
        }
        throw IllegalStateException(t("Namlouvání trvá neúměrně dlouho, zkus kratší text."))
    }

    fun chybaDramy(spoustec: HiggsLauncher): String? {
        val st = spoustec.dramaStav()
        return when {
            st == null -> t("Spouštěč na počítači neumí Drama (potřebuje verzi v8).")
            !st.comfy -> t("ComfyUI na počítači neodpovídá.")
            !st.uzly || !st.vahy -> t("Na počítači chybí uzly nebo váhy Drama 3.")
            !st.nacteno && st.ramGb < st.ramMinGb -> t("Na počítači je volných jen %.0f GB RAM, Drama potřebuje aspoň %.0f GB. Zavři na PC velké programy.")
                .format(st.ramGb, st.ramMinGb)
            else -> null
        }
    }

    fun drama(
        spoustec: HiggsLauncher,
        hlasId: String,
        text: String,
        smer: String,
        seed: Long,
        cil: File,
        cekani: (Long) -> Unit = {},
    ): File {
        val id = spoustec.dramaGenerate(hlasId, text, smer, seed)
        val od = System.currentTimeMillis()
        while (true) {
            val (st, err) = spoustec.dramaJob(id) ?: ("" to "")
            when (st) {
                "completed" -> break
                "failed" -> throw IllegalStateException(err.ifBlank { t("Namluvení Dramou se nepovedlo.") })
            }
            val sek = (System.currentTimeMillis() - od) / 1000
            if (sek > 900) { spoustec.dramaZrus(id); throw IllegalStateException(t("Drama nedoběhla do 15 minut.")) }
            cekani(sek)
            Thread.sleep(1_000)
        }
        if (!spoustec.dramaAudio(id, cil)) throw IllegalStateException(t("Nahrávku z Dramy se nepodařilo stáhnout."))
        return cil
    }
}
