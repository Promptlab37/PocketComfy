package cz.promptlab.h3video

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Modifier
import cz.promptlab.h3video.comfy.Stage
import cz.promptlab.h3video.engine.GenState
import cz.promptlab.h3video.ui.ProgressScreen
import cz.promptlab.h3video.ui.theme.H3Theme
import cz.promptlab.h3video.ui.theme.Ink
import cz.promptlab.h3video.util.Preview

class UkazkaPrubehuActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val od = System.currentTimeMillis()
        val nahled = Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888).also { b ->
            val p = Paint().apply { shader = LinearGradient(0f, 0f, 640f, 360f, 0xFF3A4A5C.toInt(), 0xFFB08A5A.toInt(), Shader.TileMode.CLAMP) }
            Canvas(b).drawRect(0f, 0f, 640f, 360f, p)
        }
        val stav = when (intent.getStringExtra("stav")) {
            "fronta" -> GenState.Running(null, Stage.QUEUED, 0.06f, queuePosition = 1, startedAt = od - 12_000, label = "Film ze storyboardu")
            "model" -> GenState.Running(null, Stage.MODELS, 0.14f, startedAt = od - 48_000, preparing = true, label = "Film ze storyboardu")
            "prenos" -> GenState.Running(null, Stage.DOWNLOADING, 0.96f, startedAt = od - 402_000, transferDone = 18_400_000, transferTotal = 31_000_000, fazeOd = od - 9_000, preview = Preview.Frames(listOf(nahled), 1), label = "Film ze storyboardu", rozliseni = "960×544")

            "film" -> GenState.Running(null, Stage.SAMPLING, 0.52f, step = 13, totalSteps = 24, useku = 3, filmUseky = true, krokySegmentu = true, startedAt = od - 600_000, fazeOd = od - 500_000, secondsPerStep = 40.0, preview = Preview.Frames(listOf(nahled), 1), label = "Film ze storyboardu", rozliseni = "1152×640")

            "film_zadani" -> GenState.Running(null, Stage.SAMPLING, 0.1f, step = 1, totalSteps = 24, useku = 3, filmUseky = true, krokySegmentu = true, startedAt = od - 60_000, fazeOd = od - 20_000, secondsPerStep = 40.0, label = "Film ze storyboardu", rozliseni = "1152×640",
                vylepseneZadani = (1..3).joinToString("\n\n") { u -> "Úsek $u\n" + (1..4).joinToString("\n") { "[Shot $it] A wide shot shows <Subject 1> on the left and <Subject 2> on the right seated at a long table in a glass office; she slides a grey folder across the table and he looks down at it and nods slowly, lips closed." } })

            "zadani", "zadani_nahled" -> GenState.Running(null, Stage.SAMPLING, 0.2f, step = 3, totalSteps = 25, startedAt = od - 30_000, fazeOd = od - 8_000, secondsPerStep = 3.0, isImage = true, isT2i = true, preview = if (intent.getStringExtra("stav") == "zadani_nahled") Preview.Frames(listOf(nahled), 1) else null, label = "Obrázek", vylepseneZadani = "A red fox curled up in deep fresh snow at dawn, soft golden backlight rimming its fur, breath visible in the cold air, shallow depth of field, photorealistic.")
            "obrazek" ->GenState.Running(null, Stage.SAMPLING, 0.52f, step = 13, totalSteps = 25, startedAt = od - 41_000, fazeOd = od - 39_000, secondsPerStep = 3.0, isImage = true, isT2i = true, preview = Preview.Frames(listOf(nahled), 1), label = "Obrázek")
            else -> GenState.Running(null, Stage.SAMPLING, 0.58f, step = 7, totalSteps = 12, startedAt = od - 215_000, fazeOd = od - 60_000, secondsPerStep = 23.0, preview = Preview.Frames(listOf(nahled), 1), label = "Film ze storyboardu", rozliseni = "960×544")
        }
        setContent {
            H3Theme {
                Box(Modifier.fillMaxSize().background(Ink).statusBarsPadding().navigationBarsPadding()) {
                    ProgressScreen(state = stav, onMinimize = {}, onCancel = {})
                }
            }
        }
    }
}
