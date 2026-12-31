package app.qindialer;

import android.app.Activity;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.telecom.Call;
import android.telecom.CallAudioState;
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
    /** Whether this screen has come up for the current call. */
    static boolean appeared;

    private SensorManager sensors;
    private Sensor proximity;
    private View cover;          // black, over everything, while the front sensor is covered
    private boolean near;
    private final SensorEventListener sensorListener = new SensorEventListener() {
        @Override public void onSensorChanged(SensorEvent e) {
            near = e.values[0] < Math.min(e.sensor.getMaximumRange(), 5f);
            updateCover();
        }

        @Override public void onAccuracyChanged(Sensor s, int accuracy) {}
    };
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView nameView, tagsView, spamView, numberView, stateView, hintView;
    private View rule;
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
        // Full screen, so the layout has the whole 480x640 to sit in.
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_FULLSCREEN);
        Theme.bars(getWindow());

        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Theme.surface);
        root.setPadding(Theme.px(14), Theme.px(71), Theme.px(14), Theme.px(8));

        nameView = Ui.text(this, "", 38, Theme.text);
        tagsView = Ui.text(this, "", 18, Theme.dim);
        tagsView.setPadding(0, Theme.px(8), 0, 0);
        tagsView.setVisibility(View.GONE);
        spamView = Ui.text(this, "SPAM", 27, Theme.red);
        spamView.setPadding(0, Theme.px(12), 0, 0);
        numberView = Ui.text(this, "", 18, Theme.dim);
        numberView.setPadding(0, Theme.px(8), 0, 0);
        stateView = Ui.text(this, "", 27, Theme.dim);
        stateView.setTypeface(Theme.regular);
        stateView.setPadding(0, Theme.px(25), 0, Theme.px(40));
        for (TextView t : new TextView[]{nameView, tagsView, spamView, numberView, stateView}) {
            t.setGravity(Gravity.CENTER);
            root.addView(t);
        }

        scroll = new ScrollView(this);
        rows = Ui.column(this);
        rows.setClipChildren(false);
        scroll.setClipChildren(false);
        scroll.addView(rows);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        // A hairline, then the keys that matter on this screen.
        rule = new View(this);
        rule.setBackgroundColor(Theme.cardHi);
        LinearLayout.LayoutParams rp = Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Theme.px(2)));
        rp.setMargins(Theme.px(20), Theme.px(4), Theme.px(20), 0);
        root.addView(rule, rp);
        hintView = Ui.text(this, "", 19, Theme.dim);
        hintView.setGravity(Gravity.CENTER);
        hintView.setPadding(0, Theme.px(18), 0, Theme.px(14));
        root.addView(hintView);
        setContentView(root);

        cover = new View(this);
        cover.setBackgroundColor(0xFF000000);
        cover.setClickable(true);      // swallows touches from a cheek or ear
        cover.setVisibility(View.GONE);
        addContentView(cover, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        sensors = (SensorManager) getSystemService(SENSOR_SERVICE);
        proximity = sensors.getDefaultSensor(Sensor.TYPE_PROXIMITY);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Calls.addListener(listener);
        handler.post(tick);
        appeared = true;
        if (proximity != null) sensors.registerListener(sensorListener, proximity, SensorManager.SENSOR_DELAY_NORMAL);
        Notif.banner = false;
        if (Calls.primary() != null) Notif.update(this);
        Calls.fire();                  // also takes the proximity screen-off lock
        render();
    }

    @Override
    protected void onPause() {
        super.onPause();
        Calls.removeListener(listener);
        handler.removeCallbacks(tick);
        sensors.unregisterListener(sensorListener);
        near = false;
        updateCover();
    }

    /** Dark screen, lowest backlight and no system bars while held to the ear. */
    private void updateCover() {
        Call call = Calls.primary();
        CallAudioState audio = Calls.audio();
        boolean on = near && call != null && !Calls.isRinging(call)
                && (audio == null || audio.getRoute() == CallAudioState.ROUTE_EARPIECE);
        if (on == (cover.getVisibility() == View.VISIBLE)) return;
        cover.setVisibility(on ? View.VISIBLE : View.GONE);
        WindowManager.LayoutParams p = getWindow().getAttributes();
        p.screenBrightness = on ? 0f : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        getWindow().setAttributes(p);
        getWindow().getDecorView().setSystemUiVisibility(on ? View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY : 0);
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
        String tags = Data.tagsFor(this, number);
        tagsView.setText(tags);
        tagsView.setVisibility(tags != null ? View.VISIBLE : View.GONE);
        spamView.setVisibility(Spam.is(this, number) ? View.VISIBLE : View.GONE);
        numberView.setText(Calls.calls.size() > 1 ? Calls.calls.size() + " calls" : "");
        numberView.setVisibility(Calls.calls.size() > 1 ? View.VISIBLE : View.GONE);

        ArrayList<String> labels = new ArrayList<>();
        ArrayList<String> values = new ArrayList<>();
        actions.clear();
        final int s = Calls.state(call);
        final Call other = Calls.other(call);
        final Call c = call;

        if (s == Call.STATE_RINGING && replying) {
            for (final String reply : Prefs.replies(this)) {
                add(labels, values, reply, "", () -> c.reject(true, reply));
            }
            add(labels, values, "Back", "", () -> { replying = false; rows.removeAllViews(); focusIndex = 0; render(); });
        } else if (s == Call.STATE_RINGING) {
            add(labels, values, "Answer", "", () -> c.answer(VideoProfile.STATE_AUDIO_ONLY));
            add(labels, values, "Reject", "", () -> c.reject(false, null));
            add(labels, values, "Reply by SMS", "", () -> {
                silence();
                replying = true;
                rows.removeAllViews();
                focusIndex = 0;
                render();
            });
            if (other != null && Calls.state(other) != Call.STATE_RINGING) {
                add(labels, values, "End & answer", "", () -> {
                    other.disconnect();
                    c.answer(VideoProfile.STATE_AUDIO_ONLY);
                });
            }
            if (!silenced) add(labels, values, "Silence", "", this::silence);
        } else if (s == Call.STATE_SELECT_PHONE_ACCOUNT) {
            TelecomManager tm = (TelecomManager) getSystemService(TELECOM_SERVICE);
            int n = 1;
            for (final PhoneAccountHandle h : Calls.accounts(this)) {
                PhoneAccount pa = tm.getPhoneAccount(h);
                String label = pa != null && pa.getLabel() != null ? pa.getLabel().toString() : "SIM";
                add(labels, values, "SIM " + n + "  " + label, "", () -> c.phoneAccountSelected(h, false));
                n++;
            }
            add(labels, values, "Cancel", "", c::disconnect);
        } else if (keypad) {
            add(labels, values, "Close keypad", "", () -> { keypad = false; typed = ""; render(); });
            add(labels, values, "End call", "", c::disconnect);
        } else {
            add(labels, values, "Mute", Calls.muted() ? "on" : "off", () -> Calls.setMuted(!Calls.muted()));
            add(labels, values, "Speaker", Calls.routeLabel().toLowerCase(Locale.US), Calls::cycleRoute);
            add(labels, values, "Keypad", "", () -> { keypad = true; typed = ""; render(); });
            add(labels, values, "End call", "", c::disconnect);
            // Extras go after the four fixed rows, so their numbers never move.
            if ((s == Call.STATE_ACTIVE || s == Call.STATE_HOLDING)
                    && (c.getDetails().can(Call.Details.CAPABILITY_HOLD)
                    || c.getDetails().can(Call.Details.CAPABILITY_SUPPORT_HOLD))) {
                add(labels, values, "Hold", s == Call.STATE_HOLDING ? "on" : "off", () -> {
                    if (Calls.state(c) == Call.STATE_HOLDING) c.unhold(); else c.hold();
                });
            }
            if (other != null && Calls.state(other) == Call.STATE_HOLDING) {
                add(labels, values, "Swap calls", "", other::unhold);
            }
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
                // With the keypad open the number keys send tones, so its rows are not numbered.
                String num = keypad || labels.size() > 9 ? "" : String.valueOf(i + 1);
                Ui.ActionRow r = new Ui.ActionRow(this, num, labels.get(i), values.get(i));
                if (s == Call.STATE_RINGING && !replying) {
                    if (labels.get(i).equals("Answer")) r.setAccent(Theme.green);
                    if (labels.get(i).equals("Reject")) r.setAccent(Theme.red);
                }
                r.setOnClickListener(v -> { focusIndex = idx; actions.get(idx).run(); });
                rows.addView(r, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            View f = rows.getChildAt(Math.max(0, focusIndex));
            if (f != null) f.requestFocus();
        } else {
            for (int i = 0; i < labels.size() && i < rows.getChildCount(); i++) {
                ((Ui.ActionRow) rows.getChildAt(i)).setValue(values.get(i));
            }
        }
        boolean hints = !Prefs.on(this, Prefs.HIDE_HINT);
        rule.setVisibility(hints ? View.VISIBLE : View.GONE);
        hintView.setVisibility(hints ? View.VISIBLE : View.GONE);
        if (s == Call.STATE_RINGING) {
            hintView.setText(replying ? "ok send \u00B7 end reject" : "ok select \u00B7 call answer \u00B7 end reject");
        } else if (s == Call.STATE_SELECT_PHONE_ACCOUNT) {
            hintView.setText("ok select \u00B7 end cancel");
        } else {
            hintView.setText(keypad ? "keys send tones \u00B7 end" : "ok toggle \u00B7 3 keypad \u00B7 end");
        }
        updateState();
        updateCover();
    }

    private void add(ArrayList<String> l, ArrayList<String> v, String label, String value, Runnable action) {
        l.add(label);
        v.add(value);
        actions.add(action);
    }

    private void updateState() {
        Call call = Calls.primary();
        if (call == null) return;
        int s = Calls.state(call);
        String t;
        switch (s) {
            case Call.STATE_RINGING:
                t = silenced ? "Ringer silenced" : "Incoming call";
                break;
            case Call.STATE_DIALING:
            case Call.STATE_CONNECTING:
                t = "Calling...";
                break;
            case Call.STATE_SELECT_PHONE_ACCOUNT:
                t = "Choose a SIM";
                break;
            case Call.STATE_HOLDING:
                t = "On hold " + elapsed(call);
                break;
            case Call.STATE_DISCONNECTING:
            case Call.STATE_DISCONNECTED:
                t = "Call ended";
                break;
            default:
                t = elapsed(call);
        }
        if (keypad && !typed.isEmpty()) t = typed;
        stateView.setText(t);
    }

    private String elapsed(Call c) {
        long t = c.getDetails().getConnectTimeMillis();
        if (t <= 0) return "00:00";
        long sec = Math.max(0, (System.currentTimeMillis() - t) / 1000);
        if (sec >= 3600) return String.format(Locale.US, "%d:%02d:%02d", sec / 3600, sec / 60 % 60, sec % 60);
        return String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60);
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
        e = Calls.greenKey(e);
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
