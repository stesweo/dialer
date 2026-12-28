package app.qindialer;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** A panel with continuous ("squircle") corners; the curve eases into the straight edges. */
final class Frame extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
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
        // k is how far the curve runs along each edge, h where its handles sit.
        float k = Math.min(radius * 1.35f, Math.min(r - l, d - t) / 2f);
        float h = k * 0.245f;
        path.rewind();
        path.moveTo(l + k, t);
        path.lineTo(r - k, t);
        path.cubicTo(r - h, t, r, t + h, r, t + k);
        path.lineTo(r, d - k);
        path.cubicTo(r, d - h, r - h, d, r - k, d);
        path.lineTo(l + k, d);
        path.cubicTo(l + h, d, l, d - h, l, d - k);
        path.lineTo(l, t + k);
        path.cubicTo(l, t + h, l + h, t, l + k, t);
        path.close();
        if (fill != 0) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(fill);
            c.drawPath(path, paint);
        }
        if (width > 0) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(width);
            paint.setColor(stroke);
            c.drawPath(path, paint);
        }
    }

    @Override public void setAlpha(int a) { paint.setAlpha(a); }
    @Override public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
