package hazesmoke

import androidx.compose.animation.core.Easing
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.host.ClrComposeHost
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Surface

private var failures = 0
private fun check(name: String, ok: Boolean, actual: Any?) {
    if (!ok) failures++
    println(if (ok) "ok   $name ($actual)" else "FAIL $name: $actual")
}

private const val W = 200
private const val H = 200

/** A black left and a white right half, and over the top 100 pixels a box with [style]'s blur. */
private class Scene(style: HazeBlurStyle) {
    private val queue = UiQueue()
    private val surface = Surface.makeRasterN32Premul(W, H)
    private val host = ClrComposeHost(post = { queue.post(it) }, widthPx = W, heightPx = H)
    private val bitmap = Bitmap().also { it.allocN32Pixels(W, H, false) }
    private var frameTime = 0L
    var right by mutableStateOf(Color.White)

    init {
        host.setContent {
            val haze = rememberHazeState()
            Box {
                Box(
                    Modifier.size(W.dp, H.dp).hazeSource(haze).drawBehind {
                        drawRect(Color.Black)
                        drawRect(right, Offset(size.width / 2, 0f), Size(size.width / 2, size.height))
                    },
                )
                Box(Modifier.size(W.dp, 100.dp).hazeBlur(HazeInput.Sources(haze), style))
            }
        }
        draw()
    }

    fun draw() {
        repeat(8) {
            Snapshot.sendApplyNotifications()
            queue.drain()
            frameTime += 16_000_000L
            surface.canvas.clear(0)
            host.render(surface.canvas, frameTime)
        }
        surface.readPixels(bitmap, 0, 0)
    }

    fun argb(x: Int, y: Int): Int = bitmap.getColor(x, y)
    fun red(x: Int, y: Int): Int = (argb(x, y) ushr 16) and 0xff
    fun green(x: Int, y: Int): Int = (argb(x, y) ushr 8) and 0xff

    /** How many pixels of row [y] are neither black nor white: the width of the blurred edge. */
    fun edge(y: Int): Int = (0 until W).count { red(it, y) in 8..247 }
    fun close() = host.close()
}

private fun scene(name: String, style: HazeBlurStyle, block: Scene.() -> Unit) {
    try {
        val scene = Scene(style)
        scene.block()
        scene.close()
    } catch (e: Throwable) {
        check(name, false, e.stackTraceToString().take(3000))
    }
}

fun main() {
    scene("blur", HazeBlurStyle { blurRadius(20.dp); noiseFactor(0f); backgroundColor(Color.Black) }) {
        check("the edge under the box is blurred", edge(50) in 20..90, edge(50))
        check("the blur is even around the edge", red(100, 50) in 100..155, red(100, 50))
        check("away from the edge the colours stay", red(10, 50) < 8 && red(190, 50) > 247, "${red(10, 50)} ${red(190, 50)}")
        check("below the box the edge is sharp", edge(150) == 0, edge(150))
        right = Color.Red
        draw()
        check("a change of the source is drawn", red(190, 50) > 247 && green(190, 50) < 8, "${red(190, 50)} ${green(190, 50)}")
    }
    scene("tint", HazeBlurStyle {
        blurRadius(28.dp); noiseFactor(0f); backgroundColor(Color.Black)
        colorEffects(listOf(HazeColorEffect.tint(Color.Black.copy(alpha = 0.5f))))
    }) {
        check("the tint darkens the blur", red(190, 50) in 120..135, red(190, 50))
        check("the tinted edge is blurred", (0 until W).count { red(it, 50) in 8..119 } > 20, red(100, 50))
    }
    for (easing in listOf<Pair<String, Easing>>("linear" to Easing { it }, "eased" to Easing { it * it })) {
        val progressive = HazeProgressive.verticalGradient(easing.second, 0f, 1f, 100f, 0f)
        scene("progressive", HazeBlurStyle {
            blurRadius(20.dp); noiseFactor(0f); backgroundColor(Color.Black)
            progressive(progressive); colorEffects(emptyList())
        }) {
            val edges = listOf(5, 50, 95).map { edge(it) }
            check("progressive blur fades out downwards, ${easing.first}", edges[0] > edges[1] && edges[1] > edges[2] && edges[0] > 20 && edges[2] < 12, edges)
        }
    }
    scene("noise", HazeBlurStyle { blurRadius(20.dp); noiseFactor(0.15f); backgroundColor(Color.Black) }) {
        // Noise is blended with soft light, which leaves black and white as they are.
        right = Color.Gray
        draw()
        val values = (160 until 200).map { red(it, 50) }.distinct().size
        check("noise is drawn", values > 3, values)
    }
    scene("no blur", HazeBlurStyle {
        blurEnabled(false); backgroundColor(Color.Black)
        fallbackColorEffect(HazeColorEffect.tint(Color.Blue))
    }) {
        check("without blur the fallback tint is drawn", argb(190, 50) == 0xff0000ff.toInt(), argb(190, 50).toUInt().toString(16))
    }
    println(if (failures == 0) "HAZE SMOKE PASSED" else "HAZE SMOKE FAILED ($failures)")
    System.Environment.Exit(if (failures == 0) 0 else 1)
}
