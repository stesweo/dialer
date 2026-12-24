package app.qindialer;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.Window;

/**
 * A flat black (or white) phone look: grey surfaces, white text, green for calling and red for
 * hanging up. Sizes are given in pixels of a 480px-wide screen (the Qin F21 Pro) and scaled.
 */
final class Theme {
    private Theme() {}

    static int surface, bar, pill, card, text, dim, onAccent;
    /** Call / answer, and hang up / reject. */
    static int call, hang;
    static boolean dark;
    private static float density = 2f, unit = 1f, fontScale = 1f;

    static void init(Context c) {
        android.util.DisplayMetrics m = c.getResources().getDisplayMetrics();
        density = m.density;
        unit = Math.min(m.widthPixels, m.heightPixels) / 480f;
        fontScale = c.getResources().getConfiguration().fontScale;
        int mode = Prefs.theme(c);
        boolean night = (c.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        dark = mode == 0 || (mode == 2 && night);
        surface = dark ? 0xFF000000 : 0xFFFFFFFF;
        bar = dark ? 0xFF1C1C1C : 0xFFF1F3F4;
        pill = dark ? 0xFF474747 : 0xFFD6E2F5;
        card = dark ? 0xFF282828 : 0xFFEBEDF0;
        text = dark ? 0xFFE8E8E8 : 0xFF1F1F1F;
        dim = dark ? 0xFFA0A0A0 : 0xFF5F6368;
        onAccent = dark ? 0xFF000000 : 0xFFFFFFFF;
        call = dark ? 0xFF34A853 : 0xFF188038;
        hang = dark ? 0xFFE25B50 : 0xFFB3261E;
    }

    /** Matches the system bars to the background. */
    @SuppressWarnings("deprecation")
    static void bars(Window w) {
        w.getDecorView().setBackgroundColor(surface);
        w.setStatusBarColor(surface);
        w.setNavigationBarColor(surface);
        w.getDecorView().setSystemUiVisibility(dark ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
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

    static GradientDrawable shape(int fill, int stroke, float strokeDp, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) g.setStroke(dp(strokeDp), stroke);
        return g;
    }
}
