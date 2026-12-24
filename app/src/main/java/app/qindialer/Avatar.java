package app.qindialer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/** The initial-letter profile icon: a framed square with the first letter of the name. */
final class Avatar extends View {
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int size;
    private String letter = "#";

    Avatar(Context c, float sizePx) {
        super(c);
        size = Theme.px(sizePx);
        ink.setColor(Theme.text);
        ink.setShadowLayer(Theme.dp(3), 0, 0, 0x806EFAE1);
        setBackground(Theme.shape(Theme.cardHi, Theme.line, 1, 6));
        ink.setTextAlign(Paint.Align.CENTER);
        ink.setTypeface(Typeface.MONOSPACE);
        ink.setFakeBoldText(true);
    }

    /** [name] may be null or a bare number: those show "#". */
    void setName(String name) {
        letter = letterFor(name);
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

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onDraw(Canvas c) {
        float r = size / 2f;
        ink.setTextSize(size * 0.54f);
        c.drawText(letter, r, r - (ink.descent() + ink.ascent()) / 2f, ink);
    }
}
