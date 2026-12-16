package cz.promptlab.h3video.server

import cz.promptlab.h3video.beh.NahraneSoubory
import cz.promptlab.h3video.beh.UzlyServeru
import cz.promptlab.h3video.beh.ZadaniBehu
import cz.promptlab.h3video.comfy.Flux3EditBuilder
import cz.promptlab.h3video.comfy.Qwen21EditBuilder
import cz.promptlab.h3video.data.EditLora
import cz.promptlab.h3video.data.EditMotor
import cz.promptlab.h3video.data.GenParams
import cz.promptlab.h3video.data.ImageEditScene
import cz.promptlab.h3video.data.Mode
import org.json.JSONArray
import org.json.JSONObject

object UpravaKarta {

    val MOTORY = listOf(EditMotor.QWEN21, EditMotor.FLUX3)

    val ODEBRANE_MOTORY = setOf("klein", "ming")

    fun id(m: EditMotor): String = m.name.lowercase()

    fun maxFotek(m: EditMotor): Int = if (m == EditMotor.QWEN21) 3 else 2

    fun kroky(m: EditMotor, scena: ImageEditScene): Int = when (m) {
        EditMotor.QWEN21 -> scena.qwen21Steps.coerceIn(Qwen21EditBuilder.MIN_STEPS, Qwen21EditBuilder.MAX_STEPS)
        else -> Flux3EditBuilder.KROKY
    }

    data class Pozadavek(
        val zadani: String,

        val fotky: List<String>,
        val motor: EditMotor,
        val seed: Long,
        val kroky: Int = Qwen21EditBuilder.DEFAULT_STEPS,
        val detailer: Boolean = false,
        val pruhledne: Boolean = false,
        val vylepsit: Boolean = true,
        val flux3Pup: Boolean = true,
        val megapixely: Float = 1f,
        val lora: EditLora? = null,
    ) {

        fun scena(): ImageEditScene = ImageEditScene(
            motor = motor,
            prompt = zadani,
            qwen21Steps = kroky,
            qwen21Detailer = detailer,
            qwen21Transparent = pruhledne,
            qwen21Vylepsit = vylepsit,
            flux3Pup = flux3Pup,

            vylepsit = false,
            megapixels = megapixely,
            modelLoras = lora?.let { mapOf(motor to it) } ?: emptyMap(),
        )

        companion object {

            fun z(j: JSONObject): Pozadavek {

                val motorText = j.optString("motor", id(ImageEditScene().motor))
                    .let { if (it in ODEBRANE_MOTORY) id(ImageEditScene().motor) else it }
                val motor = MOTORY.firstOrNull { id(it) == motorText }
                    ?: throw ChybaZadani("Neznámý model „$motorText“; nabídka: ${MOTORY.joinToString { id(it) }}.")
                val fotky = Spolecne.fotky(j, "fotky")
                if (fotky.isEmpty()) throw ChybaZadani("Vyber fotku, kterou chceš upravit (chybí „fotky“).")
                if (fotky.size > maxFotek(motor)) throw ChybaZadani("${motor.nazev} bere nejvýš ${maxFotek(motor)} fotky.")
                val zadani = j.optString("zadani").trim()
                if (zadani.isEmpty()) throw ChybaZadani("Napiš, co se má na fotce změnit (chybí „zadani“).")
                val lora = j.optJSONObject("lora")?.let {
                    EditLora(it.optString("name").trim(), it.optDouble("strength", 0.8).toFloat())
                }?.takeIf { it.name.isNotEmpty() }
                if (lora != null && !(lora.strength.isFinite() && lora.strength in 0f..2f))
                    throw ChybaZadani("Síla LoRA musí být 0–2.")
                val megapixely = j.optDouble("megapixely", 1.0).toFloat()
                if (megapixely.isNaN() || megapixely < 0.4f || megapixely > ImageEditScene.MAX_MEGAPIXELS)
                    throw ChybaZadani("Velikost musí být 0,4–${ImageEditScene.MAX_MEGAPIXELS.toInt()} MP.")
                return Pozadavek(
                    zadani = zadani,
                    fotky = fotky,
                    motor = motor,
                    seed = Spolecne.seed(j),
                    kroky = j.optInt("kroky", Qwen21EditBuilder.DEFAULT_STEPS)
                        .coerceIn(Qwen21EditBuilder.MIN_STEPS, Qwen21EditBuilder.MAX_STEPS),
                    detailer = j.optBoolean("detailer", false),
                    pruhledne = j.optBoolean("pruhledne", false),
                    vylepsit = j.optBoolean("vylepsit", true),
                    flux3Pup = j.optBoolean("flux3Pup", true),
                    megapixely = megapixely,
                    lora = lora,
                )
            }
        }
    }

    data class Vysledek(val graf: JSONObject, val poznamky: List<String>, val seed: Long, val kroky: Int, val motor: EditMotor) {
        fun json(): JSONObject = JSONObject()
            .put("graf", graf)
            .put("poznamky", JSONArray(poznamky))
            .put("seed", seed)
            .put("kroky", kroky)
            .put("motor", id(motor))
    }

    fun nabidka(): JSONObject {
        val motory = JSONArray()
        MOTORY.forEach { m ->
            motory.put(JSONObject()
                .put("id", id(m))
                .put("title", m.nazev)
                .put("maxFotek", maxFotek(m))
                .put("kroky", kroky(m, ImageEditScene(motor = m)))

                .put("volbaKroku", m == EditMotor.QWEN21))
        }
        return JSONObject()
            .put("title", Mode.EDIT.title)
            .put("motory", motory)
            .put("vychozi", id(ImageEditScene().motor))
            .put("krokyMin", Qwen21EditBuilder.MIN_STEPS)
            .put("krokyMax", Qwen21EditBuilder.MAX_STEPS)
    }

    fun graf(p: Pozadavek, uzly: UzlyServeru?): Vysledek {
        val scena = p.scena()
        val z = ZadaniBehu(GenParams(mode = Mode.EDIT, seed = p.seed, randomSeed = false), editScene = scena)
        val hotovo = StareCesty.postav(z, NahraneSoubory(obrazky = p.fotky), uzly)
        return Vysledek(hotovo.graf, hotovo.poznamky, p.seed, kroky(p.motor, scena), p.motor)
    }
}
