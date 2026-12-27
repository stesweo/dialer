package app.qindialer;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;

import java.util.HashSet;
import java.util.Set;

/**
 * Which numbers get the red SPAM label: those the user reported, and unsaved numbers in India's
 * 140 telemarketing series. Only a label; the call rings as usual. Reports stay on the phone.
 */
final class Spam {
    private Spam() {}

    private static final String REPORTED = "reported", CLEARED = "cleared";

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("spam", Context.MODE_PRIVATE);
    }

    static boolean is(Context c, String number) {
        if (number == null) return false;
        String key = Data.key(number);
        if (key.isEmpty()) return false;
        if (sp(c).getStringSet(REPORTED, new HashSet<String>()).contains(key)) return true;
        if (sp(c).getStringSet(CLEARED, new HashSet<String>()).contains(key)) return false;
        return telemarketing(number) && Data.nameFor(c, number) == null;
    }

    /** A ten-digit 140 number, with or without +91 or a leading 0. */
    private static boolean telemarketing(String number) {
        String d = Data.digits(number);
        if (number.trim().startsWith("+")) {
            if (!d.startsWith("91")) return false;
            d = d.substring(2);
        } else if (d.length() == 12 && d.startsWith("91")) {
            d = d.substring(2);
        } else if (d.length() == 11 && d.startsWith("0")) {
            d = d.substring(1);
        }
        return d.length() == 10 && d.startsWith("140");
    }

    /** Reports the number as spam, or takes that back (which also overrides the 140 rule). */
    static void set(Context c, String number, boolean spam) {
        String key = Data.key(number);
        if (key.isEmpty()) return;
        Set<String> reported = new HashSet<>(sp(c).getStringSet(REPORTED, new HashSet<String>()));
        Set<String> cleared = new HashSet<>(sp(c).getStringSet(CLEARED, new HashSet<String>()));
        (spam ? reported : cleared).add(key);
        (spam ? cleared : reported).remove(key);
        sp(c).edit().putStringSet(REPORTED, reported).putStringSet(CLEARED, cleared).apply();
    }

    /** [rest] with a red "SPAM" in front. */
    static CharSequence tag(CharSequence rest) {
        SpannableStringBuilder b = new SpannableStringBuilder("SPAM  ");
        b.setSpan(new ForegroundColorSpan(Theme.red), 0, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return b.append(rest);
    }
}
