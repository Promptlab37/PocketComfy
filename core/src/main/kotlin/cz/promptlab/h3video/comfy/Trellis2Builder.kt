package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.Model3dKvalita
import cz.promptlab.h3video.data.Model3dMotor
import cz.promptlab.h3video.data.Model3dScene
import org.json.JSONArray
import org.json.JSONObject
import cz.promptlab.h3video.util.ZdrojeRegistr

object Trellis2Builder {

    const val N_IMAGE = "122"
    const val N_CROP = "312"
    const val N_BG_MODEL = "193"
    const val N_BG = "192"
    const val N_CLIP_VISION = "15"
    const val N_UNET = "40"
    const val N_VAE_SHAPE = "117"
    const val N_VAE_TEXTURE = "118"

    const val N_KS_STRUCTURE = "3"
    const val N_KS_SHAPE = "18"
    const val N_KS_UPSAMPLE = "23"
    const val N_KS_TEXTURE = "12"

    const val N_UPSAMPLE = "94"
    const val N_TEXTURE_SIZE = "288"
    const val N_DECIMATE = "186"
    const val N_REMESH = "241"

    const val N_UKLID_SIT = "500"
    const val N_UKLID_PECENI = "501"

    const val N_UKLID_TVAR = "502"

    const val N_DECODE_SHAPE = "92"

    const val N_COND = "299"
    const val N_SHAPE_STAGE = "91"

    const val N_MOGE_MODEL = "600"
    const val N_MOGE = "601"
    const val N_FOV = "602"
    const val N_PIXAL_COND = "603"

    const val MOGE_MODEL_FILE = "moge_2_vitl_normal_fp16.safetensors"

    const val TRIDA_UKLIDU = "VRAMCleanup"
    const val N_MESHINFO = "202"
    const val N_DECODE_TEXTURE = "93"
    const val N_BAKE = "147"
    const val N_NORMAL = "224"

    const val N_PAINT = "252"
    const val N_PBR = "260"
    const val N_SAVE = "400"

    const val STEPS_CELKEM = 12 + 20 + 12 + 12

    private var cached: String? = null

    private fun template(): String = cached ?: ZdrojeRegistr.text("workflow_trellis2").also { cached = it }

    fun build(scene: Model3dScene, seed: Long, images: List<String>,
        uklidVram: Boolean = false,
    ): JSONObject = build(template(), scene, seed, images, uklidVram)

    fun build(
        template: String,
        scene: Model3dScene,
        seed: Long,
        images: List<String>,

        uklidVram: Boolean = false,
    ): JSONObject {
        val wf = JSONObject(template)
        wf.inputs(N_IMAGE).put("image", images.getOrElse(0) { "" })

        val zaklad = seed and 0xFFFF_FFFFL
        listOf(N_KS_STRUCTURE, N_KS_SHAPE, N_KS_UPSAMPLE, N_KS_TEXTURE)
            .forEachIndexed { i, id -> wf.inputs(id).put("seed", (zaklad + i) and 0xFFFF_FFFFL) }

        wf.inputs(N_KS_STRUCTURE).put("steps", scene.kvalita.krokyStruktura)
        wf.inputs(N_KS_SHAPE).put("steps", scene.kvalita.krokyTvar)
        wf.inputs(N_KS_UPSAMPLE).put("steps", scene.kvalita.krokyZjemneni)
        wf.inputs(N_KS_TEXTURE).put("steps", scene.kvalita.krokyTextura)

        wf.inputs(N_UPSAMPLE).put("target_resolution", scene.detail)
        wf.inputs(N_TEXTURE_SIZE).put("value", scene.textura)

        if (scene.motor == Model3dMotor.PIXAL3D) vlozPixal3d(wf)
        if (scene.motor == Model3dMotor.PIXAL3D_MV) vlozPixal3dMv(wf, scene.slotyPohledu, images)
        if (uklidVram) vlozUklid(wf)
        wf.inputs(N_REMESH).put("resolution", scene.kvalita.remesh)
        wf.inputs(N_REMESH).put("smooth_iters", scene.kvalita.vyhlazeni)
        wf.inputs(N_DECIMATE).put("target_face_count", scene.kvalita.plochy)
        wf.inputs(N_NORMAL).put("resolution", scene.kvalita.normaly)

        val konec = if (scene.kvalita.jePbr) N_PBR else N_PAINT
        wf.inputs(N_SAVE).put("mesh", JSONArray().put(konec).put(0))
        return wf
    }

    private fun JSONObject.inputs(node: String): JSONObject =
        getJSONObject(node).getJSONObject("inputs")

    private fun vlozPixal3d(wf: JSONObject) {
        wf.inputs(N_UNET).put("unet_name", Model3dMotor.PIXAL3D.unet)
        wf.inputs(N_CLIP_VISION).put("clip_name", Model3dMotor.PIXAL3D.clipVision)
        wf.inputs(N_CROP).put("pad_factor", Model3dMotor.PIXAL3D.padFactor)

        val obrazek = org.json.JSONArray().put(N_CROP).put(0)

        wf.put(
            N_MOGE_MODEL,
            node("LoadMoGeModel", "Odhad geometrie", JSONObject().put("model_name", MOGE_MODEL_FILE)),
        )
        wf.put(
            N_MOGE,
            node(
                "MoGeInference", "Geometrie fotky",
                JSONObject()
                    .put("moge_model", org.json.JSONArray().put(N_MOGE_MODEL).put(0))
                    .put("image", obrazek)

                    .put("resolution_level", 9)
                    .put("fov_x_degrees", 0.0)
                    .put("batch_size", 4)
                    .put("force_projection", true)
                    .put("apply_mask", true)

                    .put("refine_steps", 3),
            ),
        )
        wf.put(
            N_FOV,
            node(
                "MoGeGeometryToFOV", "Úhel záběru",
                JSONObject()
                    .put("moge_geometry", org.json.JSONArray().put(N_MOGE).put(0))
                    .put("axis", "horizontal")
                    .put("unit", "degrees"),
            ),
        )
        wf.put(
            N_PIXAL_COND,
            node(
                "Pixal3DConditioning", "Pixal3D zadání",
                JSONObject()
                    .put("clip_vision_model", org.json.JSONArray().put(N_CLIP_VISION).put(0))
                    .put("image", obrazek)
                    .put("camera_angle_x", org.json.JSONArray().put(N_FOV).put(0)),
            ),
        )

        wf.keys().asSequence().toList().forEach { id ->
            if (id == N_PIXAL_COND) return@forEach
            val vstupy = wf.optJSONObject(id)?.optJSONObject("inputs") ?: return@forEach
            vstupy.keys().asSequence().toList().forEach { klic ->
                val v = vstupy.opt(klic)
                if (v is org.json.JSONArray && v.length() == 2 && v.optString(0) == N_COND) {
                    vstupy.put(klic, org.json.JSONArray().put(N_PIXAL_COND).put(v.optInt(1)))
                }
            }
        }

        wf.remove(N_COND)
    }

    fun nPohledu(i: Int) = (700 + 10 * i).toString()
    const val N_MV_COND = "690"

    private fun vlozPixal3dMv(wf: JSONObject, sloty: List<String>, images: List<String>) {
        val m = Model3dMotor.PIXAL3D_MV
        wf.inputs(N_UNET).put("unet_name", m.unet)
        wf.inputs(N_CLIP_VISION).put("clip_name", m.clipVision)
        wf.inputs(N_CROP).put("pad_factor", m.padFactor)
        val predni = org.json.JSONArray().put(N_CROP).put(0)
        wf.put(N_MOGE_MODEL, node("LoadMoGeModel", "Odhad geometrie", JSONObject().put("model_name", MOGE_MODEL_FILE)))
        wf.put(N_MOGE, node("MoGeInference", "Geometrie fotky", JSONObject()
            .put("moge_model", org.json.JSONArray().put(N_MOGE_MODEL).put(0))
            .put("image", predni)
            .put("resolution_level", 9).put("fov_x_degrees", 0.0).put("batch_size", 4)
            .put("force_projection", true).put("apply_mask", true).put("refine_steps", 3)))
        wf.put(N_FOV, node("MoGeGeometryToFOV", "Úhel záběru", JSONObject()
            .put("moge_geometry", org.json.JSONArray().put(N_MOGE).put(0))
            .put("axis", "horizontal").put("unit", "degrees")))
        val cond = JSONObject()
            .put("clip_vision_model", org.json.JSONArray().put(N_CLIP_VISION).put(0))
            .put("fov", org.json.JSONArray().put(N_FOV).put(0))
            .put("front", predni)
        sloty.drop(1).forEachIndexed { i, slot ->
            val b = nPohledu(i).toInt()
            wf.put("$b", node("LoadImage", "Pohled $slot", JSONObject().put("image", images.getOrElse(i + 1) { "" })))
            wf.put("${b + 1}", node("RemoveBackground", "Pozadí $slot", JSONObject()
                .put("bg_removal_model", org.json.JSONArray().put(N_BG_MODEL).put(0))
                .put("image", org.json.JSONArray().put("$b").put(0))))
            wf.put("${b + 2}", node("ImageCropToMask", "Ořez $slot", JSONObject()
                .put("width", 1024).put("height", 1024).put("pad_factor", m.padFactor).put("grow_mask", 0)
                .put("images", org.json.JSONArray().put("$b").put(0))
                .put("masks", org.json.JSONArray().put("${b + 1}").put(0))
                .put("background", "#000000")))
            cond.put(slot, org.json.JSONArray().put("${b + 2}").put(0))
        }
        wf.put(N_MV_COND, node("Pixal3DMultiViewConditioning", "Pixal3D 4 pohledy", cond))
        wf.keys().asSequence().toList().forEach { id ->
            if (id == N_MV_COND) return@forEach
            val vstupy = wf.optJSONObject(id)?.optJSONObject("inputs") ?: return@forEach
            vstupy.keys().asSequence().toList().forEach { klic ->
                val v = vstupy.opt(klic)
                if (v is org.json.JSONArray && v.length() == 2 && v.optString(0) == N_COND) {
                    vstupy.put(klic, org.json.JSONArray().put(N_MV_COND).put(v.optInt(1)))
                }
            }
        }
        wf.remove(N_COND)
    }

    private fun node(trida: String, titulek: String, vstupy: JSONObject): JSONObject =
        JSONObject()
            .put("class_type", trida)
            .put("inputs", vstupy)
            .put("_meta", JSONObject().put("title", titulek))

    private fun vlozUklid(wf: JSONObject) {
        fun uklid(id: String, zdroj: String) {
            wf.put(
                id,
                JSONObject()
                    .put("class_type", TRIDA_UKLIDU)
                    .put(
                        "inputs",
                        JSONObject()
                            .put("anything", org.json.JSONArray().put(zdroj).put(0))
                            .put("offload_model", true)
                            .put("offload_cache", true),
                    )
                    .put("_meta", JSONObject().put("title", "Uvolnit paměť grafiky")),
            )
        }

        uklid(N_UKLID_TVAR, N_KS_UPSAMPLE)
        wf.inputs(N_DECODE_SHAPE).put("samples", org.json.JSONArray().put(N_UKLID_TVAR).put(0))

        uklid(N_UKLID_SIT, N_MESHINFO)
        wf.inputs(N_REMESH).put("mesh", org.json.JSONArray().put(N_UKLID_SIT).put(0))

        uklid(N_UKLID_PECENI, N_DECODE_TEXTURE)
        wf.inputs(N_BAKE).put("voxel_colors", org.json.JSONArray().put(N_UKLID_PECENI).put(0))
    }

    fun stageForClass(cls: String?): Stage = when (cls) {
        "UNETLoader", "VAELoader", "CLIPVisionLoader", "LoadBackgroundRemovalModel",
        "ModelSamplingSD3", "RescaleCFG", "CFGOverride" -> Stage.MODELS
        "LoadImage", "RemoveBackground", "ImageCropToMask" -> Stage.REFERENCES

        "LoadMoGeModel", "MoGeInference", "MoGeGeometryToFOV", "Pixal3DConditioning", "Pixal3DMultiViewConditioning",
        "Trellis2Conditioning", "EmptyTrellis2LatentStructure", "Trellis2ShapeStage",
        "Trellis2UpsampleStage", "Trellis2TextureStage", "PrimitiveInt" -> Stage.ENCODING
        "KSampler" -> Stage.SAMPLING
        "VaeDecodeStructureTrellis2", "VaeDecodeShapeTrellis",
        "VaeDecodeTextureTrellis" -> Stage.DECODING
        "GetMeshInfo", "RemeshMesh", "DecimateMesh", "MeshSmoothNormals", "UnwrapMesh",
        "BakeTextureFromVoxel", "BakeNormalMapFromMesh", "BakeAmbientOcclusion",
        "ApplyTextureToMesh", "PaintMesh", "VoxelToMesh",

        TRIDA_UKLIDU -> Stage.MUXING
        "SaveGLB" -> Stage.FINISHING
        else -> Stage.SAMPLING
    }

    fun rangeForClass(cls: String?): Pair<Float, Float> = when (stageForClass(cls)) {
        Stage.MODELS -> 0.00f to 0.05f
        Stage.REFERENCES -> 0.05f to 0.08f
        Stage.ENCODING -> 0.08f to 0.12f
        Stage.SAMPLING -> 0.12f to 0.70f
        Stage.DECODING -> 0.70f to 0.76f
        Stage.MUXING -> 0.76f to 0.88f
        else -> 0.88f to 0.90f
    }

    fun reportsSteps(cls: String?): Boolean = cls == "KSampler"

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()
}
