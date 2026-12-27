package app.qindialer;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.Window;
import android.widget.TextView;

/** Monochrome on black: white text and symbols, grey cards and selections. */
final class Theme {
    private Theme() {}

    /** The grey laid over whatever is selected. */
    static final int veil = 0x40909098;
    static final int card = 0xFF1C1C1E;

    static final int surface = 0xFF000000;
    static final int cardHi = 0xFF3A3A3C;
    static final int text = 0xFFFFFFFF;
    static final int dim = 0xFF98989F;
    static final int line = 0xFF38383A;
    static final int onAccent = 0xFF000000;
    /** Answer and reject on the incoming-call screen. */
    static final int green = 0xFF30D158;
    static final int red = 0xFFFF453A;
    /** Call / answer, and hang up / reject. */
    static final int call = 0xFFFFFFFF;
    static final int hang = 0xFFFF453A;
    /** Inter (SIL Open Font License, see OFL.txt in assets). */
    static Typeface regular = Typeface.MONOSPACE, bold = Typeface.DEFAULT_BOLD;
    private static boolean fontsLoaded;
    private static float density = 2f, unit = 1f, fontScale = 1f;

    static void init(Context c) {
        android.util.DisplayMetrics m = c.getResources().getDisplayMetrics();
        density = m.density;
        unit = Math.min(m.widthPixels, m.heightPixels) / 480f;
        fontScale = c.getResources().getConfiguration().fontScale;
        if (!fontsLoaded) {
            regular = font(c, 400);
            bold = font(c, 700);
            fontsLoaded = true;
        }
    }

    private static Typeface font(Context c, int weight) {
        return Typeface.createFromAsset(c.getApplicationContext().getAssets(),
                weight > 500 ? "Inter-SemiBold.ttf" : "Inter-Regular.ttf");
    }

    /** Matches the system bars to the background. */
    static void bars(Window w) {
        w.getDecorView().setBackgroundColor(surface);
        w.setStatusBarColor(surface);
        w.setNavigationBarColor(surface);
    }

    /** A length in pixels of the 480px-wide reference screen. */
    static int px(float v) {
        return Math.round(v * unit);
    }

    /** The same for text, which also follows the system font size. */
    static float textPx(float v) {
        return v * unit * fontScale;
    }

    static int dp(float v) {
        return Math.round(v * density);
    }

    /** A rounded card. A stroke of [text] means "selected" and shows as grey; [line] as a plain card. */
    static Drawable shape(int fill, int stroke, float strokeDp, float cutDp) {
        float radius = dp(Math.min(cutDp * 2.5f, 15f));
        if (stroke == text) {
            if (fill == text) return new Frame(text, 0, 0, radius);
            return new Frame(fill == 0 ? veil : cardHi, 0, 0, radius);
        }
        if (fill == 0 && stroke != line) return new Frame(0, stroke, dp(strokeDp), radius);
        return new Frame(fill == surface && stroke == line ? card : fill, 0, 0, radius);
    }

    /** Text is flat in this look. */
    static void glow(TextView t, int color) {
        t.setShadowLayer(0, 0, 0, 0);
    }
}
