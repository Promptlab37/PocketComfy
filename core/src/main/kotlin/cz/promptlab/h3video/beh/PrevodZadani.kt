package cz.promptlab.h3video.beh

import cz.promptlab.h3video.data.Aspect
import cz.promptlab.h3video.data.GenParams
import cz.promptlab.h3video.data.LoraEntry
import cz.promptlab.h3video.data.PostavaMotor
import cz.promptlab.h3video.data.Profile
import cz.promptlab.h3video.data.UpravaRezim
import cz.promptlab.h3video.data.UpravaScene
import cz.promptlab.h3video.data.VylepseniRezim
import cz.promptlab.h3video.data.presnePlatno
import org.json.JSONObject

object PrevodZadani {

    fun jakoAppka(z: ZadaniBehu): ZadaniBehu {
        val p = z.params
        z.scailScene?.let { s ->
            when {
                s.rezim == UpravaRezim.PREMALOVAT -> {
                    val aio = s.doAio()
                    return z.copy(scailScene = null, aioScene = aio, params = p.copy(prompt = aio.prompt))
                }
                s.rezim == UpravaRezim.POSTAVA && s.motorPostavy == PostavaMotor.H3 -> {
                    val aio = s.doSwapAio().let { a ->

                        if (s.videoSirka > 0 && s.videoVyska > 0) a.copy(platno = presnePlatno(s.videoSirka, s.videoVyska, p.resolution.pixels))
                        else a
                    }
                    val lora = LoraEntry(UpravaScene.SWAP_LORA, true, 1f)
                    return z.copy(scailScene = null, aioScene = aio, params = p.copy(
                        prompt = aio.prompt,
                        extraLoras = p.extraLoras.filterNot { it.name == lora.name } + lora,
                        aspect = Aspect.nejblizsi(s.videoSirka, s.videoVyska)
                            ?: if (s.naVysku) Aspect.PORTRAIT_9_16 else Aspect.LANDSCAPE_16_9,
                    ))
                }
                else -> {}
            }
        }

        z.h3ImageScene?.let { s ->
            return z.copy(params = p.copy(
                prompt = s.zadaniKarty, aspect = s.aspect, randomSeed = s.nahodnySeed, seed = s.seed,
                steps = cz.promptlab.h3video.comfy.H3ImageBuilder.STEPS,
            ))
        }
        z.editScene?.takeIf { it.motor == cz.promptlab.h3video.data.EditMotor.H3IMAGE }?.let { s ->
            return z.copy(params = p.copy(prompt = s.jakoH3Image().prompt, steps = cz.promptlab.h3video.comfy.H3ImageBuilder.STEPS))
        }
        z.interpScene?.takeIf { it.rezim == VylepseniRezim.ZVETSIT }?.let { s ->
            return z.copy(interpScene = null, aioScene = s.doAio(), params = p.copy(prompt = ""))
        }
        return z
    }

    fun sNastavenim(pozadavek: JSONObject, ulozene: JSONObject): JSONObject {
        val v = JSONObject(pozadavek.toString())
        ulozene.keys().forEach { k -> if (k != "mode" && k != "prompt" && !v.has(k)) v.put(k, ulozene.get(k)) }
        return v
    }

    fun sProfilem(params: JSONObject): JSONObject {
        val jmeno = params.optString("profile").takeIf { it.isNotBlank() } ?: return params
        val profil = Profile.entries.firstOrNull { it.name == jmeno } ?: return params
        val zaklad = JsonKodek.naJson(profil.applyTo(GenParams(profile = profil)))
        params.keys().forEach { k -> zaklad.put(k, params.get(k)) }
        return zaklad
    }
}
