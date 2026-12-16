package cz.promptlab.h3video.data

object SbPromptyTok {

    fun interface Pisar {
        suspend fun napis(sekundy: Double, zadani: String, hlidka: String, jenTvar: Set<Int>, krok: Int): String
    }

    data class Vysledek(
        val zadani: List<String>, val nalezy: List<SbNalez>,
        val pamet: List<SbPametPromptu> = emptyList(), val zPameti: Int = 0,
    )

    class Usek(val k: Int, val u: SbUsek, val hlidka: String, val jenTvar: Set<Int>, val klic: String, val nahrani: List<String>, val stopy: List<SbDialogy.Stopa>)

    fun kontinuitaHlidky(s: SbFilmScene): String =
        if (s.zdroj == SbZdroj.DEJ && s.prostrediDeje != null)
            SbDejPravidla.kontinuitaPostav(s.kontinuita, SbFilmPrepis.idMluvcich(s.panely).keys + jmenaFotek(s) + s.vzhled.keys)
        else s.kontinuita

    fun useky(s: SbFilmScene, stopy: List<SbDialogy.Stopa>, kontext: String = "", claude: Boolean = false): List<Usek> {
        val useky = s.useky
        val sp = SbFilmPrepis
        return useky.mapIndexed { k, usek ->
            val stopyUseku = stopy.filter { it.usek == k }

            val u = SbMluvciZabery.rozdel(usek, stopyUseku.singleOrNull(), claude)
            val zaklad = sp.hlidka(
                s.uploadImages.size, u, k, useky.size, s.seStoryboardem,
                sp.idMluvcich(s.panely), sp.jazykFilmu(s), s.hlasy,
                predchozi = useky.getOrNull(k - 1)?.panely?.lastOrNull(),

                vzhled = SbKnihovnaFilm.vzhled(s),
                kontinuita = kontinuitaHlidky(s),
                vzhledSeMeni = s.zdroj == SbZdroj.SCENAR && SbScenar.vzhledSeMeni(s.vzhled),
                zeScenare = s.zdroj == SbZdroj.SCENAR,

                jmenaFotek = jmenaFotek(s),
                jenTvarFotek = SbKnihovnaFilm.fotky(s).map { it.jenTvar },
                popisyFilmu = s.panely.map { it.popis },
                knihovna = SbKnihovnaFilm.skupiny(s),
                herectvi = s.herectvi,
                jedenZaberNavic = s.jedenZaber,

                misto = SbMistoDeje.misto(s),
                postavyMista = SbMistoDeje.postavy(s),
                tvareRozmazane = SbTvareListu.plati(s),
            )
            val nahrani = stopyUseku.flatMap { st -> st.mluvci }.distinct()

            val refModTvar = s.uploadImages.withIndex().filter { it.value.absolutePath in s.refModFotek }.map { it.index }
            val jenTvar = (SbKnihovnaFilm.fotky(s).withIndex().filter { it.value.jenTvar }
                .map { it.index + (if (s.seStoryboardem) 1 else 0) } + refModTvar).toSet()
            Usek(
                k, u, sp.hlidkaSNahravkami(zaklad, nahrani, s.herectvi), jenTvar,
                SbPametPromptu.klic(zaklad, zadani(s, k, useky.size, claude), s.uploadImages, jenTvar, kontext, SbPodklady.cteni(s)),
                nahrani, stopyUseku,
            )
        }
    }

    fun rozporyPanelu(s: SbFilmScene, existuje: (java.io.File) -> Boolean = { it.exists() }): List<String> {
        val useky = s.useky
        if (s.zadaniUseku.size != useky.size) return emptyList()
        val stopy = runCatching { SbDialogy.planuj(s, useky, existuje = existuje) }.getOrDefault(emptyList())
        return s.zadaniUseku.withIndex().flatMap { (k, z) ->
            if (z.isBlank()) return@flatMap emptyList()
            val u = SbMluvciZabery.rozdel(useky[k], stopy.filter { it.usek == k }.singleOrNull())
            SbShodaPanelu.zkontroluj(z, u, k)
        }
    }

    fun zadani(s: SbFilmScene, k: Int, n: Int, claude: Boolean): String {
        val z0 = SbFilmPrepis.zadani(s, k, n)
        if (!claude) return z0

        val z = z0 + "\n\nA shot shorter than 3 seconds has time only for its spoken line and one simple action or " +
            "reaction: keep the one that matters most for the story and leave the other actions of the panel out." +
            " A silent shot of someone travelling shows only one part of the journey at natural speed: never speed the " +
            "movement up and never make them reach the destination, the next cut does that." +
            MLUVCI_VIDET + STRIH_JINY_ZABER + obleceni(s) +

            SbKontrolaClauda.pravidla(SbTvareListu.jmenaSFotkou(s)) + celyFilm(s, k)
        if (s.scenar.isBlank()) return z
        return z +"\n\nThe screenplay the user wrote (the source of truth for who is on screen in each shot and which lines " +
            "are only heard, for example over the phone; the app's shot list below keeps its times and lines):\n" + s.scenar.trim()
    }

    fun celyFilm(s: SbFilmScene, k: Int): String {
        val useky = s.useky
        if (useky.size < 2) return ""
        val radky = useky.mapIndexed { i, u ->
            val panely = u.panely.joinToString("; ") { p ->
                val kdo = SbFilmPrepis.repliky(p.repliky).map { it.first.trim() }.filter { it.isNotBlank() }.distinct()
                "panel ${p.cislo} (${"%.1f".format(java.util.Locale.US, p.sekundy)} s" +
                    (if (kdo.isNotEmpty()) ", speaks: ${kdo.joinToString(", ")}" else ", silent") + "): " + p.popis.trim().take(160)
            }
            "Part ${i + 1}${if (i == k) " (THIS PART)" else ""}: $panely"
        }
        return "\n\nThe whole film in ${useky.size} parts, so that this part fits the others (same clothing, places, props and " +
            "screen directions in every part; the previous part ends where this one starts and the next one continues from " +
            "your last shot). Write ONLY the part marked THIS PART:\n" + radky.joinToString("\n")
    }

    fun predchoziCasti(hotove: List<String>): String = if (hotove.isEmpty()) "" else
        "\n\nThe parts already written (final). Keep every character's subject_definitions wording for clothing and the wording " +
            "for places and props exactly as there, and start this part from where the last one ended:\n" +
            hotove.mapIndexed { i, p -> "--- Part ${i + 1} ---\n${p.trim()}" }.joinToString("\n")

    const val MLUVCI_VIDET = "\n\nA character who speaks on screen always has their face and moving lips visible to the camera " +
        "(front, three-quarter or profile, looking at the person they talk to, never into the lens unless the screenplay " +
        "says they speak to the camera or the viewer). When a panel films the " +
        "speaker from behind or over the speaker's own shoulder, keep the place and the people but reverse the angle: film " +
        "over the listener's shoulder toward the speaker. Everyone in the shot who is not speaking keeps their lips closed."

    const val STRIH_JINY_ZABER = "\n\nEvery cut between two shots of the same people in the same place must change the framing " +
        "clearly: a different shot size by at least one full step (wide, medium, close-up) or a reverse angle over the " +
        "listener's shoulder toward the speaker. Never cut to a slightly tighter, slightly wider or same-size framing of the " +
        "same people. When the next panel shows them in nearly the same framing as the previous shot, cut to a close-up of " +
        "whoever speaks in it."

    fun obleceni(s: SbFilmScene): String {
        if (!s.seStoryboardem) return ""
        val texty = SbKnihovnaFilm.vzhled(s)
        val skupiny = SbKnihovnaFilm.skupiny(s)
        val fotky = SbKnihovnaFilm.fotky(s)
        fun stejne(a: String?, b: String) = a != null && a.equals(b, ignoreCase = true)
        val bez = (SbFilmPrepis.idMluvcich(s.panely).keys + jmenaFotek(s)).filter { SbFilmPrepis.jePostava(it) }
            .distinctBy { it.lowercase() }.filter { jm ->
                val text = texty.entries.any { stejne(it.key, jm) && it.value.isNotBlank() }
                val zKnihovny = skupiny.any { g -> stejne(g.jmeno, jm) && !g.jenTvar && g.obrazky.any { it.second != RoleFotky.TVAR } }
                val celaFotka = fotky.any { f -> f.role == null && stejne(f.jmeno, jm) && !f.jenTvar }
                !text && !zKnihovny && !celaFotka
            }
        if (bez.isEmpty()) return ""
        val kdo = if (bez.size == 1) bez[0] else bez.dropLast(1).joinToString(", ") + " and " + bez.last()
        return "\n\nClothing (this overrides every other sentence about clothing): $kdo " +
            (if (bez.size == 1) "has" else "have") + " no clothing given in words or in an outfit picture, so " +
            (if (bez.size == 1) "this character wears" else "each of them wears") + " exactly the clothing the storyboard " +
            "<Picture 1> draws for them. Write it in their subject_definitions line and keep the same outfit in every shot. " +
            "A face picture gives only the face and hair: its collar, tie, coat or jacket is never their clothing."
    }

    fun hranice(s: SbFilmScene): List<List<Int>> = s.useky.map { u -> u.panely.map { it.cislo } }

    fun kNapsani(s: SbFilmScene, stopy: List<SbDialogy.Stopa>, pamet: List<SbPametPromptu>, kontext: String = "", claude: Boolean = false): List<Int> =
        useky(s, stopy, kontext, claude).filter { z(it, pamet) == null }.map { it.k }

    private fun z(x: Usek, pamet: List<SbPametPromptu>): String? =
        SbPametPromptu.najdi(pamet, x.klic, x.nahrani)?.let { SbPametPromptu.casy(it.zaklad, x.u) }

    private fun hotovy(s: SbFilmScene, x: Usek, prompt: String, claude: Boolean = false): String {

        val t = SbHerectvi.zesil(SbDialogy.doplnPrompt(postavy(s, prompt, claude), x.stopy, SbFilmPrepis.idMluvcich(s.panely)), s.herectvi)

        return if (s.zamcenaStopa) t else SbDialogy.zpevSHlasem(t, x.stopy)
    }

    fun zPameti(s: SbFilmScene, stopy: List<SbDialogy.Stopa>, pamet: List<SbPametPromptu>, kontext: String = "", claude: Boolean = false): List<String>? {
        val useky = useky(s, stopy, kontext, claude)
        if (useky.isEmpty()) return null
        return useky.map { x -> hotovy(s, x, z(x, pamet) ?: return null, claude) }
    }

    suspend fun napis(
        s: SbFilmScene, pisar: Pisar, stopy: List<SbDialogy.Stopa>, krokOd: Int,
        pamet: List<SbPametPromptu> = emptyList(), kontext: String = "", claude: Boolean = false, rezie: String = "",
    ): Vysledek {
        val sp = SbFilmPrepis
        val nalezy = mutableListOf<SbNalez>()
        var nova = pamet
        var krok = krokOd
        var zPameti = 0

        val hotove = mutableListOf<String>()
        val zadani = useky(s, stopy, kontext, claude).map { x ->
            val k = x.k
            val u = x.u
            suspend fun napis(hlidka: String): Dokonceny =
                dokonciS(pisar.napis(u.sekundy, zadani(s, k, s.useky.size, claude) + SbRezie.doZadani(rezie) +
                    (if (claude) predchoziCasti(hotove) else ""), hlidka, x.jenTvar, krok++), s, u, k, claude)

            fun rozpory(d: Dokonceny) = SbShodaPanelu.zkontroluj(d.prompt, u, k) + d.zahozene.map { z ->
                t("Úsek %d: přepisovač napsal záběr navíc, appka ho vypustila: „%s“").format(k + 1, z.take(80))
            }

            val zPam = z(x, pamet)?.takeIf { SbShodaPanelu.zkontroluj(it, u, k).isEmpty() }
            val prompt = if (zPam != null) { zPameti++; zPam } else {
                var d = napis(x.hlidka)
                if (rozpory(d).isNotEmpty() || d.chybyClauda.isNotEmpty()) {

                    val oprava = (if (rozpory(d).isNotEmpty()) opravaHlidky(u) else "") + opravaClauda(d.chybyClauda)
                    val druhy = napis(x.hlidka + oprava)

                    if (rozpory(druhy).size <= rozpory(d).size && druhy.chybyClauda.size <= d.chybyClauda.size) d = druhy
                    d.chybyClauda.forEach { nalezy += SbNalez(0, t("Úsek %d: Claude ani napodruhé nenapsal správně: %s").format(k + 1, it)) }
                }
                val zbyva = rozpory(d)
                zbyva.forEach { nalezy += SbNalez(0, it) }

                if (SbShodaPanelu.zkontroluj(d.prompt, u, k).isEmpty())
                    nova = SbPametPromptu.pridej(nova, SbPametPromptu(x.klic, x.nahrani.toSet(), d.prompt))
                d.prompt
            }
            SbKontrolaPromptu.zkontroluj(prompt, u).forEach { nalezy += SbNalez(0, t("Úsek %d: %s").format(k + 1, it)) }

            hotovy(s, x, prompt, claude).also { h ->
                hotove += h

                SbKnihovnaFilm.skupiny(s).filter {
                    !it.jenTvar && SbDefinicePostav.subjektPostavy(h, it.jmeno) == null && SbKnihovnaFilm.jmenoVZaberech(h, it.jmeno)
                }.forEach {
                    nalezy += SbNalez(0, t("Úsek %d: postava %s z knihovny nemá v promptu vlastní řádek.").format(k + 1, it.jmeno))
                }
            }
        }
        return Vysledek(zadani, nalezy, nova, zPameti)
    }

    fun jmenaFotek(s: SbFilmScene): List<String> {
        val f = SbKnihovnaFilm.fotky(s)

        val zDeje = s.zdroj == SbZdroj.DEJ
        return if ((s.seStoryboardem || zDeje) && f.isNotEmpty() && f.all { it.jmeno != null }) f.map { it.jmeno!! } else emptyList()
    }

    fun dokonci(text: String, s: SbFilmScene, u: SbUsek): String = dokonciS(text, s, u).prompt

    fun dokonciS(text: String, s: SbFilmScene, u: SbUsek, kUseku: Int? = null, claude: Boolean = false): Dokonceny {
        val sp = SbFilmPrepis

        val zabalene = sp.doplnD(sp.opravZnackyAPozadi(text), u, sp.jazykFilmu(s), sp.idMluvcich(s.panely))
        val cisty = sp.opravObrazky(sp.ocistiPrepis(zabalene, u.panely.size), s.uploadImages.size)

        val upraveny = if (s.zdroj == SbZdroj.SCENAR) SbScenar.opravZnacky(cisty).let { if (claude) it else sp.replikaNaZacatek(it) } else cisty

        val id = sp.idMluvcich(s.panely)
        val hotovy0 = sp.postupneRepliky(sp.doplnIdMluvciho(sp.bezDuplicitD(sp.bezUvozovekMimoD(sp.doplnD(upraveny, u, sp.jazykFilmu(s), id))), id))

        fun mluvci(t: String) = SbVzhledPostav.oprav(
            SbMluvciReplik.doplnKotvu(SbMluvciReplik.oprav(SbMluvciReplik.opravPodleJmena(t, id), u, id), u, id), SbKnihovnaFilm.vzhled(s), id,
        )

        val prvni = if (s.seStoryboardem) 2 else 1
        val hotovy = mluvci(SbObrazkyPostav.bezCizichFotek(
            SbObrazkyPostav.oprav(hotovy0, jmenaFotek(s), prvni), jmenaFotek(s), jmenaPostav(s) + id.keys, prvni,
        ))

        val navic = SbShodaPanelu.zabery(text).orEmpty().drop(u.panely.size).map { it.second }
            .filter { z -> SbShodaPanelu.zabery(hotovy).orEmpty().none { it.second == z } }

        val k = kUseku ?: u.panely.firstOrNull()?.let { p -> s.useky.indexOfFirst { it.panely.firstOrNull()?.cislo == p.cislo } } ?: -1
        val strih = SbStrihUseku.zacinaStrihem(s, k)
        fun konec(t: String) = if (strih) SbStrihUseku.bezNavazani(t) else t
        val chyby = SbKontrolaPromptu.zkontroluj(hotovy, u)

        val chybyHlavACasu = if (claude) SbKontrolaClauda.zkontroluj(hotovy, SbTvareListu.jmenaSFotkou(s)) else emptyList()
        if (chyby.isEmpty()) return Dokonceny(konec(postavy(s, hotovy, claude)), navic, chybyHlavACasu)

        val v = SbVynuceni.vynutS(hotovy, u, sp.jazykFilmu(s), id)
        return Dokonceny(konec(postavy(s, mluvci(v.prompt), claude)), (navic + v.zahozene).distinct(), (if (claude) chyby else emptyList()) + chybyHlavACasu)
    }

    fun postavy(s: SbFilmScene, prompt: String, claude: Boolean = false): String {
        val jf = jmenaFotek(s)
        val jenTvar = SbKnihovnaFilm.fotky(s).map { it.jenTvar }
        val jenTvarJmena = jf.filterIndexed { i, _ -> jenTvar.getOrElse(i) { false } }
        val jmena = (s.vzhled.keys + SbFilmPrepis.idMluvcich(s.panely).keys + jf).filter { SbFilmPrepis.jePostava(it) }
        var t = SbDefinicePostav.koncetiny(prompt, jmena)

        if (s.zdroj == SbZdroj.STORYBOARD) {
            t = SbDefinicePostav.kotvy(t, SbFilmPrepis.idMluvcich(s.panely))
            val vzhled = s.vzhled.filterKeys { k ->
                jf.none { it.equals(k, ignoreCase = true) } || jenTvarJmena.any { it.equals(k, ignoreCase = true) }
            }.filterValues { v -> v.none { it.code > 0x7F && it.isLetter() } }
            t = SbDefinicePostav.vzhled(t, vzhled)
        }

        val knihovna = SbKnihovnaFilm.skupiny(s)
        if (knihovna.isNotEmpty()) t = SbKnihovnaFilm.oprav(t, knihovna, SbFilmPrepis.idMluvcich(s.panely)).first

        val idM = SbFilmPrepis.idMluvcich(s.panely)
        val mluvci = idM.keys.filter { SbFilmPrepis.jePostava(it) }
        if (mluvci.size >= 2) {
            val knihovni = knihovna.filter { !it.jenTvar }.map { it.jmeno.lowercase() }.toSet()
            val vzhledZadani = SbKnihovnaFilm.vzhled(s)
            val ident = mluvci.filter { it.lowercase() !in knihovni }.mapNotNull { jm ->
                SbIdentitaPostav.totoznost(jm, vzhledZadani, s.vzhledListu, s.hlasy)?.let { jm to it }
            }.toMap()
            t = SbIdentitaPostav.dopln(t, ident, if (s.seStoryboardem) 2 else 1)

            if (!claude) t = SbIdentitaPostav.zretelnyMluvci(t, mluvci)
        }

        if (s.zdroj == SbZdroj.DEJ && !s.seStoryboardem) t = SbDejPravidla.bezKameryVeVystupu(t, mluvci)

        if (s.zdroj == SbZdroj.DEJ && !s.seStoryboardem && mluvci.size >= 2 && !SbStrihUseku.jedenZaber(s)) t = SbDejPravidla.uklidDialogu(t)

        return SbMistoDeje.oprav(t, s)
    }

    fun opravaClauda(chyby: List<String>): String = if (chyby.isEmpty()) "" else
        "\nCORRECTION: the app checked your previous answer and found these problems (in Czech): " +
            chyby.joinToString("; ") + ". Fix exactly these and keep everything else as you wrote it."

    data class Dokonceny(
        val prompt: String, val zahozene: List<String> = emptyList(),

        val chybyClauda: List<String> = emptyList(),
    )

    fun opravaHlidky(u: SbUsek): String {
        var t = 0.0
        val seznam = u.panely.mapIndexed { i, p ->
            val cas = if (i == 0) "" else " at ${SbVynuceni.cas(t)}"
            t += p.sekundy
            "[Shot ${i + 1}] = storyboard panel ${p.cislo}$cas"
        }.joinToString("; ")
        return "\nCORRECTION: the previous answer did not follow the storyboard panels one to one. Write exactly " +
            "${u.panely.size} shots in detailed_description, each starting its own line with its [Shot K] tag, in this " +
            "order and with these start times: $seznam. Each shot shows only its own panel: never skip, merge, repeat " +
            "or reorder panels and never add a shot. Do not write a [Shot K] tag inside a sentence."
    }
}
