package app.qindialer;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** Terminal panel: a thin frame with the top-left and bottom-right corners cut off. */
final class Frame extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final int fill, stroke;
    private final float width, cut;

    Frame(int fill, int stroke, float width, float cut) {
        this.fill = fill;
        this.stroke = stroke;
        this.width = width;
        this.cut = cut;
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        float i = width / 2f, l = b.left + i, t = b.top + i, r = b.right - i, d = b.bottom - i;
        float k = Math.min(cut, Math.min(r - l, d - t) / 3f);
        path.rewind();
        path.moveTo(l + k, t);
        path.lineTo(r, t);
        path.lineTo(r, d - k);
        path.lineTo(r - k, d);
        path.lineTo(l, d);
        path.lineTo(l, t + k);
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
