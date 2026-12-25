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

    static final int surface = 0xFF000000;
    static final int cardHi = 0xFF0A2E29;
    static final int text = 0xFF6EFAE1;
    static final int dim = 0xFF43B8A6;
    static final int line = 0xFF1B6E62;
    static final int onAccent = 0xFF000000;
    /** Answer and reject on the incoming-call screen. */
    static final int green = 0xFF5CFF6A;
    static final int red = 0xFFFF4D4D;
    /** Call / answer, and hang up / reject. */
    static final int call = 0xFF6EFAE1;
    static final int hang = 0xFFFF8A70;
    /** Cascadia Mono, bundled in assets (SIL Open Font License, see OFL.txt beside it). */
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
        return new Typeface.Builder(c.getApplicationContext().getAssets(), "CascadiaMono.ttf")
                .setFontVariationSettings("'wght' " + weight)
                .setWeight(weight)
                .setFallback("monospace")
                .build();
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

    /** A cut-corner panel. */
    static Drawable shape(int fill, int stroke, float strokeDp, float cutDp) {
        return new Frame(fill, stroke, dp(strokeDp), dp(Math.min(cutDp * 2f, 14f)));
    }

    /** The faint glow of lit text. */
    static void glow(TextView t, int color) {
        t.setShadowLayer(dp(3), 0, 0, (color & 0x00FFFFFF) | 0x80000000);
    }
}
