package cz.promptlab.h3video.beh

import cz.promptlab.h3video.comfy.ComfyException
import cz.promptlab.h3video.data.GenParams
import cz.promptlab.h3video.data.Line
import cz.promptlab.h3video.data.ObrazkovyScenar
import cz.promptlab.h3video.data.ScenarFilm
import cz.promptlab.h3video.data.TalkFilm
import cz.promptlab.h3video.data.TalkScene
import cz.promptlab.h3video.data.t
import java.io.File

object FilmZeSceny {

    fun jmeno(f: File): String = f.path.replace('\\', '/')

    suspend fun stahniNahravky(lines: List<Line>, stahni: suspend (String) -> File): Pair<List<Line>, Map<File, String>> {
        val mapa = LinkedHashMap<File, String>()
        val nove = lines.map { l ->
            val a = l.audio ?: return@map l
            val jm = jmeno(a)
            val stazeny = mapa.entries.firstOrNull { it.value == jm }?.key ?: runCatching { stahni(jm) }.getOrElse {
                throw ComfyException("nahravka", t("Nahrávka repliky „%s“ na počítači není. Namluv ji znovu.").format(l.text.trim().take(40)))
            }.also { mapa[it] = jm }
            l.copy(audio = stazeny)
        }
        return nove to mapa
    }

    suspend fun dialogy(s: TalkScene, p: GenParams, stahni: suspend (String) -> File): Pair<ZadaniBehu, NahraneSoubory> {
        val (lines, nahravky) = stahniNahravky(s.lines, stahni)
        val scena = s.copy(lines = lines)
        TalkFilm.kontrola(scena)?.let { throw ComfyException("dialogy", it) }
        val beh = TalkFilm.beh(scena, p)
        return ZadaniBehu(p.copy(prompt = beh.zadani.firstOrNull().orEmpty()), talkFilm = beh) to
            NahraneSoubory(obrazky = beh.obrazky.map(::jmeno), sbNahravky = nahravky)
    }

    suspend fun scenar(
        s: ObrazkovyScenar, p: GenParams, stahni: suspend (String) -> File, rozmery: (File) -> Pair<Int, Int>?,
    ): Pair<ZadaniBehu, NahraneSoubory> {
        val mapa = LinkedHashMap<File, String>()
        val sceny = s.sceny.map { c ->
            val (repliky, m) = stahniNahravky(c.repliky, stahni)
            mapa.putAll(m)
            c.copy(repliky = repliky)
        }
        val scena = s.copy(sceny = sceny)
        ScenarFilm.problem(scena)?.let { throw ComfyException("scenar", it) }
        val r = scena.sceny.firstOrNull()?.obrazekFilmu?.let(rozmery)
        val beh = ScenarFilm.beh(scena, p, r)
        return ZadaniBehu(p.copy(prompt = beh.zadani.firstOrNull().orEmpty()), talkFilm = beh) to
            NahraneSoubory(obrazky = beh.obrazky.map(::jmeno), sbNahravky = mapa)
    }
}
