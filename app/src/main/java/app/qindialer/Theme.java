package app.qindialer;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.Window;
import android.widget.TextView;

/**
 * The Calendar app's look: a teal terminal on pitch black. Sizes are given in pixels of a
 * 480px-wide screen (the Qin F21 Pro) and scaled.
 */
final class Theme {
    private Theme() {}

    static final int CARD = 0xFF000000;
    /** The one faint grey at rest: search and text fields, symbol tiles. */
    static final int FIELD = 0xFF141416;

    static final int surface = 0xFF000000;
    static final int cardHi = 0xFF2C2C2E;
    static final int text = 0xFFC7C7CC;
    static final int dim = 0xFF7C7C80;
    /** Row numbers and values on the call screen. */
    static final int faint = 0xFF48484A;
    /** The option under the cursor on the call screen; short of pure white. */
    static final int bright = 0xFFE5E5EA;
    static final int line = 0xFF3A3A3C;
    static final int onAccent = 0xFF000000;
    /** Answer and reject on the incoming-call screen. */
    static final int green = 0xFFC7C7CC;
    static final int red = 0xFFD9625B;
    /** Call / answer, and hang up / reject. */
    static final int call = 0xFFC7C7CC;
    static final int hang = 0xFFD9625B;
    /** SF Pro Display. */
    static Typeface regular = Typeface.MONOSPACE, bold = Typeface.DEFAULT_BOLD;
    private static boolean fontsLoaded;
    private static float density = 2f, unit = 1f, fontScale = 1f;

    static void init(Context c) {
        android.util.DisplayMetrics m = c.getResources().getDisplayMetrics();
        density = m.density;
        unit = Math.min(m.widthPixels, m.heightPixels) / 480f;
        fontScale = c.getResources().getConfiguration().fontScale;
        if (!fontsLoaded) {
            regular = font(c, "sf_medium.otf");
            bold = font(c, "sf_bold.otf");
            fontsLoaded = true;
        }
    }

    private static Typeface font(Context c, String file) {
        return Typeface.createFromAsset(c.getApplicationContext().getAssets(), file);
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

    static Drawable card() {
        return new Frame(CARD, 0, 0, dp(14));
    }

    /**
     * A rounded panel. Layers of grey do the work of borders: an idle frame ([line]) becomes a
     * card, a cursor frame ([text]) becomes a lighter fill. Other outlines are kept.
     */
    static Drawable shape(int fill, int stroke, float strokeDp, float cutDp) {
        if (stroke == line) {
            if (fill == surface) fill = CARD;
            strokeDp = 0;
        } else if (stroke == text) {
            if (fill == 0) fill = 0x1CFFFFFF;       // drawn over content, so see-through
            else if (fill == surface) fill = cardHi;
            strokeDp = 0;
        }
        float radius = cutDp >= 7 ? 11 : cutDp >= 4 ? 8 : 6;
        return new Frame(fill, stroke, dp(strokeDp), dp(radius));
    }

}
