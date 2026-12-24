package app.qindialer;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("dialer", Context.MODE_PRIVATE);
    }

    /** 0 = dark (LCD backlight), 1 = light, 2 = follow the system. */
    static int theme(Context c) {
        return sp(c).getInt("theme", 0);
    }

    static void setTheme(Context c, int v) {
        sp(c).edit().putInt("theme", v).apply();
    }

    static boolean missedOnly(Context c) {
        return sp(c).getBoolean("missedOnly", false);
    }

    static void setMissedOnly(Context c, boolean v) {
        sp(c).edit().putBoolean("missedOnly", v).apply();
    }
}
