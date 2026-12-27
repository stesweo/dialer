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
            VIB_45 = "vib45", HIDE_HINT = "hideHint";

    /** Every switch is off until turned on, except the dialpad tones. */
    static boolean on(Context c, String key) {
        return sp(c).getBoolean(key, key.equals(TONES) || key.equals(HIDE_HINT));
    }

    static void toggle(Context c, String key) {
        sp(c).edit().putBoolean(key, !on(c, key)).apply();
    }

    /** "" follows the phone's default SIM, "ask" asks each time, else a PhoneAccountHandle id. */
    static String sim(Context c) {
        return sp(c).getString("sim", "");
    }

    static void setSim(Context c, String v) {
        sp(c).edit().putString("sim", v).apply();
    }

    private static final String[] REPLIES = {"Can't talk right now. What's up?", "I'll call you right back.",
            "I'll call you later.", "Can't talk right now. Call me later?"};

    /** The quick responses offered for rejecting a call by SMS. */
    static String[] replies(Context c) {
        String[] out = new String[REPLIES.length];
        for (int i = 0; i < out.length; i++) out[i] = sp(c).getString("reply" + i, REPLIES[i]);
        return out;
    }

    static void setReply(Context c, int i, String v) {
        if (v.isEmpty()) sp(c).edit().remove("reply" + i).apply();
        else sp(c).edit().putString("reply" + i, v).apply();
    }

    static boolean missedOnly(Context c) {
        return sp(c).getBoolean("missedOnly", false);
    }

    static void setMissedOnly(Context c, boolean v) {
        sp(c).edit().putBoolean("missedOnly", v).apply();
    }
}
