package cz.promptlab.h3video.data

import kotlin.math.abs
import kotlin.math.hypot

enum class PrevisSablona(private val titleCs: String, val postav: Int) {
    KE_KAMERE("Jde ke kameře", 1),
    PRECHAZI("Přechází záběr", 1),
    ODCHAZI("Odchází", 1),
    PRIBEHNE("Přiběhne", 1),
    DVA_MLUVI("Dva mluví", 2),
    PRES_RAMENO("Přes rameno", 2);

    val title: String get() = t(titleCs)

    fun pouzij(s: PrevisScene): PrevisScene {
        val sada = s.sada
        val d = if (sada.interier) sada.hloubka else 12f
        val w = if (sada.interier) sada.sirka else 12f
        val kameraY = -d / 2 + 0.45f
        val zad = d / 2 - 0.9f
        val stare = s.postavy
        fun osoba(i: Int, sx: Float, sy: Float, cx: Float, cy: Float, akce: PrevisAkce, divaSe: Int = -1): PrevisPostava {
            val zaklad = stare.getOrNull(i) ?: PrevisPostava(0f, 0f, 0f, 0f)
            return zaklad.copy(startX = sx, startY = sy, cilX = cx, cilY = cy, akce = akce, divaSe = divaSe)
        }
        val k0 = PrevisKamera(x = 0f, y = kameraY, ohnisko = 35)

        val posuny = listOf(0f, -0.7f, 0.7f, -1.4f, 1.4f, -2.1f, 2.1f, 0.35f, -0.35f, 1.05f, -1.05f)
        fun volna(ax: Float, ay: Float, bx: Float, by: Float) = volnaDraha(s.kusy, ax, ay, bx, by)
        val (postavy, kamera) = when (this) {
            KE_KAMERE, ODCHAZI, PRIBEHNE -> {
                val blizko = kameraY + PrevisCas.vzdalenost(PrevisZaber.POLOCELEK, 35, s.naVysku)
                fun draha(o: Float, hloub: Float) = when (this) {
                    KE_KAMERE -> osoba(0, 0.3f + o, hloub, o, blizko, PrevisAkce.JDE)
                    ODCHAZI -> osoba(0, o, blizko, 0.4f + o, hloub, PrevisAkce.JDE)

                    else -> osoba(0, if (o >= 0f) -w / 2 + 0.8f else w / 2 - 0.8f, hloub, o * 0.3f, blizko, PrevisAkce.BEZI)
                }

                val volby = listOf(zad, zad - 0.6f, zad - 1.2f).filter { it > blizko + 1f }.ifEmpty { listOf(zad) }
                    .flatMap { h -> posuny.map { it to h } }
                val (o, hl) = volby.firstOrNull { (o, h) -> draha(o, h).let { volna(it.startX, it.startY, it.cilX, it.cilY) } } ?: (0f to zad)
                var draha = draha(o, hl)
                if (this == PRIBEHNE && !volna(draha.startX, draha.startY, draha.cilX, draha.cilY)) {

                    val kandidati = buildList {
                        var y = zad
                        while (y > blizko - 0.6f) {
                            var x = -w / 2 + 0.6f
                            while (x <= w / 2 - 0.6f) { add(x to y); x += 0.4f }
                            y -= 0.4f
                        }
                    }
                    posuny.asSequence().mapNotNull { cx ->
                        kandidati.filter { (x, y) -> hypot(x - cx, y - blizko) >= 1.8f && volna(x, y, cx, blizko) }.maxByOrNull { (x, y) -> hypot(x - cx, y - blizko) }
                            ?.let { (x, y) -> osoba(0, x, y, cx, blizko, PrevisAkce.BEZI) }
                    }.firstOrNull()?.let { draha = it }
                }
                listOf(draha) to k0.copy(x = o, zaber = PrevisZaber.POLOCELEK, pohyb = PrevisPohyb.SLEDUJE, na = 0)
            }
            PRECHAZI -> {
                val zaklad = kameraY + PrevisCas.vzdalenost(PrevisZaber.CELEK, 24, s.naVysku)

                val radky = generateSequence(kameraY + 1.2f) { it + 0.25f }.takeWhile { it < zad + 0.5f }.toList()
                    .sortedBy { kotlin.math.abs(it - zaklad) }
                val (y, pul) = listOf(w / 2 - 0.7f, 2.6f, 2.0f, 1.6f, 1.2f).filter { it <= w / 2 - 0.7f }.flatMap { p ->
                    radky.map { it to p }
                }.firstOrNull { (y, p) -> volna(-p, y, p, y) } ?: (zaklad to (w / 2 - 0.7f))
                listOf(osoba(0, -pul, y, pul, y, PrevisAkce.JDE)) to
                    k0.copy(ohnisko = 24, zaber = PrevisZaber.CELEK, pohyb = PrevisPohyb.STATICKA, na = 0)
            }
            DVA_MLUVI, PRES_RAMENO -> {

                val ota = this == PRES_RAMENO
                val zaklad = if (ota) kameraY + 2.2f else kameraY + PrevisCas.vzdalenost(PrevisZaber.CELEK, 35, s.naVysku) * 0.75f
                fun dvojice(x: Float, y: Float) = if (ota)
                    listOf((x + 0.25f) to (y + 0.6f), (x - 0.25f) to (y - 0.6f))
                else listOf((x - 0.55f) to y, (x + 0.55f) to y)
                val mista = posuny.flatMap { dy -> posuny.map { dx -> dx to zaklad + dy * 0.5f } }
                val (mx, my) = mista.firstOrNull { (x, y) ->
                    y > kameraY + 1.5f && dvojice(x, y).all { (px, py) ->
                        volna(px, py, px, py) && kotlin.math.abs(px) < w / 2 - 0.5f && py < d / 2 - 0.5f
                    }
                } ?: (0f to zaklad)
                val (a, b) = dvojice(mx, my)
                listOf(
                    osoba(0, a.first, a.second, a.first, a.second, PrevisAkce.MLUVI, divaSe = 1),
                    osoba(1, b.first, b.second, b.first, b.second, PrevisAkce.MLUVI, divaSe = 0),
                ) to k0.copy(
                    x = mx,
                    zaber = if (ota) PrevisZaber.PRES_RAMENO else PrevisZaber.POLOCELEK,
                    pohyb = PrevisPohyb.STATICKA, na = if (ota) 0 else -1,
                )
            }
        }

        val navic = stare.drop(postav).map { p ->
            val (x, y) = sada.omez(p.startX, p.startY)
            p.copy(startX = x, startY = y, cilX = x, cilY = y, akce = PrevisAkce.STOJI)
        }
        val omezene = postavy.map { p ->
            val (sx, sy) = sada.omez(p.startX, p.startY, 0.5f)
            val (cx, cy) = sada.omez(p.cilX, p.cilY, 0.5f)
            p.copy(startX = sx, startY = sy, cilX = cx, cilY = cy)
        }
        val nova0 = s.copy(postavy = omezene + navic, kamera = kamera, sablona = this)

        val nejdele = nova0.postavy.indices.maxOfOrNull { PrevisCas(nova0).dojde(it) } ?: 0f
        val sekundy = if (nejdele > 0f) (nejdele + 2f).coerceIn(PrevisScene.MIN_S, PrevisScene.MAX_S) else 6f
        val nova = nova0.copy(sekundy = kotlin.math.ceil(sekundy))

        return if (this == DVA_MLUVI || this == PRES_RAMENO) nova.copy(kamera = PrevisCas.srovnejKameru(nova)) else nova
    }

    companion object {

        fun volnaDraha(kusy: List<PrevisKus>, ax: Float, ay: Float, bx: Float, by: Float): Boolean {
            val n = (hypot(bx - ax, by - ay) / 0.1f).toInt().coerceAtLeast(1)
            return (0..n).all { i ->
                val x = ax + (bx - ax) * i / n
                val y = ay + (by - ay) * i / n
                kusy.none { k ->
                    if (k.konstrukce || k.z > 1.9f) return@none false
                    val a = Math.toRadians(-k.rot.toDouble())
                    val dx = x - k.x; val dy = y - k.y
                    val lx = (dx * kotlin.math.cos(a) - dy * kotlin.math.sin(a)).toFloat()
                    val ly = (dx * kotlin.math.sin(a) + dy * kotlin.math.cos(a)).toFloat()
                    abs(lx) <= k.sx / 2 + 0.28f && abs(ly) <= k.sy / 2 + 0.28f
                }
            }
        }

        fun vychozi(): PrevisScene = KE_KAMERE.pouzij(PrevisScene(sada = PrevisSada.OBYVAK, kusy = PrevisSada.OBYVAK.nabytek()))
    }
}

object PrevisZadani {

    fun prompt(s: PrevisScene): String {
        val cas = PrevisCas(s)
        val k0 = cas.kamera(0f)
        val sb = StringBuilder(s.popis.trim())
        if (sb.isNotEmpty()) sb.append("\n\n")
        sb.append("The scene takes place in ").append(s.sada.promptEn).append(". ")
        vecVZaberu(s, k0)?.let { sb.append(it).append(' ') }

        val sFotkou = s.postavy.withIndex().filter { it.value.fotka != null }
        val jmena = s.postavy.mapIndexed { i, p ->
            sFotkou.indexOfFirst { it.index == i }.takeIf { it >= 0 }?.let { "<Subject ${it + 1}>" }
                ?: if (s.postavy.size == 1) "a person" else "person ${i + 1}"
        }
        sFotkou.forEachIndexed { n, (i, p) ->
            sb.append("<Subject ${n + 1}> is the person in <Picture ${n + 1}>")
            if (p.vzhledEn.isNotBlank()) sb.append(" (").append(p.vzhledEn.trim().trimEnd('.')).append(")")
            sb.append(". ")
            if (p.vyska == PrevisVyska.DITE) sb.append("<Subject ${n + 1}> is a child. ")
        }
        s.postavy.forEachIndexed { i, p ->
            sb.append(velke(jmena[i])).append(' ').append(veta(s, cas, i, jmena, k0)).append(". ")
        }
        sb.append(kameraVeta(s, cas, jmena))
        if (sFotkou.isNotEmpty()) {
            sb.append("\n\n[There are exactly ${sFotkou.size} reference images and nothing else: ")
                .append((1..sFotkou.size).joinToString(", ") { "<Picture $it>" })
                .append(". Keep every person identical to their picture.]")
        }
        return sb.toString()
    }

    private fun velke(t: String) = if (t.startsWith("<")) t else t.replaceFirstChar { it.uppercase() }

    private fun veta(s: PrevisScene, cas: PrevisCas, i: Int, jmena: List<String>, k0: PrevisCas.StavKamery): String {
        val p = s.postavy[i]
        val komu = if (p.divaSe in s.postavy.indices && p.divaSe != i) jmena[p.divaSe] else null
        return when (p.akce) {
            PrevisAkce.STOJI -> "stands still, facing " + (komu ?: "the camera")
            PrevisAkce.MLUVI -> "talks to " + (komu ?: "the camera")
            PrevisAkce.JDE, PrevisAkce.BEZI -> {
                if (!p.hybeSe) return "stands still, facing " + (komu ?: "the camera")
                val sloveso = if (p.akce == PrevisAkce.BEZI) "runs" else "walks"
                val mx = p.cilX - p.startX
                val my = p.cilY - p.startY
                val fx = k0.tx - k0.x
                val fy = k0.ty - k0.y
                val n = hypot(fx, fy).coerceAtLeast(1e-3f)
                val vpred = (mx * fx + my * fy) / n
                val vpravo = (mx * fy - my * fx) / n
                val smer = when {
                    abs(vpravo) >= abs(vpred) -> if (vpravo > 0) "from the left to the right of the frame" else "from the right to the left of the frame"
                    vpred < 0 -> "toward the camera"
                    else -> "away from the camera"
                }
                val konec = (s.snimku - 1) / PrevisScene.FPS.toFloat()
                "$sloveso $smer" + if (cas.dojde(i) < konec - 0.3f) " and stops" else ""
            }
        }
    }

    private fun kameraVeta(s: PrevisScene, cas: PrevisCas, jmena: List<String>): String {
        val k = s.kamera
        val koho = if (k.na in s.postavy.indices) jmena[k.na] else if (s.postavy.size > 1) "the people" else jmena.firstOrNull() ?: "the scene"
        val (a, b) = cas.zabery()
        val uhel = when (k.vyska) {
            PrevisVyskaKamery.OCNI -> ""
            else -> " from a " + k.vyska.promptEn
        }
        val zaber = when {
            a == PrevisZaber.PRES_RAMENO -> "An over-the-shoulder shot of $koho$uhel."
            a == b -> "A ${a.promptEn} of $koho$uhel."
            else -> "It starts as a ${a.promptEn} of $koho$uhel and ends as a ${b.promptEn}."
        }

        val konec = if (b == PrevisZaber.PRES_RAMENO) "an over-the-shoulder shot of $koho" else "a ${b.promptEn} of $koho"
        val pohyb = when (k.pohyb) {
            PrevisPohyb.STATICKA -> H3Kamera.STATICKA
            PrevisPohyb.SLEDUJE -> "The camera pans to follow $koho."
            PrevisPohyb.NAJEZD -> H3Kamera.najeti(koho, konec)
            PrevisPohyb.ODJEZD -> H3Kamera.odjezd(koho, konec)
            PrevisPohyb.JIZDA -> H3Kamera.jizda(k.mira >= 0f, konec)
        }
        return "$zaber $pohyb"
    }

    private fun vecVZaberu(s: PrevisScene, k: PrevisCas.StavKamery): String? {
        val pol = PrevisKamera.senzorSirka(s.naVysku) / 2f / s.kamera.ohnisko
        val vidi = s.kusy.filter { !it.konstrukce && it.sz >= 0.3f }.mapNotNull { kus ->
            val vpred = PrevisCas.vpredu(k, kus.x, kus.y)
            if (vpred < 0.3f) return@mapNotNull null
            val bok = PrevisCas.strana(k, kus.x, kus.y) / vpred
            if (abs(bok) > pol * 1.05f) return@mapNotNull null
            Triple(kus, bok / pol, vpred)
        }.sortedBy { it.third }.distinctBy { it.first.nazevEn }.take(3)
        if (vidi.isEmpty()) return null
        val casti = vidi.map { (kus, poloha, _) ->
            val kde = when {
                poloha < -0.33f -> "on the left"
                poloha > 0.33f -> "on the right"
                else -> "in the middle"
            }
            (if (kus.nazevEn.first().lowercaseChar() in "aeiou") "an " else "a ") + kus.nazevEn + " " + kde
        }
        return "There is " + when (casti.size) {
            1 -> casti[0]
            2 -> casti[0] + " and " + casti[1]
            else -> casti.dropLast(1).joinToString(", ") + " and " + casti.last()
        } + "."
    }
}
