package app.qindialer;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** One row of a grouped list: rounded only at the ends of its group, a hairline between rows. */
final class Group extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean first, last;
    private final int fill;
    private final float radius, inset;

    /** [fill] 0 draws only the hairline; [inset] is where the hairline starts. */
    Group(boolean first, boolean last, int fill, float radius, float inset) {
        this.first = first;
        this.last = last;
        this.fill = fill;
        this.radius = radius;
        this.inset = inset;
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        if (fill != 0) {
            float t = first ? radius : 0, d = last ? radius : 0;
            Path p = new Path();
            p.addRoundRect(b.left, b.top, b.right, b.bottom,
                    new float[]{t, t, t, t, d, d, d, d}, Path.Direction.CW);
            paint.setColor(fill);
            c.drawPath(p, paint);
        }
        if (!last) {
            paint.setColor(0xFF38383A);
            c.drawRect(b.left + inset, b.bottom - 1, b.right, b.bottom, paint);
        }
    }

    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
