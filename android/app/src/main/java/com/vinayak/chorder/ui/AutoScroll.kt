package com.vinayak.chorder.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** From 1 to 9, remembered for the next song. */
class ScrollSpeed(context: Context) {
    private val prefs = context.getSharedPreferences("reading", Context.MODE_PRIVATE)
    var value by mutableIntStateOf(prefs.getInt("speed", 3)); private set
    fun change(by: Int) { value = (value + by).coerceIn(1, 9); prefs.edit().putInt("speed", value).apply() }
}

@Composable
fun rememberScrollSpeed(): ScrollSpeed { val context = LocalContext.current; return remember { ScrollSpeed(context) } }

/** Moves a list up at a steady speed while [running]. */
@Composable
fun AutoScroll(list: LazyListState, running: Boolean, speed: Int, onEnd: () -> Unit) {
    val density = LocalDensity.current
    val atEnd by rememberUpdatedState(onEnd)
    LaunchedEffect(list, running, speed) {
        if (!running) return@LaunchedEffect
        val perSecond = with(density) { (speed * 4).dp.toPx() }
        var last = withFrameNanos { it }
        while (true) {
            val time = withFrameNanos { it }
            // Raw deltas, so dragging the page by hand never cancels the scroll; it just waits.
            if (!list.isScrollInProgress) list.dispatchRawDelta(perSecond * (time - last) / 1e9f)
            last = time
            if (!list.canScrollForward) { atEnd(); break }
        }
    }
}

/** The controls. Black on white when shown under a white page. */
@Composable
fun ScrollBar(speed: ScrollSpeed, paused: Boolean, modifier: Modifier = Modifier, onPaper: Boolean = false, onPause: () -> Unit, onStop: () -> Unit) {
    val ink = if (onPaper) Color.Black else Ink.text
    Row(
        (if (onPaper) modifier else modifier.padding(20.dp)).fillMaxWidth().height(if (onPaper) 56.dp else 64.dp)
            .clip(RoundedCornerShape(if (onPaper) 0.dp else 20.dp)).background(if (onPaper) Color.White else Ink.raised).padding(horizontal = 8.dp),
        Arrangement.SpaceBetween, Alignment.CenterVertically,
    ) {
        RoundIcon(Icons.Rounded.Remove, "Scroll slower", { speed.change(-1) }, tint = ink)
        Text("Speed ${speed.value}", style = style(17.sp, 600, ink).copy(textAlign = TextAlign.Center), maxLines = 1)
        RoundIcon(Icons.Rounded.Add, "Scroll faster", { speed.change(1) }, tint = ink)
        PadKey(if (paused) "Resume" else "Pause", onPause, Modifier.width(84.dp), fill = if (onPaper) Color.White else Ink.raised, size = 17.sp, ink = ink)
        PrimaryButton("Stop", onStop, height = 48.dp, fill = if (onPaper) Color.Black else Ink.brass, ink = if (onPaper) Color.White else Ink.ground)
    }
}
