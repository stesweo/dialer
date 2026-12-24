package app.qindialer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/** The initial-letter profile icon: a grey disc with the first letter of the name. */
final class Avatar extends View {
    private static final int[] GREYS = {0xFF8F8F8F, 0xFF5F5F5F, 0xFF757575};

    private final Paint disc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int size;
    private String letter = "#";

    Avatar(Context c, float sizePx) {
        super(c);
        size = Theme.px(sizePx);
        ink.setColor(0xFFFFFFFF);
        ink.setTextAlign(Paint.Align.CENTER);
        ink.setTypeface(Typeface.DEFAULT);
    }

    /** [name] may be null or a bare number: those show "#". */
    void setName(String name) {
        letter = letterFor(name);
        disc.setColor(colorFor(name));
        invalidate();
    }

    static String letterFor(String name) {
        if (name != null) {
            for (int i = 0; i < name.length(); i++) {
                char ch = name.charAt(i);
                if (Character.isLetter(ch)) return String.valueOf(Character.toUpperCase(ch));
            }
        }
        return "#";
    }

    static int colorFor(String name) {
        if (name == null) return GREYS[2];
        return GREYS[(name.trim().toLowerCase().hashCode() & 0x7FFFFFFF) % GREYS.length];
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onDraw(Canvas c) {
        float r = size / 2f;
        c.drawCircle(r, r, r, disc);
        ink.setTextSize(size * 0.66f);
        c.drawText(letter, r, r - (ink.descent() + ink.ascent()) / 2f, ink);
    }
}
