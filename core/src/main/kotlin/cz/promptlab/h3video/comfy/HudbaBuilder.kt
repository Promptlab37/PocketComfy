package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.MusicMotor
import cz.promptlab.h3video.data.MusicScene
import org.json.JSONObject

object HudbaBuilder {

    fun build(scene: MusicScene, seed: Long, predloha: String = ""): JSONObject = when (scene.motor) {
        MusicMotor.YUE2 -> Yue2MusicBuilder.build(scene, seed, predloha)
        MusicMotor.ACE_FLASH -> AceMusicFlashBuilder.build(scene, seed)
    }

    fun jeAce(nodeClasses: Map<String, String>): Boolean =
        nodeClasses.values.any { it == "TextEncodeAceMusicFlash" || it == "AceMusicFlashGenerateABC" }

    fun stageForClass(nodeClasses: Map<String, String>, cls: String?): Stage =
        if (jeAce(nodeClasses)) AceMusicFlashBuilder.stageForClass(cls) else Yue2MusicBuilder.stageForClass(cls)

    fun rangeForClass(nodeClasses: Map<String, String>, cls: String?): Pair<Float, Float> =
        if (jeAce(nodeClasses)) AceMusicFlashBuilder.rangeForClass(cls) else Yue2MusicBuilder.rangeForClass(cls)

    fun reportsSteps(cls: String?): Boolean = cls == "KSampler"

    fun nodeClasses(wf: JSONObject): Map<String, String> = Yue2MusicBuilder.nodeClasses(wf)
}
