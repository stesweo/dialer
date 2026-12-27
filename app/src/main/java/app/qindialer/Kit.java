package app.qindialer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Grouped lists and on/off switches. */
final class Kit {
    private Kit() {}

    private static final int CARD = 0xFF1C1C1E, SELECTED = 0xFF3A3A3C, LINE = 0xFF38383A;

    private static float unit(View v) {
        return v.getResources().getDisplayMetrics().widthPixels / 480f;
    }

    /**
     * Joins neighbouring rows of a column into rounded cards with hairlines between them. Any
     * other view (a heading, say) ends a card. A view tagged "solo" is left as it is.
     */
    static void group(LinearLayout column) {
        List<View> run = new ArrayList<>();
        walk(column, run);
        close(run);
    }

    private static void walk(ViewGroup column, List<View> run) {
        for (int i = 0; i < column.getChildCount(); i++) {
            View v = column.getChildAt(i);
            if (v.getVisibility() == View.GONE) continue;
            boolean row = v.isFocusable() && !"solo".equals(v.getTag())
                    && (v instanceof TextView || v instanceof ViewGroup);
            if (row) {
                run.add(v);
            } else if (v instanceof LinearLayout
                    && ((LinearLayout) v).getOrientation() == LinearLayout.VERTICAL) {
                walk((ViewGroup) v, run);
            } else {
                close(run);
            }
        }
    }

    private static void close(List<View> run) {
        for (int i = 0; i < run.size(); i++) {
            View v = run.get(i);
            boolean first = i == 0, last = i == run.size() - 1;
            float u = unit(v);
            StateListDrawable s = new StateListDrawable();
            s.addState(new int[]{android.R.attr.state_focused}, new Part(first, last, SELECTED, u));
            s.addState(new int[]{android.R.attr.state_pressed}, new Part(first, last, SELECTED, u));
            s.addState(new int[]{}, new Part(first, last, CARD, u));
            if (v instanceof EditText) v.setOnFocusChangeListener(null);
            v.setBackground(s);
            ViewGroup.LayoutParams p = v.getLayoutParams();
            if (p instanceof ViewGroup.MarginLayoutParams) {
                ((ViewGroup.MarginLayoutParams) p).topMargin = first ? Math.round(10 * u) : 0;
                v.setLayoutParams(p);
            }
        }
        run.clear();
    }

    private static final class Part extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean first, last;
        private final int fill;
        private final float u;

        Part(boolean first, boolean last, int fill, float u) {
            this.first = first;
            this.last = last;
            this.fill = fill;
            this.u = u;
        }

        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            float t = first ? 18 * u : 0, d = last ? 18 * u : 0;
            Path p = new Path();
            p.addRoundRect(b.left, b.top, b.right, b.bottom,
                    new float[]{t, t, t, t, d, d, d, d}, Path.Direction.CW);
            paint.setColor(fill);
            c.drawPath(p, paint);
            if (!last) {
                paint.setColor(LINE);
                c.drawRect(b.left + 16 * u, b.bottom - 1, b.right, b.bottom, paint);
            }
        }

        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** White with a black knob when on, grey with a white knob when off. */
    static Drawable switchDrawable(final boolean on) {
        return new Drawable() {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override public void draw(Canvas c) {
                Rect b = getBounds();
                float r = b.height() / 2f;
                paint.setColor(on ? 0xFFFFFFFF : 0xFF48484A);
                c.drawRoundRect(b.left, b.top, b.right, b.bottom, r, r, paint);
                paint.setColor(on ? 0xFF000000 : 0xFFFFFFFF);
                c.drawCircle(on ? b.right - r : b.left + r, b.exactCenterY(), r * 0.82f, paint);
            }

            @Override public void setAlpha(int a) { }
            @Override public void setColorFilter(ColorFilter f) { }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
    }

    /** A switch to put at the end of a row; the row is what gets pressed. */
    static View toggle(Context c, boolean on) {
        View v = new View(c);
        float u = unit(v);
        v.setBackground(switchDrawable(on));
        v.setLayoutParams(new LinearLayout.LayoutParams(Math.round(54 * u), Math.round(32 * u)));
        v.setContentDescription(on ? "On" : "Off");
        return v;
    }
}
