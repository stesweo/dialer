package app.qindialer;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Shader;
import android.view.View;

/** The large card for the first person on a list: a grey poster with their initial. */
final class Hero extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final String name, small;
    private final Bitmap photo;
    private String tags;                // contact labels

    /** With [small] (a line above the name) the name sits bottom left; without it, a centred poster. */
    Hero(Context c, String name, String small, Bitmap photo) {
        super(c);
        this.name = name;
        this.small = small;
        this.photo = photo;
    }

    Hero labels(String s) {
        tags = s;
        return this;
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Theme.px(small == null ? 250 : 180));
    }

    private void fit(String s, float size, float room) {
        paint.setTextSize(size);
        float wide = paint.measureText(s);
        if (wide > room) paint.setTextSize(size * room / wide);
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        float radius = Theme.px(24);
        Path card = new Path();
        card.addRoundRect(0, 0, w, h, radius, radius, Path.Direction.CW);
        c.save();
        c.clipPath(card);
        paint.setShader(new LinearGradient(0, 0, 0, h, 0xFF8E8E93, 0xFF2C2C2E, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        String letter = Avatar.letterFor(name);
        paint.setTypeface(Theme.bold);
        if (photo != null) {
            float scale = Math.max(w / (float) photo.getWidth(), h / (float) photo.getHeight());
            int sw = Math.round(w / scale), sh = Math.round(h / scale);
            int x = (photo.getWidth() - sw) / 2, y = (photo.getHeight() - sh) / 2;
            c.drawBitmap(photo, new Rect(x, y, x + sw, y + sh), new Rect(0, 0, w, h), paint);
            paint.setShader(new LinearGradient(0, h * 0.4f, 0, h, 0, 0xD0000000, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
        }
        paint.setColor(Theme.text);
        if (small == null) {
            paint.setTextAlign(Paint.Align.CENTER);
            int space = name.indexOf(' ');
            String head = space < 0 ? name : name.substring(0, space);
            String tail = space < 0 ? "" : name.substring(space + 1);
            if (photo == null) {
                paint.setAlpha(210);
                paint.setTextSize(h * 0.66f);
                c.drawText(letter, w / 2f, h * 0.83f, paint);
                paint.setAlpha(255);
                fit(head, Theme.px(54), w - Theme.px(32));
                c.drawText(head, w / 2f, Theme.px(62), paint);
                fit(tail, Theme.px(23), w - Theme.px(32));
                c.drawText(tail, w / 2f, h - Theme.px(tags == null ? 14 : 32), paint);
            } else {
                fit(name, Theme.px(34), w - Theme.px(32));
                c.drawText(name, w / 2f, h - Theme.px(tags == null ? 18 : 34), paint);
            }
            if (tags != null) {
                paint.setTypeface(Theme.regular);
                fit(tags, Theme.px(15), w - Theme.px(32));
                c.drawText(tags, w / 2f, h - Theme.px(11), paint);
            }
        } else {
            if (photo == null) {
                paint.setAlpha(60);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(h * 1.3f);
                c.drawText(letter, w * 0.76f, h * 0.98f, paint);
                paint.setAlpha(255);
            }
            paint.setTextAlign(Paint.Align.LEFT);
            float x = Theme.px(22), room = w * 0.72f;
            int space = name.indexOf(' ');
            float y = h - Theme.px(22);
            if (space > 0) {
                String tail = name.substring(space + 1);
                fit(tail, Theme.px(42), room);
                c.drawText(tail, x, y, paint);
                y -= Theme.px(46);
            }
            String head = space < 0 ? name : name.substring(0, space);
            fit(head, Theme.px(42), room);
            c.drawText(head, x, y, paint);
            fit(small, Theme.px(18), room);
            if (small.startsWith("Spam")) paint.setColor(0xFFFF453A);
            c.drawText(small, x, y - Theme.px(46), paint);
            paint.setColor(Theme.text);
            if (tags != null) {
                paint.setTypeface(Theme.regular);
                fit(tags, Theme.px(15), room);
                c.drawText(tags, x, Theme.px(26), paint);
            }
        }
        c.restore();
    }
}
