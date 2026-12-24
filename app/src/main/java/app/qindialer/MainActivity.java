package app.qindialer;

import android.Manifest;
import android.app.Activity;
import android.app.role.RoleManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.CallLog;
import android.provider.ContactsContract;
import android.telecom.PhoneAccount;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * The dialer: RECENTS, DIAL, CONTACTS and SETTINGS as four tabs on Left/Right. Everything is
 * reachable with the D-pad, the number keys and the call key.
 */
public class MainActivity extends Activity {
    private static final int RECENTS = 0, DIAL = 1, CONTACTS = 2, SETTINGS = 3;
    private static final int TABS = 4;
    private static final int REQ_PERM = 1, REQ_ROLE = 2, REQ_STAR = 3;
    private static final String[] PERMS = {Manifest.permission.READ_CONTACTS, Manifest.permission.READ_CALL_LOG,
            Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE};

    /** One row of any list. A row without an [action] is plain information and cannot be selected. */
    static final class Item {
        String title, line2, right;
        String avatarName;          // null: no avatar
        boolean avatar;
        String glyph;
        int glyphColor, accent;     // accent != 0: a big coloured action row
        Runnable action;            // OK or a tap
        Runnable call;              // the call key, when it differs from OK
        Runnable menu;              // the menu key
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ArrayList<Item> items = new ArrayList<>();
    private final TextView[] tabs = new TextView[TABS];
    private TextView typedView, hint;
    private EditText search;
    private ListView list;
    private ItemAdapter adapter;

    private int tab = DIAL;
    private String typed = "";
    private String overlayTitle;          // non-null while a choice list (menu, SIM, numbers) is open
    private String pendingCall;
    private Data.Contact pendingStar;
    private int returnPos = -1;           // the row to go back to when a menu closes
    private List<Data.Rec> recents = new ArrayList<>();

    private final Calls.Listener callListener = new Calls.Listener() {
        @Override public void changed() { if (overlayTitle == null) refill(); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Theme.init(this);
        getWindow().getDecorView().setBackgroundColor(Theme.surface);

        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Theme.surface);
        root.setPadding(Theme.dp(12), Theme.dp(12), Theme.dp(12), Theme.dp(6));

        LinearLayout bar = new LinearLayout(this);
        String[] names = {"RECENTS", "DIAL", "CONTACTS", "\u2699"};
        float[] weights = {7.5f, 5f, 8.5f, 3.5f};
        for (int i = 0; i < TABS; i++) {
            TextView t = Ui.text(this, names[i], 12, Theme.dim);
            t.setGravity(Gravity.CENTER);
            Ui.oneLine(t);
            t.setPadding(0, Theme.dp(9), 0, Theme.dp(9));
            final int index = i;
            t.setOnClickListener(v -> {
                overlayTitle = null;
                setTab(index);
            });
            t.setFocusable(false);
            tabs[i] = t;
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weights[i]);
            if (i > 0) p.leftMargin = Theme.dp(4);
            bar.addView(t, p);
        }
        root.addView(bar);

        typedView = Ui.text(this, "", 26, Theme.text);
        typedView.setGravity(Gravity.CENTER);
        Ui.oneLine(typedView);
        typedView.setEllipsize(android.text.TextUtils.TruncateAt.START);
        typedView.setPadding(Theme.dp(8), Theme.dp(14), Theme.dp(8), Theme.dp(14));
        root.addView(typedView);

        search = new EditText(this);
        search.setSingleLine(true);
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI
                | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        search.setHint("Search name or number");
        search.setTextSize(16);
        search.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        search.setTextColor(Theme.text);
        search.setHintTextColor(Theme.dim);
        search.setPadding(Theme.dp(12), Theme.dp(10), Theme.dp(12), Theme.dp(10));
        search.setOnFocusChangeListener((v, focused) -> paintSearch());
        search.setOnClickListener(v -> showKeyboard());
        search.setOnEditorActionListener((v, action, event) -> {
            hideKeyboard();
            focusList();
            return true;
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence c, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable e) {
                if (tab == CONTACTS && overlayTitle == null) refill();
            }
        });
        LinearLayout.LayoutParams sp = Ui.rowLp();
        sp.bottomMargin = Theme.dp(8);
        root.addView(search, sp);

        list = new ListView(this);
        adapter = new ItemAdapter();
        list.setAdapter(adapter);
        list.setDivider(null);
        list.setDividerHeight(Theme.dp(8));
        list.setSelector(Theme.shape(0x00000000, Theme.text, 3, 6));
        list.setDrawSelectorOnTop(true);
        list.setVerticalScrollBarEnabled(false);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                Item it = items.get(pos);
                if (it.action != null) it.action.run();
            }
        });
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        hint = Ui.text(this, "", 12, Theme.dim);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, Theme.dp(8), 0, Theme.dp(4));
        root.addView(hint);
        setContentView(root);

        handleIntent(getIntent());
        if (b != null) tab = b.getInt("tab", tab);   // e.g. after a theme change
        askPermissions();
        reload();
        refill();
        paintSearch();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        handleIntent(i);
        overlayTitle = null;
        refill();
    }

    private void handleIntent(Intent i) {
        if (i == null) return;
        Uri u = i.getData();
        if (u != null && "tel".equals(u.getScheme())) {
            typed = Uri.decode(u.getSchemeSpecificPart());
            tab = DIAL;
            overlayTitle = null;
        } else if (CallLog.Calls.CONTENT_TYPE.equals(i.getType())) {
            tab = RECENTS;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        Calls.addListener(callListener);
        reload();
        refill();
    }

    @Override
    protected void onPause() {
        super.onPause();
        Calls.removeListener(callListener);
    }

    // ---- data ----

    private void askPermissions() {
        ArrayList<String> need = new ArrayList<>();
        for (String p : PERMS) if (!Data.has(this, p)) need.add(p);
        if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), REQ_PERM);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        reload();
        if (code == REQ_STAR) {
            Data.Contact k = pendingStar;
            pendingStar = null;
            if (k != null && Data.has(this, Manifest.permission.WRITE_CONTACTS)) toggleStar(k);
            return;
        }
        if (pendingCall != null && Data.has(this, Manifest.permission.CALL_PHONE)) {
            String n = pendingCall;
            pendingCall = null;
            place(n);
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent d) {
        super.onActivityResult(req, res, d);
        refill();
    }

    /** Loads contacts and the call log off the main thread, then redraws. */
    private void reload() {
        final Context c = getApplicationContext();
        final boolean missed = Prefs.missedOnly(c);
        new Thread(new Runnable() {
            @Override public void run() {
                Data.loadContacts(c);
                final List<Data.Rec> r = Data.callLog(c, 300, missed);
                handler.post(new Runnable() {
                    @Override public void run() {
                        recents = r;
                        if (overlayTitle == null) refill();
                    }
                });
            }
        }).start();
    }

    // ---- building the lists ----

    private boolean isDefault() {
        TelecomManager tm = (TelecomManager) getSystemService(TELECOM_SERVICE);
        return getPackageName().equals(tm.getDefaultDialerPackage());
    }

    private Item banner(String title, int accent, Runnable action) {
        Item it = new Item();
        it.title = title;
        it.accent = accent;
        it.action = action;
        return it;
    }

    private Item info(String text) {
        Item it = new Item();
        it.title = text;
        return it;
    }

    private Item contactItem(final Data.Hit h) {
        Item it = new Item();
        it.avatar = true;
        it.avatarName = h.contact.name;
        it.title = h.contact.name;
        it.line2 = Data.pretty(h.number) + (h.contact.numbers.size() > 1 ? "  +" + (h.contact.numbers.size() - 1) : "");
        if (h.contact.starred) it.right = "\u2605";
        final Data.Contact k = h.contact;
        final String number = h.number;
        it.action = () -> contactMenu(k);
        it.menu = it.action;
        it.call = () -> {
            if (k.numbers.size() == 1 || h.byNumber) place(number); else chooseNumber(k);
        };
        return it;
    }

    private Item recentItem(final Data.Rec r) {
        Item it = new Item();
        it.avatar = true;
        it.avatarName = r.name;
        it.title = r.name != null ? r.name : Data.pretty(r.number);
        String glyph;
        int color;
        switch (r.type) {
            case CallLog.Calls.MISSED_TYPE:
            case CallLog.Calls.REJECTED_TYPE:
            case CallLog.Calls.BLOCKED_TYPE:
                glyph = "\u2715"; color = Theme.hang; break;
            case CallLog.Calls.OUTGOING_TYPE:
                glyph = "\u2197"; color = Theme.call; break;
            default:
                glyph = "\u2199"; color = Theme.call;
        }
        it.glyph = glyph;
        it.glyphColor = color;
        it.line2 = r.name != null ? Data.pretty(r.number) : "";
        it.right = Data.when(this, r.date);
        final String number = r.number;
        it.action = number == null || number.isEmpty() ? null : new Runnable() {
            @Override public void run() { place(number); }
        };
        if (it.action != null) it.menu = () -> numberMenu(it.title, number);
        return it;
    }

    private void refill() {
        items.clear();
        boolean live = !Calls.calls.isEmpty();
        boolean contactsOk = Data.has(this, Manifest.permission.READ_CONTACTS);

        if (overlayTitle != null) {
            // items were set by the overlay builder
        } else {
            if (live) {
                items.add(banner("RETURN TO CALL", Theme.call, new Runnable() {
                    @Override public void run() { startActivity(new Intent(MainActivity.this, CallActivity.class)); }
                }));
            } else if (!isDefault() && tab != SETTINGS) {
                items.add(banner("SET AS DEFAULT PHONE APP", Theme.text, new Runnable() {
                    @Override public void run() { requestRole(); }
                }));
            }
            if (tab == DIAL) {
                if (typed.isEmpty()) {
                    items.add(info("Type a number or a name"));
                    int n = 0;
                    ArrayList<String> seen = new ArrayList<>();
                    for (Data.Rec r : recents) {
                        if (r.number == null || seen.contains(Data.key(r.number))) continue;
                        seen.add(Data.key(r.number));
                        items.add(recentItem(r));
                        if (++n >= 6) break;
                    }
                } else {
                    final String t = typed;
                    items.add(banner("CALL  " + typed, Theme.call, new Runnable() {
                        @Override public void run() { place(t); }
                    }));
                    for (Data.Hit h : Data.search(typed, 30)) items.add(contactItem(h));
                }
            } else if (tab == CONTACTS) {
                if (!contactsOk) {
                    items.add(banner("ALLOW CONTACTS", Theme.text, new Runnable() {
                        @Override public void run() { askPermissions(); }
                    }));
                } else {
                    List<Data.Hit> hits = Data.search(query(), 1000);
                    for (Data.Hit h : hits) items.add(contactItem(h));
                    if (hits.isEmpty()) items.add(info(query().isEmpty() ? "No contacts" : "No match"));
                }
            } else if (tab == SETTINGS) {
                addSettings();
            } else {
                if (!Data.has(this, Manifest.permission.READ_CALL_LOG)) {
                    items.add(banner("ALLOW CALL HISTORY", Theme.text, new Runnable() {
                        @Override public void run() { askPermissions(); }
                    }));
                } else {
                    for (Data.Rec r : recents) items.add(recentItem(r));
                    if (recents.isEmpty()) items.add(info(Prefs.missedOnly(this) ? "No missed calls" : "No calls yet"));
                }
            }
        }
        if (overlayTitle == null && tab == DIAL && !typed.isEmpty()) {
            for (int i = 0; i < items.size(); i++) {
                if (items.get(i).title != null && items.get(i).title.startsWith("CALL  ")) {
                    items.add(0, items.remove(i));
                    break;
                }
            }
        }
        draw();
    }

    private void draw() {
        for (int i = 0; i < TABS; i++) {
            boolean on = overlayTitle == null && i == tab;
            tabs[i].setTextColor(on ? Theme.onAccent : Theme.dim);
            tabs[i].setBackground(Theme.shape(on ? Theme.text : Theme.card, Theme.ghost(Theme.text), on ? 0 : 1, 6));
        }
        boolean searching = overlayTitle == null && tab == CONTACTS;
        search.setVisibility(searching ? View.VISIBLE : View.GONE);
        if (overlayTitle != null) {
            typedView.setText(overlayTitle);
            typedView.setTextSize(18);
            typedView.setTextColor(Theme.dim);
            typedView.setVisibility(View.VISIBLE);
        } else if (tab == DIAL) {
            typedView.setVisibility(View.VISIBLE);
            typedView.setTextSize(26);
            typedView.setTextColor(Theme.text);
            typedView.setText(typed.isEmpty() ? "_" : typed);
        } else {
            typedView.setVisibility(View.GONE);
        }
        if (overlayTitle != null) hint.setText("OK select  BACK close");
        else if (tab == RECENTS) hint.setText("OK call  # " + (Prefs.missedOnly(this) ? "all" : "missed") + "  MENU more");
        else if (tab == CONTACTS) hint.setText("type to search  OK more  CALL call");
        else if (tab == SETTINGS) hint.setText("OK change  \u25C0\u25B6 tabs");
        else hint.setText("0-9 type  CALL call  BACK del");
        adapter.notifyDataSetChanged();
        // While the search field is being typed in, leave the cursor there.
        if (searching && search.hasFocus()) {
            list.setSelection(0);
            return;
        }
        focusList();
    }

    /** Puts the cursor on the list, on the first row that can be used. */
    private void focusList() {
        list.requestFocus();
        list.setSelection(firstRow());
    }

    private int firstRow() {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).action != null) return i;
        }
        return 0;
    }

    private String query() {
        return search.getText().toString();
    }

    private void paintSearch() {
        boolean f = search.hasFocus();
        search.setBackground(Theme.shape(Theme.card, f ? Theme.text : Theme.ghost(Theme.text), f ? 3 : 1, 6));
    }

    private void showKeyboard() {
        search.requestFocus();
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(search, InputMethodManager.SHOW_IMPLICIT);
    }

    private void hideKeyboard() {
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(search.getWindowToken(), 0);
    }

    // ---- settings ----

    private void addSettings() {
        String[] modes = {"DARK", "LIGHT", "AUTO"};
        items.add(setting("1  Theme", modes[Prefs.theme(this)], () -> {
            Prefs.setTheme(this, (Prefs.theme(this) + 1) % 3);
            recreate();
        }));
        items.add(setting("2  Recents", Prefs.missedOnly(this) ? "Missed calls only" : "All calls", () -> {
            int pos = list.getSelectedItemPosition();
            toggleMissed();
            refill();
            list.setSelection(pos);
        }));
        items.add(setting("3  Default phone app", isDefault() ? "This app" : "Press OK to set", () -> {
            if (!isDefault()) requestRole();
            else Toast.makeText(this, "Already the default", Toast.LENGTH_SHORT).show();
        }));
    }

    private Item setting(String title, String value, Runnable action) {
        Item it = new Item();
        it.title = title;
        it.line2 = value;
        it.action = action;
        return it;
    }

    // ---- menus ----

    /** OK on a contact: everything that can be done with them. */
    private void contactMenu(final Data.Contact k) {
        if (overlayTitle == null) returnPos = list.getSelectedItemPosition();
        hideKeyboard();
        ArrayList<Item> rows = new ArrayList<>();
        for (final String num : k.numbers) {
            rows.add(setting((rows.size() + 1) + "  Call", Data.pretty(num), () -> {
                overlayTitle = null;
                place(num);
                if (overlayTitle == null) refill();
            }));
        }
        rows.add(setting((rows.size() + 1) + "  Message", "", () -> {
            if (k.numbers.size() == 1) message(k.numbers.get(0)); else chooseMessageNumber(k);
        }));
        rows.add(setting((rows.size() + 1) + (k.starred ? "  Remove favourite" : "  Add to favourites"), "",
                () -> toggleStar(k)));
        rows.add(setting((rows.size() + 1) + "  View contact", "", () -> viewContact(k)));
        rows.add(setting((rows.size() + 1) + "  Copy number", "", () -> copy(k.numbers.get(0))));
        overlay(k.name, rows);
    }

    /** The menu for a call-log row. */
    private void numberMenu(String title, final String number) {
        returnPos = list.getSelectedItemPosition();
        ArrayList<Item> rows = new ArrayList<>();
        rows.add(setting("1  Call", Data.pretty(number), () -> {
            overlayTitle = null;
            place(number);
            if (overlayTitle == null) refill();
        }));
        rows.add(setting("2  Message", "", () -> message(number)));
        rows.add(setting("3  Copy number", "", () -> copy(number)));
        overlay(title, rows);
    }

    private void chooseMessageNumber(Data.Contact k) {
        ArrayList<Item> rows = new ArrayList<>();
        for (final String num : k.numbers) {
            rows.add(setting((rows.size() + 1) + "  Message", Data.pretty(num), () -> message(num)));
        }
        overlay(k.name, rows);
    }

    private void message(String number) {
        open(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null)), "No messaging app");
    }

    private void viewContact(Data.Contact k) {
        Uri u = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, k.id);
        open(new Intent(Intent.ACTION_VIEW, u), "No contacts app");
    }

    private void open(Intent i, String failure) {
        try {
            startActivity(i);
            closeOverlay();
        } catch (RuntimeException e) {
            Toast.makeText(this, failure, Toast.LENGTH_SHORT).show();
        }
    }

    private void copy(String number) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("number", number));
        Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
        closeOverlay();
    }

    private void toggleStar(Data.Contact k) {
        if (!Data.has(this, Manifest.permission.WRITE_CONTACTS)) {
            pendingStar = k;
            requestPermissions(new String[]{Manifest.permission.WRITE_CONTACTS}, REQ_STAR);
            return;
        }
        ContentValues v = new ContentValues();
        v.put(ContactsContract.Contacts.STARRED, k.starred ? 0 : 1);
        try {
            getContentResolver().update(ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, k.id),
                    v, null, null);
            Toast.makeText(this, k.starred ? "Removed from favourites" : "Added to favourites", Toast.LENGTH_SHORT).show();
        } catch (RuntimeException e) {
            Toast.makeText(this, "Could not change the contact", Toast.LENGTH_SHORT).show();
        }
        returnPos = -1; // the list is about to be re-sorted
        closeOverlay();
        reload();
    }

    // ---- actions ----

    private void requestRole() {
        RoleManager rm = (RoleManager) getSystemService(ROLE_SERVICE);
        if (rm.isRoleAvailable(RoleManager.ROLE_DIALER) && !rm.isRoleHeld(RoleManager.ROLE_DIALER)) {
            startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_DIALER), REQ_ROLE);
        } else {
            Toast.makeText(this, "Not available on this phone", Toast.LENGTH_SHORT).show();
        }
    }

    private void place(final String number) {
        if (number == null || number.isEmpty()) return;
        if (!Data.has(this, Manifest.permission.CALL_PHONE)) {
            pendingCall = number;
            askPermissions();
            return;
        }
        if (isDefault()) {
            List<PhoneAccountHandle> accounts = Calls.accounts(this);
            if (accounts.size() > 1) {
                chooseSim(number, accounts);
                return;
            }
        }
        dial(number, null);
    }

    private void dial(String number, PhoneAccountHandle h) {
        Uri uri = Uri.fromParts("tel", number, null);
        Bundle extras = new Bundle();
        if (h != null) extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, h);
        try {
            if (isDefault()) {
                ((TelecomManager) getSystemService(TELECOM_SERVICE)).placeCall(uri, extras);
            } else {
                startActivity(new Intent(Intent.ACTION_CALL, uri).putExtras(extras));
            }
            typed = "";
            overlayTitle = null;
        } catch (RuntimeException e) {
            Toast.makeText(this, "Could not place the call", Toast.LENGTH_SHORT).show();
        }
    }

    private void overlay(String title, ArrayList<Item> rows) {
        overlayTitle = title;
        items.clear();
        items.addAll(rows);
        draw();
    }

    private void closeOverlay() {
        overlayTitle = null;
        refill();
        if (returnPos >= 0 && returnPos < items.size()) {
            list.requestFocus();
            list.setSelection(returnPos);
        }
        returnPos = -1;
    }

    private void chooseSim(final String number, List<PhoneAccountHandle> accounts) {
        TelecomManager tm = (TelecomManager) getSystemService(TELECOM_SERVICE);
        ArrayList<Item> rows = new ArrayList<>();
        int n = 1;
        for (final PhoneAccountHandle h : accounts) {
            PhoneAccount pa = tm.getPhoneAccount(h);
            String label = pa != null && pa.getLabel() != null ? pa.getLabel().toString() : "SIM";
            rows.add(banner(n + "  SIM " + n + "  " + label, Theme.call, new Runnable() {
                @Override public void run() { dial(number, h); }
            }));
            n++;
        }
        overlay("Call " + Data.pretty(number) + " with", rows);
    }

    private void chooseNumber(Data.Contact k) {
        ArrayList<Item> rows = new ArrayList<>();
        int n = 1;
        for (final String num : k.numbers) {
            rows.add(banner(n + "  " + Data.pretty(num), Theme.call, new Runnable() {
                @Override public void run() { overlayTitle = null; place(num); }
            }));
            n++;
        }
        overlay(k.name, rows);
    }

    private void toggleMissed() {
        Prefs.setMissedOnly(this, !Prefs.missedOnly(this));
        reload();
    }

    private void setTab(int t) {
        hideKeyboard();
        tab = (t + TABS) % TABS;
        returnPos = -1;
        search.clearFocus();
        search.setText("");
        refill();
        // Contacts opens ready to type a name.
        if (tab == CONTACTS) search.requestFocus();
    }

    private void type(String s) {
        if (tab == RECENTS) tab = DIAL;
        typed += s;
        refill();
    }

    // ---- keys ----

    @Override
    public void onBackPressed() {
        if (overlayTitle != null) {
            closeOverlay();
        } else if (tab == DIAL && !typed.isEmpty()) {
            typed = typed.substring(0, typed.length() - 1);
            refill();
        } else if (tab == CONTACTS && !query().isEmpty()) {
            Editable e = search.getText();
            e.delete(e.length() - 1, e.length());
        } else {
            finish();
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean searching = overlayTitle == null && tab == CONTACTS && search.hasFocus();
        boolean dialing = overlayTitle == null && (tab == DIAL || tab == RECENTS);
        if (e.getAction() == KeyEvent.ACTION_UP && k == KeyEvent.KEYCODE_0 && dialing) return true;
        if (e.getAction() != KeyEvent.ACTION_DOWN) return super.dispatchKeyEvent(e);

        // Hold 0 for "+".
        if (k == KeyEvent.KEYCODE_0 && dialing) {
            if (e.getRepeatCount() == 0) {
                type("0");
            } else if (e.getRepeatCount() == 1 && typed.endsWith("0")) {
                typed = typed.substring(0, typed.length() - 1) + "+";
                refill();
            }
            return true;
        }
        // The search field handles its own typing and key repeat.
        boolean navigation = k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN;
        if (e.getRepeatCount() > 0 && !navigation && !searching) return true;

        if (k == KeyEvent.KEYCODE_MENU || k == KeyEvent.KEYCODE_SOFT_LEFT) {
            menuKey();
            return true;
        }
        if (k == KeyEvent.KEYCODE_CALL) {
            callKey();
            return true;
        }
        if (overlayTitle != null || tab == SETTINGS) {
            if (k >= KeyEvent.KEYCODE_1 && k <= KeyEvent.KEYCODE_9) {
                int i = k - KeyEvent.KEYCODE_1;
                // On the settings tab a "return to call" banner sits above the numbered rows.
                if (overlayTitle == null) i += firstSetting();
                if (i < items.size() && items.get(i).action != null) items.get(i).action.run();
                return true;
            }
            if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) {
                if (overlayTitle == null) setTab(tab + (k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1));
                return true;
            }
            return super.dispatchKeyEvent(e);
        }

        if (searching) {
            switch (k) {
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    hideKeyboard();
                    focusList();
                    return true;
                case KeyEvent.KEYCODE_DPAD_UP:
                    return true;
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                    showKeyboard();
                    return true;
                case KeyEvent.KEYCODE_DPAD_LEFT:
                    if (!query().isEmpty()) return super.dispatchKeyEvent(e);
                    setTab(tab - 1);
                    return true;
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                    if (!query().isEmpty()) return super.dispatchKeyEvent(e);
                    setTab(tab + 1);
                    return true;
                default:
                    return super.dispatchKeyEvent(e);
            }
        }

        boolean digit = k >= KeyEvent.KEYCODE_0 && k <= KeyEvent.KEYCODE_9;
        if (tab == CONTACTS) {
            // From the list, a typing key or Up from the top row goes back to the search field.
            if (digit || (k == KeyEvent.KEYCODE_DPAD_UP && list.getSelectedItemPosition() <= firstRow())) {
                search.requestFocus();
                return true;
            }
        } else if (digit) {
            type(String.valueOf((char) ('0' + k - KeyEvent.KEYCODE_0)));
            return true;
        }
        switch (k) {
            case KeyEvent.KEYCODE_STAR:
                if (tab == DIAL) type("*");
                return true;
            case KeyEvent.KEYCODE_POUND:
                if (tab == RECENTS) toggleMissed();
                else if (tab == DIAL) type("#");
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                setTab(tab - 1);
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                setTab(tab + 1);
                return true;
            case KeyEvent.KEYCODE_DEL:
            case KeyEvent.KEYCODE_CLEAR:
                if (tab == DIAL && !typed.isEmpty()) {
                    typed = typed.substring(0, typed.length() - 1);
                    refill();
                } else if (tab == CONTACTS && !query().isEmpty()) {
                    search.requestFocus();
                    onBackPressed();
                }
                return true;
            default:
                return super.dispatchKeyEvent(e);
        }
    }

    private int firstSetting() {
        return !items.isEmpty() && items.get(0).accent != 0 ? 1 : 0;
    }

    /** Menu: the selected row's options; on rows without any, the settings tab. */
    private void menuKey() {
        if (overlayTitle != null) {
            closeOverlay();
            return;
        }
        int pos = list.hasFocus() ? list.getSelectedItemPosition() : -1;
        if (pos >= 0 && pos < items.size() && items.get(pos).menu != null) items.get(pos).menu.run();
        else setTab(SETTINGS);
    }

    /** The green key: call the selected row; with nothing to call, go back to a call in progress. */
    private void callKey() {
        int pos = list.getSelectedItemPosition();
        // From the search field, call the first match.
        if (overlayTitle == null && tab == CONTACTS && search.hasFocus()) {
            pos = -1;
            for (int i = 0; i < items.size() && pos < 0; i++) if (items.get(i).call != null) pos = i;
        }
        Item it = pos >= 0 && pos < items.size() ? items.get(pos) : null;
        if (it != null && it.call != null) {
            it.call.run();
        } else if (it != null && it.action != null && tab != SETTINGS) {
            it.action.run();
        } else if (!Calls.calls.isEmpty()) {
            startActivity(new Intent(this, CallActivity.class));
        } else if (tab == DIAL && !typed.isEmpty()) {
            place(typed);
        }
    }

    // ---- list rows ----

    private final class ItemAdapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public boolean areAllItemsEnabled() { return false; }
        @Override public boolean isEnabled(int i) { return items.get(i).action != null; }

        @Override
        public View getView(int pos, View old, ViewGroup parent) {
            Item it = items.get(pos);
            Context c = MainActivity.this;
            LinearLayout row = new LinearLayout(c);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(Theme.dp(it.accent != 0 ? 52 : 64));
            row.setPadding(Theme.dp(12), Theme.dp(10), Theme.dp(12), Theme.dp(10));

            if (it.accent != 0) {
                row.setBackground(Theme.shape(Theme.card, it.accent == Theme.text ? Theme.ghost(Theme.text) : it.accent, 2, 6));
                TextView t = Ui.text(c, it.title, 18, it.accent);
                Ui.oneLine(t);
                row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                return row;
            }
            row.setBackground(Theme.shape(Theme.card, Theme.ghost(Theme.text), 1, 6));
            if (it.action == null) {
                TextView t = Ui.text(c, it.title, 14, Theme.dim);
                t.setGravity(Gravity.CENTER);
                row.setBackground(null);
                row.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                return row;
            }
            if (it.avatar) {
                Avatar a = new Avatar(c, 42);
                a.setName(it.avatarName);
                LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                ap.rightMargin = Theme.dp(12);
                row.addView(a, ap);
            }
            LinearLayout col = Ui.column(c);
            TextView t = Ui.text(c, it.title, 18, Theme.text);
            Ui.oneLine(t);
            col.addView(t);
            if ((it.line2 != null && !it.line2.isEmpty()) || it.glyph != null) {
                String body = it.line2 == null ? "" : it.line2;
                SpannableString sp;
                if (it.glyph != null) {
                    sp = new SpannableString(it.glyph + (body.isEmpty() ? "" : "  " + body));
                    sp.setSpan(new ForegroundColorSpan(it.glyphColor), 0, it.glyph.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                } else {
                    sp = new SpannableString(body);
                }
                TextView s2 = Ui.text(c, sp, 13, Theme.dim);
                Ui.oneLine(s2);
                s2.setPadding(0, Theme.dp(4), 0, 0);
                col.addView(s2);
            }
            row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (it.right != null) {
                TextView r = Ui.text(c, it.right, 12, Theme.dim);
                r.setPadding(Theme.dp(8), 0, 0, 0);
                row.addView(r);
            }
            return row;
        }
    }
}
