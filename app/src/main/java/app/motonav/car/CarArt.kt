package app.motonav.car

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import app.motonav.routing.Turn
import kotlin.math.cos
import kotlin.math.sin

/** Βέλη για την οθόνη του αυτοκινήτου: ταμπέλα στροφής, λωρίδες, ειδοποιήσεις. */
object CarArt {
    /** Απλό λευκό βέλος για την ταμπέλα του αυτοκινήτου. */
    fun arrow(turn: Turn, exit: Int, color: Int = android.graphics.Color.WHITE): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = 14f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val cx = size / 2f
        if (turn == Turn.ARRIVE) {
            p.style = Paint.Style.FILL
            cv.drawCircle(cx, cx, 30f, p)
            return bmp
        }
        if (turn == Turn.ROUNDABOUT || turn == Turn.ROUNDABOUT_LEFT) {
            cv.drawCircle(cx, cx - 6, 26f, p)
            cv.drawLine(cx, size - 10f, cx, cx + 20, p)
            if (exit > 0) {
                p.style = Paint.Style.FILL
                p.strokeWidth = 0f
                p.textSize = 34f
                p.textAlign = Paint.Align.CENTER
                cv.drawText(exit.toString(), cx, cx + 6, p)
            }
            return bmp
        }
        val deg = when (turn) {
            Turn.LEFT -> -90.0; Turn.SLIGHT_LEFT -> -45.0; Turn.SHARP_LEFT -> -135.0
            Turn.RIGHT -> 90.0; Turn.SLIGHT_RIGHT -> 45.0; Turn.SHARP_RIGHT -> 135.0
            Turn.KEEP_LEFT -> -20.0; Turn.KEEP_RIGHT -> 20.0
            Turn.EXIT_LEFT -> -35.0; Turn.EXIT_RIGHT -> 35.0
            Turn.UTURN -> 180.0
            else -> 0.0
        }
        val midY = 66f
        val path = Path().apply { moveTo(cx, size - 10f); lineTo(cx, midY) }
        val rad = Math.toRadians(deg)
        val len = if (turn == Turn.UTURN) 0f else 46f
        val ex = cx + (sin(rad) * len).toFloat()
        val ey = midY - (cos(rad) * len).toFloat()
        if (turn == Turn.UTURN) {
            path.quadTo(cx, 18f, cx - 36, 30f)
            path.lineTo(cx - 36, 70f)
            cv.drawPath(path, p)
            drawHead(cv, p, cx - 36, 78f, 180.0)
        } else {
            path.lineTo(ex, ey)
            cv.drawPath(path, p)
            drawHead(cv, p, ex, ey, deg)
        }
        return bmp
    }

    private fun drawHead(cv: Canvas, p: Paint, x: Float, y: Float, deg: Double) {
        val rad = Math.toRadians(deg)
        val back = 26f
        for (side in listOf(-1, 1)) {
            val a = rad + side * Math.toRadians(145.0)
            cv.drawLine(x, y, x + (sin(a) * back).toFloat(), y - (cos(a) * back).toFloat(), p)
        }
    }

    /** Οι λωρίδες σε μία εικόνα: η σωστή λευκή, οι άλλες γκρι. */
    fun lanes(lanes: List<app.motonav.routing.Lane>): Bitmap {
        val cell = 96
        val bmp = Bitmap.createBitmap(cell * lanes.size.coerceAtLeast(1), cell, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        lanes.forEachIndexed { i, lane ->
            val on = lane.follow != null
            val a = arrow(laneTurn(lane.follow ?: lane.directions.firstOrNull()), 0, if (on) android.graphics.Color.WHITE else android.graphics.Color.argb(110, 255, 255, 255))
            cv.drawBitmap(a, null, android.graphics.Rect(i * cell + 8, 8, (i + 1) * cell - 8, cell - 8), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        return bmp
    }

    fun laneTurn(direction: String?): Turn = when (direction) {
        "SLIGHT_RIGHT" -> Turn.SLIGHT_RIGHT
        "RIGHT" -> Turn.RIGHT
        "SHARP_RIGHT" -> Turn.SHARP_RIGHT
        "SLIGHT_LEFT" -> Turn.SLIGHT_LEFT
        "LEFT" -> Turn.LEFT
        "SHARP_LEFT" -> Turn.SHARP_LEFT
        "RIGHT_U_TURN", "LEFT_U_TURN" -> Turn.UTURN
        else -> Turn.STRAIGHT
    }
}
