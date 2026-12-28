package cz.promptlab.h3video.ui

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

@Composable
fun OknoPresObrazovku(onZavrit: () -> Unit, obsah: @Composable () -> Unit) {
    Dialog(onDismissRequest = onZavrit, properties = DialogProperties(decorFitsSystemWindows = false)) {
        val pohled = LocalView.current
        SideEffect { roztahni(pohled) }
        Box(Modifier.fillMaxSize()) { obsah() }
    }
}

private fun roztahni(pohled: View) {
    val okno = (pohled.parent as? DialogWindowProvider)?.window ?: return
    WindowCompat.setDecorFitsSystemWindows(okno, false)
    okno.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    okno.decorView.setPadding(0, 0, 0, 0)
    okno.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
    val a = okno.attributes
    a.gravity = Gravity.FILL
    if (Build.VERSION.SDK_INT >= 30) {
        a.fitInsetsTypes = 0
        a.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    } else if (Build.VERSION.SDK_INT >= 28) {
        a.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }
    okno.attributes = a
    okno.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
    WindowCompat.getInsetsController(okno, okno.decorView).apply {
        isAppearanceLightStatusBars = false
        isAppearanceLightNavigationBars = false
    }
}
