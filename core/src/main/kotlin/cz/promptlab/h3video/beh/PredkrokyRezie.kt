package cz.promptlab.h3video.beh

import cz.promptlab.h3video.data.PrevisCas
import cz.promptlab.h3video.data.PrevisSablona
import cz.promptlab.h3video.data.PrevisSada
import cz.promptlab.h3video.data.PrevisScene
import org.json.JSONArray
import org.json.JSONObject

object PredkrokyRezie {

    fun srovnej(s: PrevisScene): PrevisScene = s.copy(kamera = PrevisCas.srovnejKameru(s))

    fun sada(s: PrevisScene, sada: PrevisSada): PrevisScene {
        val nova = s.copy(sada = sada, kusy = sada.nabytek())
        return nova.sablona?.pouzij(nova) ?: srovnej(nova)
    }

    fun sablona(s: PrevisScene, sablona: PrevisSablona): PrevisScene = sablona.pouzij(s)

    fun uprav(s: PrevisScene, sada: PrevisSada?, sablona: PrevisSablona?): PrevisScene {
        var v = s
        if (sada != null) v = sada(v, sada)
        if (sablona != null) v = sablona(v, sablona)
        if (sada == null && sablona == null) v = srovnej(v)
        return v
    }

    fun nabidka(): JSONObject = JSONObject()
        .put("sady", JSONArray(PrevisSada.entries.map { sada ->
            val r = sada.rozsah
            JSONObject().put("id", sada.name).put("interier", sada.interier)
                .put("sirka", sada.sirka.toDouble()).put("hloubka", sada.hloubka.toDouble())
                .put("vyskaStropu", sada.vyskaStropu.toDouble())
                .put("rozsah", JSONObject().put("xOd", r.xOd.toDouble()).put("xDo", r.xDo.toDouble())
                    .put("yOd", r.yOd.toDouble()).put("yDo", r.yDo.toDouble()))
                .put("nabytek", JSONArray(sada.nabytek().map { JsonKodek.naJson(it) }))
        }))
        .put("sablony", JSONArray(PrevisSablona.entries.map { JSONObject().put("id", it.name).put("postav", it.postav) }))
}
