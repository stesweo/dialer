package app.qindialer;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.telecom.Call;
import android.telecom.PhoneAccount;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;
import android.telecom.VideoProfile;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Incoming, outgoing and ongoing calls on one screen, fully driven by the D-pad.
 *
 * Ringing:  OK or the call key answers, the end key rejects. Back silences the ringer the first
 *           time; pressed again it backs out of the screen (the call keeps ringing silently and
 *           stays answerable from its notification).
 * In call:  Up/Down + OK, or the row's number. End key hangs up, Back leaves the screen.
 */
@SuppressWarnings("deprecation")
public class CallActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Avatar avatar;
    private TextView nameView, numberView, stateView, hint;
    private LinearLayout rows;
    private ScrollView scroll;

    private boolean keypad, replying;
    private String typed = "";
    private boolean silenced;
    private Call silencedFor;
    private int focusIndex;
    private String builtFor = "";
    private final ArrayList<Runnable> actions = new ArrayList<>();

    private final Calls.Listener listener = new Calls.Listener() {
        @Override public void changed() { render(); }
    };

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            updateState();
            handler.postDelayed(this, 1000 - System.currentTimeMillis() % 1000 + 5);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Theme.init(this);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Theme.bars(getWindow());

        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Theme.surface);
        root.setPadding(Theme.dp(14), Theme.dp(14), Theme.dp(14), Theme.dp(6));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Theme.dp(6), Theme.dp(4), Theme.dp(6), Theme.dp(10));
        avatar = new Avatar(this, 100);
        head.addView(avatar);
        LinearLayout col = Ui.column(this);
        col.setPadding(Theme.dp(14), 0, 0, 0);
        nameView = Ui.text(this, "", 28, Theme.text);
        numberView = Ui.text(this, "", 23, Theme.dim);
        numberView.setPadding(0, Theme.dp(3), 0, 0);
        stateView = Ui.text(this, "", 26, Theme.call);
        stateView.setPadding(0, Theme.dp(6), 0, 0);
        col.addView(nameView);
        col.addView(numberView);
        col.addView(stateView);
        head.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(head);

        scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        rows = Ui.column(this);
        scroll.addView(rows);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        hint = Ui.text(this, "", 20, Theme.dim);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, Theme.dp(8), 0, Theme.dp(4));
        root.addView(hint);
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Calls.addListener(listener);
        handler.post(tick);
        render();
    }

    @Override
    protected void onPause() {
        super.onPause();
        Calls.removeListener(listener);
        handler.removeCallbacks(tick);
    }

    // ---- drawing ----

    private void render() {
        Call call = Calls.primary();
        if (call == null) {
            finish();
            return;
        }
        if (call != silencedFor) {
            silenced = false;
            replying = false;
            silencedFor = call;
        }
        String number = Calls.number(call);
        String name = Calls.name(this, call);
        nameView.setText(name != null ? name : Data.pretty(number));
        numberView.setText(name != null ? Data.pretty(number) : (Calls.calls.size() > 1 ? Calls.calls.size() + " calls" : ""));
        avatar.setName(name);

        ArrayList<String> labels = new ArrayList<>();
        ArrayList<Integer> accents = new ArrayList<>();
        ArrayList<String> values = new ArrayList<>();
        actions.clear();
        final int s = Calls.state(call);
        final Call other = Calls.other(call);
        final Call c = call;

        if (s == Call.STATE_RINGING && replying) {
            List<String> replies = c.getCannedTextResponses();
            if (replies == null || replies.isEmpty()) {
                replies = java.util.Arrays.asList("Can't talk right now. What's up?", "I'll call you right back.",
                        "I'll call you later.", "Can't talk right now. Call me later?");
            }
            for (final String reply : replies) {
                add(labels, accents, values, actions, reply, Theme.text, "", () -> c.reject(true, reply));
            }
            add(labels, accents, values, actions, "BACK", Theme.hang, "", () -> { replying = false; rows.removeAllViews(); focusIndex = 0; render(); });
        } else if (s == Call.STATE_RINGING) {
            add(labels, accents, values, actions, "ANSWER", Theme.call, "", () -> c.answer(VideoProfile.STATE_AUDIO_ONLY));
            add(labels, accents, values, actions, "REJECT", Theme.hang, "", () -> c.reject(false, null));
            add(labels, accents, values, actions, "REPLY BY SMS", Theme.text, "", () -> {
                silence();
                replying = true;
                rows.removeAllViews();
                focusIndex = 0;
                render();
            });
            if (other != null && Calls.state(other) != Call.STATE_RINGING) {
                add(labels, accents, values, actions, "END & ANSWER", Theme.call, "", () -> {
                    other.disconnect();
                    c.answer(VideoProfile.STATE_AUDIO_ONLY);
                });
            }
            if (!silenced) add(labels, accents, values, actions, "SILENCE", Theme.text, "", this::silence);
        } else if (s == Call.STATE_SELECT_PHONE_ACCOUNT) {
            TelecomManager tm = (TelecomManager) getSystemService(TELECOM_SERVICE);
            int n = 1;
            for (final PhoneAccountHandle h : Calls.accounts(this)) {
                PhoneAccount pa = tm.getPhoneAccount(h);
                String label = pa != null && pa.getLabel() != null ? pa.getLabel().toString() : "SIM";
                add(labels, accents, values, actions, "SIM " + n + "  " + label, Theme.call, "", () -> c.phoneAccountSelected(h, false));
                n++;
            }
            add(labels, accents, values, actions, "CANCEL", Theme.hang, "", c::disconnect);
        } else if (keypad) {
            add(labels, accents, values, actions, "CLOSE KEYPAD", Theme.text, "", () -> { keypad = false; typed = ""; render(); });
            add(labels, accents, values, actions, "END CALL", Theme.hang, "", c::disconnect);
        } else {
            add(labels, accents, values, actions, "MUTE", Theme.text, Calls.muted() ? "ON" : "OFF", () -> { Calls.setMuted(!Calls.muted()); });
            add(labels, accents, values, actions, "AUDIO", Theme.text, Calls.routeLabel(), Calls::cycleRoute);
            if (s == Call.STATE_ACTIVE || s == Call.STATE_HOLDING) {
                if (c.getDetails().can(Call.Details.CAPABILITY_HOLD) || c.getDetails().can(Call.Details.CAPABILITY_SUPPORT_HOLD)) {
                    add(labels, accents, values, actions, "HOLD", Theme.text, s == Call.STATE_HOLDING ? "ON" : "OFF", () -> {
                        if (Calls.state(c) == Call.STATE_HOLDING) c.unhold(); else c.hold();
                    });
                }
            }
            if (other != null && Calls.state(other) == Call.STATE_HOLDING) {
                add(labels, accents, values, actions, "SWAP CALLS", Theme.text, "", other::unhold);
            }
            add(labels, accents, values, actions, "KEYPAD", Theme.text, "", () -> { keypad = true; typed = ""; render(); });
            add(labels, accents, values, actions, "END CALL", Theme.hang, "", c::disconnect);
        }

        // Rebuild only when the set of rows changes, so the cursor does not jump every second.
        String sig = labels.toString() + keypad + silenced;
        if (!sig.equals(builtFor)) {
            View fc = rows.getFocusedChild();
            if (fc != null) focusIndex = rows.indexOfChild(fc);
            focusIndex = Math.min(focusIndex, labels.size() - 1);
            if (!builtFor.isEmpty() && !sig.startsWith(labels.toString())) focusIndex = 0;
            builtFor = sig;
            rows.removeAllViews();
            for (int i = 0; i < labels.size(); i++) {
                final int idx = i;
                String num = labels.size() > 9 ? "" : String.valueOf(i + 1);
                Ui.ActionRow r = new Ui.ActionRow(this, accents.get(i), num, labels.get(i), values.get(i));
                r.setOnClickListener(v -> { focusIndex = idx; actions.get(idx).run(); });
                rows.addView(r, Ui.rowLp());
            }
            View f = rows.getChildAt(Math.max(0, focusIndex));
            if (f != null) f.requestFocus();
        } else {
            for (int i = 0; i < labels.size() && i < rows.getChildCount(); i++) {
                ((Ui.ActionRow) rows.getChildAt(i)).setValue(values.get(i));
            }
        }
        updateState();
        updateHint(s);
    }

    private static void add(ArrayList<String> l, ArrayList<Integer> a, ArrayList<String> v, ArrayList<Runnable> r,
                            String label, int accent, String value, Runnable action) {
        l.add(label);
        a.add(accent);
        v.add(value);
        r.add(action);
    }

    private void updateState() {
        Call call = Calls.primary();
        if (call == null) return;
        int s = Calls.state(call);
        String t;
        int color = Theme.text;
        switch (s) {
            case Call.STATE_RINGING:
                t = silenced ? "RINGER SILENCED" : "INCOMING CALL";
                color = silenced ? Theme.dim : Theme.call;
                break;
            case Call.STATE_DIALING:
            case Call.STATE_CONNECTING:
                t = "CALLING...";
                break;
            case Call.STATE_SELECT_PHONE_ACCOUNT:
                t = "CHOOSE A SIM";
                break;
            case Call.STATE_HOLDING:
                t = "ON HOLD " + elapsed(call);
                color = Theme.dim;
                break;
            case Call.STATE_DISCONNECTING:
            case Call.STATE_DISCONNECTED:
                t = "CALL ENDED";
                color = Theme.hang;
                break;
            default:
                t = elapsed(call);
                color = Theme.call;
        }
        if (keypad && !typed.isEmpty()) t = typed;
        stateView.setText(t);
        stateView.setTextColor(color);
    }

    private String elapsed(Call c) {
        long t = c.getDetails().getConnectTimeMillis();
        if (t <= 0) return "00:00";
        long sec = Math.max(0, (System.currentTimeMillis() - t) / 1000);
        if (sec >= 3600) return String.format(Locale.US, "%d:%02d:%02d", sec / 3600, sec / 60 % 60, sec % 60);
        return String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60);
    }

    private void updateHint(int s) {
        if (s == Call.STATE_RINGING) {
            hint.setText(silenced ? "OK answer  END reject  BACK leave" : "OK answer  END reject  BACK silence");
        } else if (keypad) {
            hint.setText("0-9 * # send tones  BACK close");
        } else {
            hint.setText("OK select  END hang up  BACK leave");
        }
    }

    // ---- keys ----

    private void silence() {
        TelecomManager tm = (TelecomManager) getSystemService(TELECOM_SERVICE);
        try {
            tm.silenceRinger();
        } catch (RuntimeException ignored) {
        }
        silenced = true;
        render();
    }

    /** First press silences a ringing call; the next one (or any press when not ringing) backs out. */
    @Override
    public void onBackPressed() {
        Call call = Calls.primary();
        if (call != null && Calls.isRinging(call) && !silenced) {
            silence();
            return;
        }
        if (replying) {
            replying = false;
            render();
            return;
        }
        if (keypad) {
            keypad = false;
            typed = "";
            render();
            return;
        }
        finish();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        Call call = Calls.primary();
        if (call == null) return super.dispatchKeyEvent(e);
        boolean ringing = Calls.isRinging(call);

        if (keypad && !ringing) {
            char tone = k >= KeyEvent.KEYCODE_0 && k <= KeyEvent.KEYCODE_9 ? (char) ('0' + k - KeyEvent.KEYCODE_0)
                    : k == KeyEvent.KEYCODE_STAR ? '*' : k == KeyEvent.KEYCODE_POUND ? '#' : 0;
            if (tone != 0) {
                if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
                    call.playDtmfTone(tone);
                    typed += tone;
                    updateState();
                } else if (e.getAction() == KeyEvent.ACTION_UP) {
                    call.stopDtmfTone();
                }
                return true;
            }
        }
        if (e.getAction() != KeyEvent.ACTION_DOWN) return super.dispatchKeyEvent(e);
        if (e.getRepeatCount() > 0 && k != KeyEvent.KEYCODE_DPAD_UP && k != KeyEvent.KEYCODE_DPAD_DOWN) return true;

        if (k == KeyEvent.KEYCODE_ENDCALL) {
            if (ringing) call.reject(false, null); else call.disconnect();
            return true;
        }
        if (k == KeyEvent.KEYCODE_CALL && ringing) {
            call.answer(VideoProfile.STATE_AUDIO_ONLY);
            return true;
        }
        if (ringing && (k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            silence();
            return true;
        }
        if (k >= KeyEvent.KEYCODE_1 && k <= KeyEvent.KEYCODE_9) {
            int i = k - KeyEvent.KEYCODE_1;
            if (i < actions.size() && actions.size() <= 9) {
                focusIndex = i;
                actions.get(i).run();
                return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }
}
