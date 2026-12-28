package app.qindialer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.View;

/** The initial-letter profile icon: a grey circle with the first letter of the name. */
final class Avatar extends View {
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int size;
    private String letter = "#";

    Avatar(Context c, float sizePx) {
        super(c);
        size = Theme.px(sizePx);
        ink.setColor(Theme.text);
        GradientDrawable round = new GradientDrawable();
        round.setShape(GradientDrawable.OVAL);
        round.setColor(Theme.line);      // one step lighter than the cursor, so it never vanishes
        setBackground(round);
        ink.setTextAlign(Paint.Align.CENTER);
        ink.setTypeface(Theme.regular);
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
