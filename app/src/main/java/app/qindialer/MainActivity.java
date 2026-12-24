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
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.CallLog;
import android.provider.ContactsContract;
import android.speech.RecognizerIntent;
import android.telecom.PhoneAccount;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.format.DateUtils;
import android.text.style.ImageSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * The dialer: Favorites, Recents, Contacts and Dialpad as tabs on Left/Right, a search bar with
 * the settings button, and everything reachable with the D-pad, the number keys and the call key.
 */
public class MainActivity extends Activity {
    private static final int FAVORITES = 0, RECENTS = 1, CONTACTS = 2, DIAL = 3;
    private static final int TABS = 4;
    private static final int REQ_PERM = 1, REQ_ROLE = 2, REQ_STAR = 3, REQ_VOICE = 4;
    private static final String[] PERMS = {Manifest.permission.READ_CONTACTS, Manifest.permission.READ_CALL_LOG,
            Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE};

    /** One row of any list. A row without an [action] cannot be selected. */
    static final class Item {
        String title, right;
        CharSequence line2;
        String avatarName;
        boolean avatar, header;
        int accent;                 // accent != 0: a pill button
        Runnable action;            // OK or a tap
        Runnable call;              // the call key and the call button, when it differs from OK
        Runnable menu;              // the menu key
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ArrayList<Item> items = new ArrayList<>();
    private final ImageView[] tabIcons = new ImageView[TABS];
    private final TextView[] tabNames = new TextView[TABS];
    private TextView typedView;
    private LinearLayout searchBar;
    private EditText search;
    private ListView list;
    private ItemAdapter adapter;

    private int tab = RECENTS;
    private String typed = "";
    private String overlayTitle;          // non-null while a menu or settings is open
    private boolean settingsOpen;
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
        Theme.bars(getWindow());

        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Theme.surface);
        root.addView(tabBar());

        searchBar = searchBar();
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Theme.px(62));
        sp.setMargins(Theme.px(10), Theme.px(10), Theme.px(10), Theme.px(4));
        root.addView(searchBar, sp);

        typedView = Ui.text(this, "", 44, Theme.text);
        Ui.oneLine(typedView);
        typedView.setEllipsize(android.text.TextUtils.TruncateAt.START);
        typedView.setPadding(Theme.px(20), Theme.px(20), Theme.px(20), Theme.px(16));
        root.addView(typedView);

        list = new ListView(this);
        adapter = new ItemAdapter();
        list.setAdapter(adapter);
        list.setDivider(null);
        list.setSelector(Theme.shape(Theme.dark ? 0x22FFFFFF : 0x14000000, Theme.dim, 1, 12));
        list.setVerticalScrollBarEnabled(false);
        list.setPadding(Theme.px(10), 0, Theme.px(10), 0);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                Item it = items.get(pos);
                if (it.action != null) it.action.run();
            }
        });
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        handleIntent(getIntent());
        boolean reopenSettings = false;
        if (b != null) {                    // e.g. after a theme change
            tab = b.getInt("tab", tab);
            reopenSettings = b.getBoolean("settings");
        }
        askPermissions();
        reload();
        refill();
        paintSearch();
        if (reopenSettings) openSettings();
    }

    private View tabBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setBackgroundColor(Theme.bar);
        bar.setPadding(0, Theme.px(20), 0, Theme.px(18));
        String[] names = {"Favorites", "Recents", "Contacts", "Dialpad"};
        for (int i = 0; i < TABS; i++) {
            LinearLayout col = Ui.column(this);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView icon = new ImageView(this);
            icon.setPadding(0, Theme.px(6), 0, Theme.px(6));
            col.addView(icon, new LinearLayout.LayoutParams(Theme.px(84), Theme.px(42)));
            TextView name = Ui.text(this, names[i], 20, Theme.dim);
            Ui.oneLine(name);
            name.setGravity(Gravity.CENTER);
            name.setPadding(0, Theme.px(12), 0, 0);
            col.addView(name);
            tabIcons[i] = icon;
            tabNames[i] = name;
            final int index = i;
            col.setOnClickListener(v -> {
                overlayTitle = null;
                settingsOpen = false;
                setTab(index);
            });
            col.setFocusable(false);
            bar.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        return bar;
    }

    private LinearLayout searchBar() {
        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.addView(icon(R.drawable.ic_search, Theme.dim), new LinearLayout.LayoutParams(Theme.px(30), Theme.px(30)));
        ((LinearLayout.LayoutParams) box.getChildAt(0).getLayoutParams()).leftMargin = Theme.px(27);

        search = new EditText(this);
        search.setBackground(null);
        search.setSingleLine(true);
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI
                | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        search.setHint("Search contacts");
        search.setTextSize(TypedValue.COMPLEX_UNIT_PX, Theme.textPx(26));
        search.setTextColor(Theme.text);
        search.setHintTextColor(Theme.dim);
        search.setPadding(Theme.px(26), 0, 0, 0);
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
                if (tab != DIAL && overlayTitle == null) refill();
            }
        });
        box.addView(search, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        if (voiceIntent().resolveActivity(getPackageManager()) != null) {
            box.addView(button(R.drawable.ic_mic, "Voice search", () -> {
                try {
                    startActivityForResult(voiceIntent(), REQ_VOICE);
                } catch (RuntimeException e) {
                    Toast.makeText(this, "Voice search is not available", Toast.LENGTH_SHORT).show();
                }
            }), new LinearLayout.LayoutParams(Theme.px(62), Theme.px(62)));
        }
        box.addView(button(R.drawable.ic_more, "Settings", this::openSettings),
                new LinearLayout.LayoutParams(Theme.px(62), Theme.px(62)));
        return box;
    }

    private static Intent voiceIntent() {
        return new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
    }

    private ImageView icon(int res, int color) {
        ImageView v = new ImageView(this);
        v.setImageResource(res);
        v.setImageTintList(ColorStateList.valueOf(color));
        return v;
    }

    /** A touch button; the keypad reaches the same thing through the keys. */
    private ImageView button(int res, String label, Runnable action) {
        ImageView v = icon(res, Theme.dim);
        v.setPadding(Theme.px(16), Theme.px(16), Theme.px(16), Theme.px(16));
        v.setContentDescription(label);
        v.setOnClickListener(x -> action.run());
        v.setFocusable(false);
        return v;
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
        out.putBoolean("settings", settingsOpen);
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        handleIntent(i);
        overlayTitle = null;
        settingsOpen = false;
        refill();
    }

    private void handleIntent(Intent i) {
        if (i == null) return;
        Uri u = i.getData();
        if (u != null && "tel".equals(u.getScheme())) {
            typed = Uri.decode(u.getSchemeSpecificPart());
            tab = DIAL;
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
        if (req == REQ_VOICE && res == RESULT_OK && d != null) {
            ArrayList<String> said = d.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (said != null && !said.isEmpty()) search.setText(said.get(0));
        }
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

    private Item header(String text) {
        Item it = info(text);
        it.header = true;
        return it;
    }

    private Item contactItem(final Data.Hit h) {
        Item it = new Item();
        final Data.Contact k = h.contact;
        final String number = h.number;
        it.avatar = true;
        it.avatarName = k.name;
        it.title = k.name;
        it.line2 = Data.pretty(number) + (k.numbers.size() > 1 ? "  +" + (k.numbers.size() - 1) : "");
        if (k.starred && tab != FAVORITES) it.right = "\u2605";
        it.action = () -> contactMenu(k);
        it.menu = it.action;
        it.call = () -> {
            if (k.numbers.size() == 1 || h.byNumber) place(number); else chooseNumber(k);
        };
        return it;
    }

    /** One row for a run of calls with the same number; [calls] is newest first. */
    private Item recentItem(final List<Data.Rec> calls) {
        Data.Rec r = calls.get(0);
        final String number = r.number;
        Item it = new Item();
        it.avatar = true;
        it.avatarName = r.name;
        it.title = r.name != null ? r.name : Data.pretty(number);

        SpannableStringBuilder sub = new SpannableStringBuilder();
        for (int i = 0; i < calls.size() && i < 3; i++) arrow(sub, calls.get(i).type);
        sub.append(' ');
        if (calls.size() > 3) sub.append("(" + calls.size() + ") ");
        String label = Data.labelFor(number);
        if (label != null) sub.append(label).append(", ");
        sub.append(DateUtils.getRelativeTimeSpanString(r.date, System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE));
        it.line2 = sub;

        if (number != null && !number.isEmpty()) {
            it.action = () -> place(number);
            it.call = it.action;
            it.menu = () -> numberMenu(it.title, number);
        }
        return it;
    }

    private void arrow(SpannableStringBuilder b, int type) {
        int res = R.drawable.ic_in, color = Theme.call;
        if (type == CallLog.Calls.OUTGOING_TYPE) {
            res = R.drawable.ic_out;
        } else if (type == CallLog.Calls.MISSED_TYPE || type == CallLog.Calls.REJECTED_TYPE
                || type == CallLog.Calls.BLOCKED_TYPE) {
            res = R.drawable.ic_missed;
            color = Theme.hang;
        }
        Drawable d = getDrawable(res).mutate();
        d.setTint(color);
        d.setBounds(0, 0, Theme.px(22), Theme.px(22));
        int start = b.length();
        b.append(' ');
        b.setSpan(new ImageSpan(d, ImageSpan.ALIGN_BASELINE), start, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static String day(long date) {
        if (DateUtils.isToday(date)) return "Today";
        if (DateUtils.isToday(date + DateUtils.DAY_IN_MILLIS)) return "Yesterday";
        return "Older";
    }

    /** The call log under day headings, repeated calls folded together. */
    private void addRecents(int limit) {
        String heading = null;
        int shown = 0;
        for (int i = 0; i < recents.size() && shown < limit; ) {
            Data.Rec first = recents.get(i);
            String day = day(first.date);
            String key = first.number == null ? "" : Data.key(first.number);
            int end = i + 1;
            while (end < recents.size() && recents.get(end).number != null && !key.isEmpty()
                    && Data.key(recents.get(end).number).equals(key) && day(recents.get(end).date).equals(day)) {
                end++;
            }
            if (!day.equals(heading)) {
                items.add(header(day));
                heading = day;
            }
            items.add(recentItem(recents.subList(i, end)));
            shown++;
            i = end;
        }
    }

    private void refill() {
        if (overlayTitle == null) {
            items.clear();
            boolean contactsOk = Data.has(this, Manifest.permission.READ_CONTACTS);
            if (!Calls.calls.isEmpty()) {
                items.add(banner("Return to call", Theme.call,
                        () -> startActivity(new Intent(this, CallActivity.class))));
            } else if (!isDefault()) {
                items.add(banner("Set as default phone app", Theme.text, this::requestRole));
            }
            String q = query().trim();
            if (tab == DIAL) {
                if (typed.isEmpty()) {
                    items.add(info("Type a number or a name"));
                    addRecents(5);
                } else {
                    final String t = typed;
                    items.add(0, banner("Call " + typed, Theme.call, () -> place(t)));
                    for (Data.Hit h : Data.search(typed, 30)) items.add(contactItem(h));
                }
            } else if (tab == RECENTS && q.isEmpty()) {
                if (!Data.has(this, Manifest.permission.READ_CALL_LOG)) {
                    items.add(banner("Allow call history", Theme.text, this::askPermissions));
                } else {
                    addRecents(300);
                    if (recents.isEmpty()) items.add(info(Prefs.missedOnly(this) ? "No missed calls" : "No calls yet"));
                }
            } else if (!contactsOk) {
                items.add(banner("Allow contacts", Theme.text, this::askPermissions));
            } else {
                // Contacts, Favorites, or the results of a search from either of the others.
                boolean favorites = tab == FAVORITES && q.isEmpty();
                int added = 0;
                for (Data.Hit h : Data.search(q, 1000)) {
                    if (favorites && !h.contact.starred) continue;
                    items.add(contactItem(h));
                    added++;
                }
                if (added == 0) items.add(info(favorites ? "No favorites yet" : q.isEmpty() ? "No contacts" : "No match"));
            }
        }
        draw();
    }

    private void draw() {
        int[] icons = {R.drawable.ic_star, tab == RECENTS ? R.drawable.ic_recent : R.drawable.ic_recent_off,
                R.drawable.ic_people, R.drawable.ic_dialpad};
        for (int i = 0; i < TABS; i++) {
            boolean on = i == tab;
            int color = on ? Theme.text : Theme.dim;
            tabIcons[i].setImageResource(icons[i]);
            tabIcons[i].setImageTintList(ColorStateList.valueOf(color));
            tabIcons[i].setBackground(on ? Theme.shape(Theme.pill, 0, 0, 40) : null);
            tabNames[i].setTextColor(color);
            tabNames[i].setTypeface(on ? Typeface.create("sans-serif-medium", Typeface.NORMAL) : Typeface.DEFAULT);
        }
        boolean searchable = overlayTitle == null && tab != DIAL;
        searchBar.setVisibility(searchable ? View.VISIBLE : View.GONE);
        if (overlayTitle != null) {
            typedView.setText(overlayTitle);
            typedView.setTextSize(TypedValue.COMPLEX_UNIT_PX, Theme.textPx(30));
            typedView.setGravity(Gravity.START);
            typedView.setVisibility(View.VISIBLE);
        } else if (tab == DIAL) {
            typedView.setText(typed.isEmpty() ? " " : typed);
            typedView.setTextSize(TypedValue.COMPLEX_UNIT_PX, Theme.textPx(44));
            typedView.setGravity(Gravity.CENTER);
            typedView.setVisibility(View.VISIBLE);
        } else {
            typedView.setVisibility(View.GONE);
        }
        adapter.notifyDataSetChanged();
        // While the search field is being typed in, leave the cursor there.
        if (searchable && search.hasFocus()) {
            list.setSelection(0);
            return;
        }
        focusList();
    }

    /** Puts the cursor on the list, on the first row that can be used. */
    private void focusList() {
        list.requestFocus();
        int first = firstRow();
        // Keep the heading above the first row on screen.
        if (first <= 1) list.setSelectionFromTop(first, first == 0 ? 0 : Theme.px(52));
        else list.setSelection(first);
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
        searchBar.setBackground(Theme.shape(Theme.card, Theme.text, search.hasFocus() ? 1 : 0, 40));
    }

    private void showKeyboard() {
        search.requestFocus();
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(search, InputMethodManager.SHOW_IMPLICIT);
    }

    private void hideKeyboard() {
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(search.getWindowToken(), 0);
    }

    // ---- settings ----

    private void openSettings() {
        if (overlayTitle == null) returnPos = list.getSelectedItemPosition();
        hideKeyboard();
        settingsOpen = true;
        String[] modes = {"Dark", "Light", "Follow system"};
        ArrayList<Item> rows = new ArrayList<>();
        rows.add(setting("1  Theme", modes[Prefs.theme(this)], () -> {
            Prefs.setTheme(this, (Prefs.theme(this) + 1) % 3);
            recreate();
        }));
        rows.add(setting("2  Recents", Prefs.missedOnly(this) ? "Missed calls only" : "All calls", () -> {
            int pos = list.getSelectedItemPosition();
            toggleMissed();
            openSettings();
            list.setSelection(pos);
        }));
        rows.add(setting("3  Default phone app", isDefault() ? "This app" : "Press OK to set", () -> {
            if (!isDefault()) requestRole();
            else Toast.makeText(this, "Already the default", Toast.LENGTH_SHORT).show();
        }));
        overlay("Settings", rows);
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
        rows.add(setting((rows.size() + 1) + (k.starred ? "  Remove favorite" : "  Add to favorites"), "",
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
            Toast.makeText(this, k.starred ? "Removed from favorites" : "Added to favorites", Toast.LENGTH_SHORT).show();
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
        } else if (tab != DIAL && !query().isEmpty()) {
            Editable e = search.getText();
            e.delete(e.length() - 1, e.length());
        } else {
            finish();
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean searching = overlayTitle == null && tab != DIAL && search.hasFocus();
        boolean dialing = overlayTitle == null && tab != CONTACTS && !searching;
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
        if (overlayTitle != null) {
            if (k >= KeyEvent.KEYCODE_1 && k <= KeyEvent.KEYCODE_9) {
                int i = k - KeyEvent.KEYCODE_1;
                if (i < items.size() && items.get(i).action != null) items.get(i).action.run();
                return true;
            }
            if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) return true;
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
        // From the list, Up from the top row goes to the search field; so does typing on Contacts.
        if (tab != DIAL && ((k == KeyEvent.KEYCODE_DPAD_UP && list.getSelectedItemPosition() <= firstRow())
                || (tab == CONTACTS && digit))) {
            list.setSelection(0);
            search.requestFocus();
            return true;
        }
        if (digit) {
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
                } else if (tab != DIAL && !query().isEmpty()) {
                    search.requestFocus();
                    onBackPressed();
                }
                return true;
            default:
                return super.dispatchKeyEvent(e);
        }
    }

    /** Menu: the selected row's options; on rows without any, settings (the three dots). */
    private void menuKey() {
        if (overlayTitle != null) {
            closeOverlay();
            return;
        }
        int pos = list.hasFocus() ? list.getSelectedItemPosition() : -1;
        if (pos >= 0 && pos < items.size() && items.get(pos).menu != null) items.get(pos).menu.run();
        else openSettings();
    }

    /** The green key: call the selected row; with nothing to call, go back to a call in progress. */
    private void callKey() {
        int pos = list.getSelectedItemPosition();
        // From the search field, call the first match.
        if (overlayTitle == null && tab != DIAL && search.hasFocus()) {
            pos = -1;
            for (int i = 0; i < items.size() && pos < 0; i++) if (items.get(i).call != null) pos = i;
        }
        Item it = pos >= 0 && pos < items.size() ? items.get(pos) : null;
        if (it != null && it.call != null) {
            it.call.run();
        } else if (it != null && it.action != null) {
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

            if (it.accent != 0) {
                FrameLayout frame = new FrameLayout(c);
                frame.setPadding(Theme.px(10), Theme.px(8), Theme.px(10), Theme.px(8));
                TextView t = Ui.text(c, it.title, 23, it.accent);
                Ui.oneLine(t);
                t.setGravity(Gravity.CENTER);
                t.setBackground(Theme.shape(Theme.card, 0, 0, 40));
                t.setPadding(Theme.px(16), 0, Theme.px(16), 0);
                frame.addView(t, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Theme.px(58)));
                return frame;
            }
            if (it.header) {
                row.setPadding(Theme.px(10), Theme.px(16), Theme.px(10), Theme.px(8));
                TextView t = Ui.text(c, it.title, 24, Theme.dim);
                t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                row.addView(t);
                return row;
            }
            if (it.action == null && !it.avatar) {
                row.setPadding(Theme.px(10), Theme.px(24), Theme.px(10), Theme.px(24));
                TextView t = Ui.text(c, it.title, 23, Theme.dim);
                t.setGravity(Gravity.CENTER);
                row.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                return row;
            }
            row.setMinimumHeight(Theme.px(it.avatar ? 102 : 82));
            row.setPadding(Theme.px(it.avatar ? 17 : 10), Theme.px(8), Theme.px(it.avatar ? 4 : 10), Theme.px(8));
            if (it.avatar) {
                Avatar a = new Avatar(c, 58);
                a.setName(it.avatarName);
                LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                ap.rightMargin = Theme.px(23);
                row.addView(a, ap);
            }
            LinearLayout col = Ui.column(c);
            TextView t = Ui.text(c, it.title, 27, Theme.text);
            Ui.oneLine(t);
            col.addView(t);
            if (it.line2 != null && it.line2.length() > 0) {
                TextView s2 = Ui.text(c, it.line2, 23, Theme.dim);
                Ui.oneLine(s2);
                s2.setPadding(0, Theme.px(9), 0, 0);
                col.addView(s2);
            }
            row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (it.right != null) row.addView(Ui.text(c, it.right, 22, Theme.dim));
            if (it.avatar && it.call != null) {
                final Runnable call = it.call;
                row.addView(button(R.drawable.ic_call, "Call", call),
                        new LinearLayout.LayoutParams(Theme.px(64), Theme.px(64)));
            }
            return row;
        }
    }
}
