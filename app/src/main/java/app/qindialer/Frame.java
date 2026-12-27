package app.qindialer;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** A rounded card, with an outline only where one is asked for. */
final class Frame extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int fill, stroke;
    private final float width, radius;

    Frame(int fill, int stroke, float width, float radius) {
        this.fill = fill;
        this.stroke = stroke;
        this.width = width;
        this.radius = radius;
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        float i = width / 2f, l = b.left + i, t = b.top + i, r = b.right - i, d = b.bottom - i;
        float k = Math.min(radius, Math.min(r - l, d - t) / 2f);
        if (fill != 0) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(fill);
            c.drawRoundRect(l, t, r, d, k, k, paint);
        }
        if (width > 0 && stroke != 0) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(width);
            paint.setColor(stroke);
            c.drawRoundRect(l, t, r, d, k, k, paint);
        }
    }

    @Override public void setAlpha(int a) { paint.setAlpha(a); }
    @Override public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
