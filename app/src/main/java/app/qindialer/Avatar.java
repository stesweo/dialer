package app.qindialer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/** The initial-letter profile icon: a coloured disc with the first letter of the name. */
final class Avatar extends View {
    private static final int[] COLORS = {
            0xFF7CF5D0, 0xFFF5D67C, 0xFFF59CC8, 0xFF9CB8FF, 0xFFC4A0FF, 0xFFFFB27C, 0xFFB8E36B, 0xFF7CD8F5,
    };

    private final Paint disc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int size;
    private String letter = "#";

    Avatar(Context c, float sizeDp) {
        super(c);
        size = Theme.dp(sizeDp);
        ink.setColor(0xFF03110F);
        ink.setTextAlign(Paint.Align.CENTER);
        ink.setTypeface(Typeface.MONOSPACE);
        ink.setFakeBoldText(true);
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
        if (name == null || letterFor(name).equals("#")) return 0xFF9AA79B;
        return COLORS[(name.trim().toLowerCase().hashCode() & 0x7FFFFFFF) % COLORS.length];
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onDraw(Canvas c) {
        float r = size / 2f;
        c.drawCircle(r, r, r, disc);
        ink.setTextSize(size * 0.52f);
        c.drawText(letter, r, r - (ink.descent() + ink.ascent()) / 2f, ink);
    }
}
