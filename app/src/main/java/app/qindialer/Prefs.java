package app.qindialer;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("dialer", Context.MODE_PRIVATE);
    }

    static final String SORT_LAST = "sortLast", NAME_LAST = "nameLast", TONES = "tones", LONG_TONES = "longTones",
            DND = "dnd", VIB_ANSWERED = "vibAnswered", VIB_WAITING = "vibWaiting", VIB_HANGUP = "vibHangup",
            VIB_45 = "vib45";

    /** Every switch is off until turned on, except the dialpad tones. */
    static boolean on(Context c, String key) {
        return sp(c).getBoolean(key, key.equals(TONES));
    }

    static void toggle(Context c, String key) {
        sp(c).edit().putBoolean(key, !on(c, key)).apply();
    }

    static boolean missedOnly(Context c) {
        return sp(c).getBoolean("missedOnly", false);
    }

    static void setMissedOnly(Context c, boolean v) {
        sp(c).edit().putBoolean("missedOnly", v).apply();
    }
}
