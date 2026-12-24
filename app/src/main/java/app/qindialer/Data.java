package app.qindialer;

import android.Manifest;
import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CallLog;
import android.provider.ContactsContract;
import android.telephony.PhoneNumberUtils;
import android.text.format.DateFormat;
import android.text.format.DateUtils;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/** Contacts and call history, read straight from the system providers. */
final class Data {
    private Data() {}

    static final class Contact {
        long id;
        String name;
        final ArrayList<String> numbers = new ArrayList<>();
        String t9 = "";          // name as keypad digits, words separated by spaces
        String t9Flat = "";      // the same without the spaces
    }

    static final class Rec {
        String number, name;
        int type;
        long date;
    }

    private static volatile List<Contact> contacts = new ArrayList<>();
    private static volatile HashMap<String, String> nameByKey = new HashMap<>();

    static boolean has(Context c, String perm) {
        return c.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
    }

    static List<Contact> contacts() {
        return contacts;
    }

    /** Reads every contact with a phone number. Call off the main thread. */
    static void loadContacts(Context c) {
        if (!has(c, Manifest.permission.READ_CONTACTS)) return;
        LinkedHashMap<Long, Contact> map = new LinkedHashMap<>();
        HashMap<String, String> names = new HashMap<>();
        Cursor q = null;
        try {
            q = c.getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    new String[]{ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                            ContactsContract.CommonDataKinds.Phone.NUMBER},
                    null, null, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " COLLATE NOCASE ASC");
            if (q != null) {
                while (q.moveToNext()) {
                    long id = q.getLong(0);
                    String name = q.getString(1);
                    String number = q.getString(2);
                    if (number == null || number.trim().isEmpty()) continue;
                    if (name == null || name.trim().isEmpty()) name = number;
                    Contact k = map.get(id);
                    if (k == null) {
                        k = new Contact();
                        k.id = id;
                        k.name = name;
                        k.t9 = t9(name);
                        k.t9Flat = k.t9.replace(" ", "");
                        map.put(id, k);
                    }
                    String key = key(number);
                    boolean dup = false;
                    for (String n : k.numbers) if (key(n).equals(key)) dup = true;
                    if (!dup) k.numbers.add(number.trim());
                    if (!names.containsKey(key)) names.put(key, k.name);
                }
            }
        } catch (RuntimeException ignored) {
        } finally {
            if (q != null) q.close();
        }
        nameByKey = names;
        contacts = new ArrayList<>(map.values());
    }

    /** Last nine digits: enough to match "+91 98765 43210" with "098765 43210". */
    static String key(String number) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < number.length(); i++) {
            char ch = number.charAt(i);
            if (ch >= '0' && ch <= '9') b.append(ch);
        }
        return b.length() > 9 ? b.substring(b.length() - 9) : b.toString();
    }

    static String digits(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') b.append(ch);
        }
        return b.toString();
    }

    /** The saved name for [number], or null. */
    static String nameFor(Context c, String number) {
        if (number == null || number.isEmpty()) return null;
        String hit = nameByKey.get(key(number));
        if (hit != null) return hit;
        if (!has(c, Manifest.permission.READ_CONTACTS)) return null;
        Cursor q = null;
        try {
            Uri u = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number));
            q = c.getContentResolver().query(u, new String[]{ContactsContract.PhoneLookup.DISPLAY_NAME}, null, null, null);
            if (q != null && q.moveToFirst()) return q.getString(0);
        } catch (RuntimeException ignored) {
        } finally {
            if (q != null) q.close();
        }
        return null;
    }

    private static char t9Digit(char ch) {
        switch (Character.toLowerCase(ch)) {
            case 'a': case 'b': case 'c': return '2';
            case 'd': case 'e': case 'f': return '3';
            case 'g': case 'h': case 'i': return '4';
            case 'j': case 'k': case 'l': return '5';
            case 'm': case 'n': case 'o': return '6';
            case 'p': case 'q': case 'r': case 's': return '7';
            case 't': case 'u': case 'v': return '8';
            case 'w': case 'x': case 'y': case 'z': return '9';
            default: return 0;
        }
    }

    static String t9(String name) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char ch = name.charAt(i);
            char d = t9Digit(ch);
            if (d != 0) b.append(d);
            else if (Character.isDigit(ch)) b.append(ch);
            else if (b.length() > 0 && b.charAt(b.length() - 1) != ' ') b.append(' ');
        }
        return b.toString().trim();
    }

    /** One match, with the number that matched when it matched by number. */
    static final class Hit {
        Contact contact;
        String number;      // the number to show
        boolean byNumber;
    }

    /** Contacts whose name (as keypad letters) or number matches the typed digits. */
    static List<Hit> search(String typed, int limit) {
        ArrayList<Hit> out = new ArrayList<>();
        String q = typed.startsWith("+") ? typed.substring(1) : typed;
        boolean plain = !q.isEmpty() && q.matches("[0-9]+");
        List<Contact> all = contacts;
        if (q.isEmpty()) {
            for (Contact k : all) {
                Hit h = new Hit();
                h.contact = k;
                h.number = k.numbers.isEmpty() ? "" : k.numbers.get(0);
                out.add(h);
                if (out.size() >= limit) break;
            }
            return out;
        }
        if (!plain) return out;
        ArrayList<Hit> byNumber = new ArrayList<>();
        for (Contact k : all) {
            boolean nameHit = k.t9Flat.startsWith(q);
            if (!nameHit) {
                for (String w : k.t9.split(" ")) if (w.startsWith(q)) { nameHit = true; break; }
            }
            if (nameHit) {
                Hit h = new Hit();
                h.contact = k;
                h.number = k.numbers.get(0);
                out.add(h);
            } else {
                for (String n : k.numbers) {
                    if (digits(n).contains(q)) {
                        Hit h = new Hit();
                        h.contact = k;
                        h.number = n;
                        h.byNumber = true;
                        byNumber.add(h);
                        break;
                    }
                }
            }
            if (out.size() >= limit) break;
        }
        for (Hit h : byNumber) {
            if (out.size() >= limit) break;
            out.add(h);
        }
        return out;
    }

    /** Newest first. Call off the main thread. */
    static List<Rec> callLog(Context c, int limit, boolean missedOnly) {
        ArrayList<Rec> out = new ArrayList<>();
        if (!has(c, Manifest.permission.READ_CALL_LOG)) return out;
        Bundle args = new Bundle();
        args.putInt(ContentResolver.QUERY_ARG_LIMIT, limit);
        args.putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, new String[]{CallLog.Calls.DATE});
        args.putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING);
        if (missedOnly) {
            args.putString(ContentResolver.QUERY_ARG_SQL_SELECTION, CallLog.Calls.TYPE + "=?");
            args.putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                    new String[]{String.valueOf(CallLog.Calls.MISSED_TYPE)});
        }
        Cursor q = null;
        try {
            q = c.getContentResolver().query(CallLog.Calls.CONTENT_URI,
                    new String[]{CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME, CallLog.Calls.TYPE, CallLog.Calls.DATE},
                    args, null);
            if (q != null) {
                while (q.moveToNext()) {
                    Rec r = new Rec();
                    r.number = q.getString(0);
                    r.name = q.getString(1);
                    r.type = q.getInt(2);
                    r.date = q.getLong(3);
                    if (r.name == null || r.name.isEmpty()) r.name = nameFor(c, r.number);
                    out.add(r);
                }
            }
        } catch (RuntimeException ignored) {
        } finally {
            if (q != null) q.close();
        }
        return out;
    }

    static String pretty(String number) {
        if (number == null || number.isEmpty()) return "Unknown";
        try {
            String f = PhoneNumberUtils.formatNumber(number, Locale.getDefault().getCountry());
            return f != null ? f : number;
        } catch (RuntimeException e) {
            return number;
        }
    }

    static String when(Context c, long millis) {
        Date d = new Date(millis);
        if (DateUtils.isToday(millis)) return DateFormat.getTimeFormat(c).format(d);
        if (System.currentTimeMillis() - millis < 6 * DateUtils.DAY_IN_MILLIS) {
            return android.text.format.DateFormat.format("EEE", d) + " " + DateFormat.getTimeFormat(c).format(d);
        }
        return DateFormat.format("d MMM", d).toString();
    }
}
