package life.furrer.nine.core.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View

/** The initial-letter profile icon: a filled pastel circle with the first letter of the name in
 *  black. The colour is derived from the name, so one person always gets the same colour. A name
 *  that doesn't start with a letter or digit (or no name at all) shows "#". Drawn directly, with no
 *  bitmaps, to stay light on a phone that drains easily. */
class AvatarView(context: Context) : View(context) {

    private val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Palette.BLACK
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    private var letter = "#"
    private var dimmed = false

    fun setName(name: String?) {
        letter = letterFor(name)
        circlePaint.color = colorFor(name)
        invalidate()
    }

    /** For an unselected list row: the same circle, a bit quieter. */
    fun setDimmed(dim: Boolean) {
        if (dimmed != dim) {
            dimmed = dim
            circlePaint.alpha = if (dim) 170 else 255
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val size = minOf(width, height).toFloat()
        val cx = width / 2f
        val cy = height / 2f
        circlePaint.alpha = if (dimmed) 170 else 255
        canvas.drawCircle(cx, cy, size / 2f, circlePaint)
        textPaint.textSize = size * 0.55f
        val baseline = cy - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(letter, cx, baseline, textPaint)
    }

    companion object {
        private val COLORS = intArrayOf(
            0xFF89E1A7.toInt(), // green
            0xFF8AB4F8.toInt(), // blue
            0xFFF2C46D.toInt(), // amber
            0xFFC58AF9.toInt(), // violet
            0xFF6FD6D1.toInt(), // teal
            0xFFF28BA8.toInt(), // pink
            0xFFE8A27C.toInt(), // orange
            0xFFB5D96B.toInt(), // lime
        )

        fun letterFor(name: String?): String {
            val first = name?.trim()?.firstOrNull { it.isLetterOrDigit() } ?: return "#"
            return first.uppercaseChar().toString()
        }

        fun colorFor(name: String?): Int {
            val key = name?.trim()?.lowercase().orEmpty()
            if (key.isEmpty()) return Palette.GRAY_DIM
            return COLORS[(key.hashCode() and 0x7FFFFFFF) % COLORS.size]
        }
    }
}

/** A square [AvatarView] of [sizeDp], already set to [name]. */
fun Context.avatar(name: String?, sizeDp: Int, dimmed: Boolean = false): AvatarView =
    AvatarView(this).also {
        it.setName(name)
        it.setDimmed(dimmed)
        it.minimumWidth = dp(sizeDp)
        it.minimumHeight = dp(sizeDp)
    }
