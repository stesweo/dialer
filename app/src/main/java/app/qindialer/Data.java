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

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/** Contacts and call history, read straight from the system providers. */
final class Data {
    private Data() {}

    static final class Contact {
        long id;
        String name, tags;
        boolean starred;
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
    private static volatile HashMap<String, String> labelByKey = new HashMap<>();

    private static volatile HashMap<String, String> tagsByKey = new HashMap<>();

    /** The labels given to each contact, as "College, Family", by contact id. */
    static java.util.Map<Long, String> labels(Context c) {
        java.util.Map<Long, String> out = new java.util.HashMap<>();
        java.util.Map<Long, String> titles = new java.util.HashMap<>();
        try (Cursor q = c.getContentResolver().query(ContactsContract.Groups.CONTENT_URI,
                new String[]{"_id", "title"}, "deleted=0 AND auto_add=0 AND favorites=0", null, null)) {
            while (q != null && q.moveToNext()) {
                String t = q.getString(1);
                if (t != null && !t.equals("My Contacts") && !t.startsWith("Starred in")) titles.put(q.getLong(0), t);
            }
        }
        if (titles.isEmpty()) return out;
        try (Cursor q = c.getContentResolver().query(ContactsContract.Data.CONTENT_URI,
                new String[]{"contact_id", "data1"}, "mimetype=?",
                new String[]{ContactsContract.CommonDataKinds.GroupMembership.CONTENT_ITEM_TYPE}, null)) {
            while (q != null && q.moveToNext()) {
                String t = titles.get(q.getLong(1));
                if (t == null) continue;
                String had = out.get(q.getLong(0));
                if (had == null) out.put(q.getLong(0), t);
                else if (!(", " + had + ", ").contains(", " + t + ", ")) out.put(q.getLong(0), had + ", " + t);
            }
        }
        return out;
    }

    /** The labels of whoever [number] belongs to, or null. */
    static String tagsFor(Context c, String number) {
        if (number == null || number.isEmpty()) return null;
        String hit = tagsByKey.get(key(number));
        if (hit != null || !contacts.isEmpty() || !has(c, Manifest.permission.READ_CONTACTS)) return hit;
        // A call can arrive before the list has been read.
        try (Cursor q = c.getContentResolver().query(Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)),
                new String[]{ContactsContract.PhoneLookup.CONTACT_ID}, null, null, null)) {
            if (q != null && q.moveToFirst()) return labels(c).get(q.getLong(0));
        } catch (RuntimeException ignored) {
        }
        return null;
    }

    /** "Mobile", "Home" and so on for a saved number, or null. */
    static String labelFor(String number) {
        return number == null ? null : labelByKey.get(key(number));
    }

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
        HashMap<String, String> labels = new HashMap<>();
        HashMap<String, String> tagged = new HashMap<>();
        Cursor q = null;
        try {
            java.util.Map<Long, String> byContact = labels(c);
            q = c.getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    new String[]{ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                            ContactsContract.CommonDataKinds.Phone.NUMBER,
                            ContactsContract.CommonDataKinds.Phone.STARRED,
                            ContactsContract.CommonDataKinds.Phone.TYPE,
                            ContactsContract.CommonDataKinds.Phone.LABEL,
                            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_ALTERNATIVE,
                            ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY},
                    null, null, (Prefs.on(c, Prefs.SORT_LAST) ? ContactsContract.CommonDataKinds.Phone.SORT_KEY_ALTERNATIVE
                            : ContactsContract.CommonDataKinds.Phone.SORT_KEY_PRIMARY) + " COLLATE LOCALIZED ASC");
            if (q != null) {
                while (q.moveToNext()) {
                    long id = q.getLong(0);
                    String name = q.getString(Prefs.on(c, Prefs.NAME_LAST) ? 6 : 1);
                    String number = q.getString(2);
                    if (number == null || number.trim().isEmpty()) continue;
                    if (name == null || name.trim().isEmpty()) name = number;
                    Contact k = map.get(id);
                    if (k == null) {
                        k = new Contact();
                        k.id = id;
                        k.starred = q.getInt(3) != 0;
                        k.name = name;
                        k.tags = byContact.get(id);
                        k.t9 = t9(name);
                        k.t9Flat = k.t9.replace(" ", "");
                        map.put(id, k);
                    }
                    String key = key(number);
                    boolean dup = false;
                    for (String n : k.numbers) if (key(n).equals(key)) dup = true;
                    // The contact's default number goes first: it is the one the call button dials.
                    if (!dup) k.numbers.add(q.getInt(7) != 0 ? 0 : k.numbers.size(), number.trim());
                    if (k.tags != null && !tagged.containsKey(key)) tagged.put(key, k.tags);
                    if (!names.containsKey(key)) {
                        names.put(key, k.name);
                        labels.put(key, ContactsContract.CommonDataKinds.Phone
                                .getTypeLabel(c.getResources(), q.getInt(4), q.getString(5)).toString());
                    }
                }
            }
        } catch (RuntimeException ignored) {
        } finally {
            if (q != null) q.close();
        }
        ArrayList<Contact> sorted = new ArrayList<>(map.values());
        // Favourites first; the sort is stable, so each group stays in name order.
        Collections.sort(sorted, (a, b) -> Boolean.compare(b.starred, a.starred));
        nameByKey = names;
        labelByKey = labels;
        tagsByKey = tagged;
        contacts = sorted;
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

    private static Hit hit(Contact k, String number, boolean byNumber) {
        Hit h = new Hit();
        h.contact = k;
        h.number = number;
        h.byNumber = byNumber;
        return h;
    }

    /**
     * Contacts matching [typed]: letters match the name; digits match the number, or the name as
     * keypad letters. Favourites come first within name matches and within number matches.
     */
    static List<Hit> search(String typed, int limit) {
        ArrayList<Hit> out = new ArrayList<>();
        ArrayList<Hit> later = new ArrayList<>();
        String text = typed.trim().toLowerCase(Locale.getDefault());
        String q = text.replace(" ", "");
        if (q.startsWith("+")) q = q.substring(1);
        boolean plain = !q.isEmpty() && q.matches("[0-9]+");
        for (Contact k : contacts) {
            if (k.numbers.isEmpty()) continue;
            if (text.isEmpty()) {
                out.add(hit(k, k.numbers.get(0), false));
            } else if (plain) {
                boolean nameHit = k.t9Flat.startsWith(q);
                for (String w : k.t9.split(" ")) if (w.startsWith(q)) nameHit = true;
                if (nameHit) {
                    out.add(hit(k, k.numbers.get(0), false));
                } else {
                    for (String n : k.numbers) {
                        if (digits(n).contains(q)) {
                            later.add(hit(k, n, true));
                            break;
                        }
                    }
                }
            } else {
                // Start of a word first, then anywhere in the name.
                String name = k.name.toLowerCase(Locale.getDefault());
                if (name.startsWith(text) || name.contains(" " + text)) out.add(hit(k, k.numbers.get(0), false));
                else if (name.contains(text)) later.add(hit(k, k.numbers.get(0), false));
            }
        }
        out.addAll(later);
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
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
                    // The contact's current name, so the chosen name format applies here too.
                    String saved = r.number == null ? null : nameByKey.get(key(r.number));
                    if (saved != null) r.name = saved;
                    else if (r.name == null || r.name.isEmpty()) r.name = nameFor(c, r.number);
                    out.add(r);
                }
            }
        } catch (RuntimeException ignored) {
        } finally {
            if (q != null) q.close();
        }
        return out;
    }

    /**
     * "98765 43210", or "+91 98765 43210" when the number carries a country code. Never the
     * "(987) 654-3210" style. Short codes and anything unusual are shown as they are.
     */
    static String pretty(String number) {
        if (number == null || number.isEmpty()) return "Unknown";
        String n = number.replaceAll("[\\s().\\-]", "");
        if (!n.matches("\\+?[0-9]+")) return number;
        if (n.startsWith("00") && n.length() > 11) n = "+" + n.substring(2);
        if (n.startsWith("+")) {
            String d = n.substring(1);
            int cc = countryCodeLength(d);
            if (d.length() <= cc) return n;
            return "+" + d.substring(0, cc) + " " + grouped(d.substring(cc));
        }
        if (n.length() == 12 && n.startsWith("91")) return "+91 " + grouped(n.substring(2));
        return grouped(n);
    }

    private static String grouped(String n) {
        if (n.length() == 10) return n.substring(0, 5) + " " + n.substring(5);
        if (n.length() == 11 && n.startsWith("0")) return n.substring(0, 6) + " " + n.substring(6);
        return n;
    }

    /** Country codes are 1 to 3 digits: 1 and 7 are single, the listed ones double, the rest triple. */
    private static int countryCodeLength(String d) {
        if (d.startsWith("1") || d.startsWith("7")) return 1;
        String two = " 20 27 30 31 32 33 34 36 39 40 41 43 44 45 46 47 48 49 51 52 53 54 55 56 57 58"
                + " 60 61 62 63 64 65 66 81 82 84 86 90 91 92 93 94 95 98 ";
        return d.length() >= 2 && two.contains(" " + d.substring(0, 2) + " ") ? 2 : 3;
    }
}
