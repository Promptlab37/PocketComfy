package cz.promptlab.h3video.data

import android.content.Context
import androidx.compose.runtime.Immutable
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

class ProjektStore(private val ctx: Context) {

    private fun soubor(): File = File(ctx.filesDir, "projekty.json")

    fun load(): ProjektScene = runCatching {
        val f = soubor()
        if (!f.exists()) return ProjektScene()
        val root = JSONObject(f.readText())
        val pole = root.optJSONArray("projekty") ?: JSONArray()
        val projekty = (0 until pole.length()).map { i ->
            val p = pole.getJSONObject(i)
            val zab = p.optJSONArray("zabery") ?: JSONArray()
            Projekt(
                id = p.optLong("id"),
                nazev = p.optString("nazev"),
                zabery = (0 until zab.length()).map { j ->
                    val z = zab.getJSONObject(j)
                    Zaber(
                        id = z.optLong("id"),
                        nazev = z.optString("nazev"),
                        popis = z.optString("popis"),

                        karta = Mode.entries.firstOrNull { it.name == z.optString("karta") },
                        vysledek = z.optString("vysledek").takeIf { it.isNotBlank() },
                        poznamka = z.optString("poznamka"),
                    )
                },
            )
        }
        ProjektScene(
            projekty = projekty,
            otevreny = root.optLong("otevreny", -1L).takeIf { it > 0 },
            cekaZaber = root.optLong("cekaZaber", -1L).takeIf { it > 0 },
        )
    }.getOrDefault(ProjektScene())

    fun save(s: ProjektScene) {
        runCatching {
            val pole = JSONArray()
            s.projekty.forEach { p ->
                val zab = JSONArray()
                p.zabery.forEach { z ->
                    zab.put(
                        JSONObject()
                            .put("id", z.id)
                            .put("nazev", z.nazev)
                            .put("popis", z.popis)
                            .put("karta", z.karta?.name ?: "")
                            .put("vysledek", z.vysledek ?: "")
                            .put("poznamka", z.poznamka)
                    )
                }
                pole.put(
                    JSONObject().put("id", p.id).put("nazev", p.nazev).put("zabery", zab)
                )
            }
            soubor().writeText(
                JSONObject()
                    .put("projekty", pole)
                    .put("otevreny", s.otevreny ?: -1L)
                    .put("cekaZaber", s.cekaZaber ?: -1L)
                    .toString()
            )
        }
    }
}
