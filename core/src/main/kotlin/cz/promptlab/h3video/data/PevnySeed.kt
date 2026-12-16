package cz.promptlab.h3video.data

data class PevnySeed(val karta: Mode, val seed: Long) {
    companion object {

        fun proBeh(cekajici: PevnySeed?, mode: Mode, podkarta: Mode? = null): Long? =
            cekajici?.takeIf { it.seed > 0L && (it.karta == mode || it.karta == podkarta) }?.seed

        fun params(p: GenParams, seed: Long?): GenParams = if (seed == null) p else p.copy(seed = seed, randomSeed = false)
    }
}
