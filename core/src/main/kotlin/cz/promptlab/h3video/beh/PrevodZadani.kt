package cz.promptlab.h3video.beh

import cz.promptlab.h3video.data.AioMode
import cz.promptlab.h3video.data.AioScene
import cz.promptlab.h3video.data.AioSlot
import cz.promptlab.h3video.data.Aspect
import cz.promptlab.h3video.comfy.T2iModel
import cz.promptlab.h3video.data.GenParams
import cz.promptlab.h3video.data.H3ImageScene
import cz.promptlab.h3video.data.LoraEntry
import cz.promptlab.h3video.data.Mode
import cz.promptlab.h3video.data.PostavaMotor
import cz.promptlab.h3video.data.Profile
import cz.promptlab.h3video.data.UpravaRezim
import cz.promptlab.h3video.data.UpravaScene
import cz.promptlab.h3video.data.VylepseniRezim
import cz.promptlab.h3video.data.presnePlatno
import org.json.JSONObject

object PrevodZadani {

    private fun sScenouH3(z: ZadaniBehu): ZadaniBehu {
        val p = z.params
        if (p.mode != Mode.IMAGE || z.h3ImageScene != null || z.editScene != null ||
            T2iModel.zId(p.zimageModel) != T2iModel.H3IMAGE
        ) return z
        return z.copy(
            t2i = false,
            params = p.copy(mode = Mode.H3IMAGE),
            h3ImageScene = H3ImageScene(
                prompt = p.prompt, aspect = p.aspect, nahodnySeed = p.randomSeed, seed = p.seed, vylepsit = p.obrazekVylepsit,
            ),
        )
    }

    private fun sObrazky(z: ZadaniBehu, obrazky: List<String>): ZadaniBehu {
        val s = z.aioScene ?: return z
        val f = obrazky.filter { it.isNotBlank() }.map { java.io.File(it) }
        if (f.isEmpty()) return z
        val nova = when (s.mode) {
            AioMode.IMAGE -> {
                if (s.first.image != null || s.last.image != null) return z
                s.copy(
                    first = s.first.copy(image = f[0]),
                    last = if (f.size > 1) s.last.copy(image = f[1]) else s.last,
                    useLastFrame = f.size > 1,
                )
            }
            AioMode.REFERENCE -> {
                if (s.refsWithImage.isNotEmpty()) return z
                s.copy(refs = f.take(AioScene.MAX_REFS).mapIndexed { i, x -> (s.refs.getOrNull(i) ?: AioSlot(key = i + 1)).copy(image = x) })
            }
            AioMode.KEYFRAMES -> {
                if (s.keysWithImage.isNotEmpty()) return z
                val k = f.take(AioScene.MAX_KEYS)

                s.copy(keys = k.mapIndexed { i, x ->
                    if (s.keys.size >= k.size) s.keys[i].copy(image = x)
                    else AioSlot(key = i + 1, image = x, position = 1 + i * (s.frames - 1) / (k.size - 1).coerceAtLeast(1))
                })
            }
            else -> return z
        }
        return z.copy(aioScene = nova)
    }

    fun jakoAppka(puvodni: ZadaniBehu, obrazky: List<String> = emptyList()): ZadaniBehu {
        val z = sObrazky(sScenouH3(puvodni), obrazky)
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
