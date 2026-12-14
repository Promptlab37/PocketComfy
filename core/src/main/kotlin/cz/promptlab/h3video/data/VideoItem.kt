package cz.promptlab.h3video.data

import java.io.File

data class VideoItem(
    val id: String,
    val fileName: String,
    val prompt: String,
    val createdAt: Long,
    val seconds: Float,
    val resolution: String,
    val seed: Long,
    val twoImages: Boolean,

    val inGallery: Boolean = false,

    val mode: String = "",

    val tookSeconds: Int = 0,

    val title: String = "",
    val favorite: Boolean = false,

    val retez: String = "",

    val serverFile: String = "",
    val serverSubfolder: String = "",
    val serverType: String = "",

    val serverBytes: Long = 0L,

    val filmNaServeru: String = "",
    val filmSlozka: String = "",

    val filmSekundy: Float = 0f,

    val hudbaStyl: String = "",

    val sHudbou: Boolean = false,

    val filmKoren: String = "",

    val upravy: String = "",

    val filmRodic: String = "",

    val planDialogu: String = "",

    val casyTitulku: String = "",

    val pcZdroj: String = "",

    val volba: String = "",

    val zadani: String = "",
) {

    val doostreno: Boolean get() = FilmVerze.upravy(this).any { it == FilmVerze.OSTRENI || it == FilmVerze.REGEN }

    fun naServeru(slozka: File): Boolean = serverFile.isNotBlank() && !file(slozka).isFile

    val cestaNaPc: String
        get() = pcZdroj.ifBlank {
            if (serverFile.isNotBlank() && serverType.ifBlank { "output" } == "output")
                (if (serverSubfolder.isBlank()) serverFile else "$serverSubfolder/$serverFile") else ""
        }

    val displayTitle: String
        get() = title.ifBlank { prompt.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(96) ?: fileName }

    fun file(slozka: File): File = File(slozka, fileName)

    val isImage: Boolean
        get() = fileName.substringAfterLast('.', "").lowercase() in
            listOf("png", "jpg", "jpeg", "webp")

    val isVideoFile: Boolean get() = !isImage && !isAudio && !isModel3d

    val isAudio: Boolean
        get() = fileName.substringAfterLast('.', "").lowercase() in
            listOf("mp3", "flac", "wav", "opus", "ogg", "m4a")

    val isModel3d: Boolean
        get() = fileName.substringAfterLast('.', "").lowercase() in
            listOf("glb", "gltf")

    companion object
}
