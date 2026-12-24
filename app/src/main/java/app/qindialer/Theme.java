package app.qindialer;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;

/**
 * The Calendar's two LCD palettes (teal "backlight" and grey-green), plus the two colours a phone
 * needs: green for calling and answering, red for hanging up and rejecting.
 */
final class Theme {
    private Theme() {}

    static int surface, card, cardHi, text, dim, onAccent, error;
    /** Call / answer, and hang up / reject. */
    static int call, hang;
    static boolean dark;
    private static float density = 2f;

    static void init(Context c) {
        density = c.getResources().getDisplayMetrics().density;
        int mode = Prefs.theme(c);
        boolean night = (c.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        dark = mode == 0 || (mode == 2 && night);
        surface = dark ? 0xFF03110F : 0xFFAEBB97;
        card = dark ? 0xFF08201C : 0xFFC2CEAB;
        cardHi = dark ? 0xFF0F332C : 0xFFD0DBBB;
        text = dark ? 0xFF7CF5D0 : 0xFF1B2416;
        dim = dark ? 0xFF4FAF99 : 0xFF3F4A34;
        onAccent = dark ? 0xFF03110F : 0xFFE6EDD6;
        error = dark ? 0xFFFF9C85 : 0xFF8C1D12;
        call = dark ? 0xFF72FF6A : 0xFF1B6B22;
        hang = dark ? 0xFFFF6359 : 0xFF9B1A10;
    }

    /** The faint "unlit" shade of an LCD element. */
    static int ghost(int color) {
        return (color & 0x00FFFFFF) | 0x1C000000;
    }

    static int dp(float v) {
        return Math.round(v * density);
    }

    static GradientDrawable shape(int fill, int stroke, float strokeDp, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) g.setStroke(dp(strokeDp), stroke);
        return g;
    }
}
