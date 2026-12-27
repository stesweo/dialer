package app.qindialer;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.telecom.Call;
import android.telecom.TelecomManager;

/**
 * The names the network (CNAP) sends with incoming calls, kept by number so they can still be
 * shown later. The Messages app may look one up: content://app.qindialer.names/[number].
 */
public class Names extends ContentProvider {
    private static final String MESSAGES = "app.qinmessages";

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("names", Context.MODE_PRIVATE);
    }

    static void remember(Context c, Call call) {
        Call.Details d = call.getDetails();
        String number = Calls.number(call);
        CharSequence name = d.getCallerDisplayName();
        if (d.getCallDirection() != Call.Details.DIRECTION_INCOMING || number == null || name == null
                || d.getCallerDisplayNamePresentation() != TelecomManager.PRESENTATION_ALLOWED) return;
        String key = Data.key(number), value = name.toString().trim();
        if (key.isEmpty() || value.isEmpty() || value.equals(sp(c).getString(key, null))) return;
        sp(c).edit().putString(key, value).apply();
    }

    /** The network's name for [number], or null if it never sent one. */
    static String get(Context c, String number) {
        return number == null ? null : sp(c).getString(Data.key(number), null);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        if (!MESSAGES.equals(getCallingPackage())) return null;
        MatrixCursor out = new MatrixCursor(new String[]{"name"});
        String name = get(getContext(), uri.getLastPathSegment());
        if (name != null) out.addRow(new Object[]{name});
        return out;
    }

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) { return null; }
    @Override public Uri insert(Uri uri, ContentValues v) { return null; }
    @Override public int delete(Uri uri, String s, String[] a) { return 0; }
    @Override public int update(Uri uri, ContentValues v, String s, String[] a) { return 0; }
}
