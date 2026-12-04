package app.motonav.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import app.motonav.routing.TrafficControl
import kotlin.math.cos
import kotlin.math.sin

/** Μικρό σήμα στην καρτέλα οδηγίας: φανάρι (τρία φώτα) ή ΣΤΟΠ (κόκκινο οκτάγωνο). */
@Composable
fun TrafficControlBadge(control: TrafficControl, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        when (control) {
            TrafficControl.SIGNALS -> {
                val w = size.width * 0.46f
                val h = size.height
                val x = (size.width - w) / 2
                drawRoundRect(Color(0xFF2A2A33), Offset(x, 0f), Size(w, h), CornerRadius(w * 0.3f))
                drawRoundRect(Color(0xFF8A8A96), Offset(x, 0f), Size(w, h), CornerRadius(w * 0.3f), style = Stroke(size.minDimension * 0.04f))
                val r = w * 0.3f
                listOf(Color(0xFFE53935), Color(0xFFFFB300), Color(0xFF43A047)).forEachIndexed { i, col ->
                    drawCircle(col, r, Offset(size.width / 2, h * (0.2f + 0.3f * i)))
                }
            }
            TrafficControl.STOP -> {
                val cx = size.width / 2
                val cy = size.height / 2
                val rad = size.minDimension / 2
                fun oct(rr: Float) = Path().apply {
                    for (i in 0 until 8) {
                        val a = Math.toRadians(22.5 + 45.0 * i)
                        val px = cx + rr * cos(a).toFloat()
                        val py = cy + rr * sin(a).toFloat()
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                drawPath(oct(rad), Color.White)
                drawPath(oct(rad * 0.86f), Color(0xFFD32F2F))
                drawContext.canvas.nativeCanvas.drawText(
                    "STOP", cx, cy + rad * 0.17f,
                    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.WHITE
                        textAlign = android.graphics.Paint.Align.CENTER
                        textSize = rad * 0.5f
                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                    },
                )
            }
        }
    }
}
