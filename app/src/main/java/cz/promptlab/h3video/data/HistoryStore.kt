package cz.promptlab.h3video.data

import android.content.Context
import java.io.File

fun VideoItem.Companion.videosDir(ctx: Context): File =
    File(ctx.filesDir, "videos").also { it.mkdirs() }

object VystupyPcSoubory {
    val soubory = java.util.concurrent.ConcurrentHashMap<String, File>()
}

fun vystupPcJakoVysledek(f: File, mode: String = ""): VideoItem {
    val id = "pc:" + f.absolutePath
    VystupyPcSoubory.soubory[id] = f
    return VideoItem(
        id = id, fileName = f.name, prompt = "", createdAt = System.currentTimeMillis(), seconds = 0f,
        resolution = "", seed = 0L, twoImages = false, mode = mode,
    )
}

fun VideoItem.file(ctx: Context): File = VystupyPcSoubory.soubory[id] ?: file(VideoItem.videosDir(ctx))

fun VideoItem.naServeru(ctx: Context): Boolean = naServeru(VideoItem.videosDir(ctx))

class HistoryStore(private val ctx: Context) {

    private val sp = ctx.getSharedPreferences("h3history", Context.MODE_PRIVATE)

    companion object {
        private val lock = Any()

        val zmeny: kotlinx.coroutines.flow.StateFlow<Long> get() = ZmenyHistorie.pocet
    }

    fun all(): List<VideoItem> = synchronized(lock) { allLocked() }

    private fun allLocked(): List<VideoItem> {
        val raw = sp.getString("items", "[]")!!
        val decoded = HistoryCodec.decode(raw)

        if (decoded.damaged && !sp.contains("items_recovery")) {
            sp.edit().putString("items_recovery", raw).apply()
        }

        val list = decoded.items.filter { it.file(ctx).isFile || it.serverFile.isNotBlank() }
        val sorted = list.sortedByDescending { it.createdAt }

        if (list.size != decoded.items.size) persist(sorted)
        return sorted
    }

    fun add(item: VideoItem) = synchronized(lock) {
        val list = allLocked().toMutableList()
        list.removeAll { it.id == item.id }
        list.add(0, item)
        persist(list)
    }

    fun update(item: VideoItem) = synchronized(lock) {
        persist(allLocked().map { if (it.id == item.id) item else it })
    }

    fun markInGallery(id: String) = synchronized(lock) {
        val list = allLocked().map { if (it.id == id) it.copy(inGallery = true) else it }
        persist(list)
    }

    fun rename(id: String, title: String) = synchronized(lock) {
        persist(allLocked().map { if (it.id == id) it.copy(title = title.trim().take(120)) else it })
    }

    fun toggleFavorite(id: String) = synchronized(lock) {
        persist(allLocked().map { if (it.id == id) it.copy(favorite = !it.favorite) else it })
    }

    fun opravDelky(zmerene: Map<String, Float>): Boolean = synchronized(lock) {
        val list = allLocked()
        var zmena = false
        val novy = list.map { item ->
            val skutecna = zmerene[item.id] ?: return@map item

            if (kotlin.math.abs(item.seconds - skutecna) < 0.15f) item
            else { zmena = true; item.copy(seconds = skutecna) }
        }
        if (zmena) persist(novy)
        zmena
    }

    fun totalBytes(): Long = all().sumOf { runCatching { it.file(ctx).length() }.getOrDefault(0L) }

    fun remove(item: VideoItem) = synchronized(lock) {
        runCatching { item.file(ctx).delete() }
        persist(allLocked().filterNot { it.id == item.id })
    }

    fun removeEntry(item: VideoItem) = synchronized(lock) {
        persist(allLocked().filterNot { it.id == item.id })
    }

    fun nastavPcZdroj(cesty: Map<String, String>) = synchronized(lock) {
        if (cesty.isEmpty()) return@synchronized
        persist(allLocked().map { item -> cesty[item.id]?.let { item.copy(pcZdroj = it) } ?: item })
    }

    fun odeberSoubory(ids: Set<String>): List<VideoItem> = synchronized(lock) {
        val vse = allLocked()
        val pryc = vse.filter { it.id in ids }
        pryc.forEach { runCatching { it.file(ctx).delete() } }
        if (pryc.isNotEmpty()) persist(vse.filterNot { it.id in ids })
        pryc
    }

    fun removeEntries(ids: Set<String>) = synchronized(lock) {
        persist(allLocked().filterNot { it.id in ids })
    }

    fun restoreEntries(items: List<VideoItem>) = synchronized(lock) {
        val ids = items.map { it.id }.toSet()
        persist((allLocked().filterNot { it.id in ids } + items).sortedByDescending { it.createdAt })
    }

    private fun persist(list: List<VideoItem>) {
        val predtim = sp.getString("items", null)

        val potom = HistoryCodec.encode(ZnovuSUpravou.jenUNejnovejsich(list))
        sp.edit().putString("items", potom).apply()
        ZmenyHistorie.zapsano(predtim, potom)
    }
}
