package cz.promptlab.h3video.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.compose.ui.platform.LocalContext
import cz.promptlab.h3video.util.ImageUtils
import io.github.sceneview.SceneView
import kotlinx.coroutines.suspendCancellableCoroutine
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.google.android.filament.gltfio.FilamentInstance
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextLow
import dev.romainguy.kotlin.math.Float3
import dev.romainguy.kotlin.math.Quaternion
import dev.romainguy.kotlin.math.normalize
import io.github.sceneview.Scene
import io.github.sceneview.node.ModelNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberNodes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

private const val STUPNU_ZA_VTERINU = 22f

private const val STUPNU_NA_PIXEL = 0.35f

private const val MAX_PREKLOPENI = 89f

fun natoceniModelu(yaw: Float, pitch: Float): Quaternion = normalize(
    Quaternion.fromAxisAngle(Float3(1f, 0f, 0f), -pitch) *
        Quaternion.fromAxisAngle(Float3(0f, 1f, 0f), yaw)
)

private suspend fun sejmiNahled(pohled: SceneView, cil: File) {
    if (pohled.width <= 0 || pohled.height <= 0) return
    val snimek = Bitmap.createBitmap(pohled.width, pohled.height, Bitmap.Config.ARGB_8888)
    val ok = suspendCancellableCoroutine { pokracuj ->
        runCatching {
            PixelCopy.request(pohled, snimek, { vysledek ->
                pokracuj.resume(vysledek == PixelCopy.SUCCESS) {}
            }, Handler(Looper.getMainLooper()))
        }.onFailure { pokracuj.resume(false) {} }
    }
    if (!ok) {
        snimek.recycle()
        return
    }
    withContext(Dispatchers.IO) {
        runCatching {
            val maly = ImageUtils.scaleTo(snimek, 480)
            cil.outputStream().use { maly.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            if (maly != snimek) maly.recycle()
        }
    }
    snimek.recycle()
}

@Composable
fun Model3dPrehlizec(soubor: File, modifier: Modifier = Modifier) {
    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)

    var instance by remember(soubor.absolutePath) { mutableStateOf<FilamentInstance?>(null) }
    var chyba by remember(soubor.absolutePath) { mutableStateOf<String?>(null) }

    LaunchedEffect(soubor.absolutePath) {
        runCatching {
            val bajty = withContext(Dispatchers.IO) { soubor.readBytes() }

            val buffer = ByteBuffer.allocateDirect(bajty.size).apply {
                put(bajty)
                rewind()
            }
            modelLoader.createModelInstance(buffer)
        }.onSuccess { instance = it }
            .onFailure { chyba = it.message ?: it::class.java.simpleName }
    }

    val uzly = rememberNodes { }
    var uzel by remember(soubor.absolutePath) { mutableStateOf<ModelNode?>(null) }
    LaunchedEffect(instance) {
        uzly.clear()
        uzel = instance?.let { ModelNode(modelInstance = it, scaleToUnits = 1f) }
        uzel?.let { uzly.add(it) }
    }

    var otacetSam by remember(soubor.absolutePath) { mutableStateOf(true) }
    var yaw by remember(soubor.absolutePath) { mutableFloatStateOf(0f) }
    var pitch by remember(soubor.absolutePath) { mutableFloatStateOf(0f) }

    LaunchedEffect(uzel, otacetSam) {
        val n = uzel ?: return@LaunchedEffect
        n.quaternion = natoceniModelu(yaw, pitch)
        if (!otacetSam) return@LaunchedEffect
        var minule = 0L
        while (true) {
            withFrameNanos { cas ->
                if (minule != 0L) {
                    val dt = (cas - minule) / 1_000_000_000f

                    yaw += STUPNU_ZA_VTERINU * dt
                    n.quaternion = natoceniModelu(yaw, pitch)
                }
                minule = cas
            }
        }
    }

    val ctx = LocalContext.current
    var pohled by remember(soubor.absolutePath) { mutableStateOf<SceneView?>(null) }
    LaunchedEffect(uzel, pohled) {
        val p = pohled ?: return@LaunchedEffect
        if (uzel == null) return@LaunchedEffect
        val cil = ImageUtils.nahled3d(ctx, soubor)
        if (cil.exists() && cil.length() > 0) return@LaunchedEffect
        repeat(45) { withFrameNanos { } }
        sejmiNahled(p, cil)
    }

    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(Surface2)
    ) {
        Scene(
            modifier = Modifier.fillMaxSize(),
            engine = engine,
            modelLoader = modelLoader,
            childNodes = uzly,
            onViewCreated = { pohled = this },
        )

        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(uzel) {
                    val n = uzel ?: return@pointerInput
                    detectTransformGestures { _, posun, priblizeni, _ ->
                        otacetSam = false

                        yaw += posun.x * STUPNU_NA_PIXEL
                        pitch = (pitch - posun.y * STUPNU_NA_PIXEL)
                            .coerceIn(-MAX_PREKLOPENI, MAX_PREKLOPENI)
                        n.quaternion = natoceniModelu(yaw, pitch)
                        if (priblizeni != 1f) {
                            val m = (n.scale.x * priblizeni).coerceIn(0.3f, 5f)
                            n.scale = Float3(m, m, m)
                        }
                    }
                }
        )

        chyba?.let {
            Text(
                t("Model se nepodařilo načíst: %s").format(it),
                style = MaterialTheme.typography.bodySmall, color = TextLow,
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
            )
        }
    }
}
