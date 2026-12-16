package cz.promptlab.h3video.ui

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cz.promptlab.h3video.data.Diktat
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.TextMid

@Composable
fun DiktatTlacitko(hodnota: String, naZmenu: (String) -> Unit) {
    val aktualniHodnota by rememberUpdatedState(hodnota)
    val aktualniZmena by rememberUpdatedState(naZmenu)
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val hlas = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val text = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!text.isNullOrBlank()) aktualniZmena(Diktat.spoj(aktualniHodnota, Diktat.pravidla(text)))
    }
    IconButton(onClick = {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "cs-CZ")
            putExtra(RecognizerIntent.EXTRA_PROMPT, t("Mluv…"))
        }

        try { hlas.launch(i) } catch (_: Exception) {
            android.widget.Toast.makeText(ctx, t("Hlasové zadávání v telefonu není k dispozici."), android.widget.Toast.LENGTH_LONG).show()
        }
    }) {
        Icon(Icons.Default.Mic, contentDescription = t("Diktovat"), modifier = Modifier.size(20.dp), tint = TextMid)
    }
}
