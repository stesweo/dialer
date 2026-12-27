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
import android.view.MotionEvent;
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
    private TextView nameView, tagsView, spamView, numberView, stateView;
    private LinearLayout rows;
    private ScrollView scroll;
    private Avatar avatar;
    private final ArrayList<View> buttons = new ArrayList<>();   // in the order of [actions]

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
        root.setPadding(Theme.px(14), Theme.px(22), Theme.px(14), Theme.px(10));

        avatar = new Avatar(this, 108);
        LinearLayout.LayoutParams ap = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ap.gravity = Gravity.CENTER_HORIZONTAL;
        ap.bottomMargin = Theme.px(14);
        root.addView(avatar, ap);
        nameView = Ui.text(this, "", 36, Theme.text);
        Ui.oneLine(nameView);
        tagsView = Ui.text(this, "", 17, Theme.dim);
        tagsView.setPadding(0, Theme.px(6), 0, 0);
        tagsView.setVisibility(View.GONE);
        spamView = Ui.text(this, "Spam", 21, Theme.red);
        spamView.setPadding(0, Theme.px(7), 0, 0);
        numberView = Ui.text(this, "", 16, Theme.dim);
        numberView.setPadding(0, Theme.px(6), 0, 0);
        stateView = Ui.text(this, "", 22, Theme.dim);
        stateView.setTypeface(Theme.regular);
        stateView.setPadding(0, Theme.px(9), 0, Theme.px(6));
        for (TextView t : new TextView[]{nameView, tagsView, spamView, numberView, stateView}) {
            t.setGravity(Gravity.CENTER);
            root.addView(t, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // The buttons sit at the bottom of whatever room is left.
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        rows = Ui.column(this);
        rows.setGravity(Gravity.BOTTOM);
        scroll.addView(rows);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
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
            add(labels, values, "Back", "", () -> { replying = false; builtFor = ""; buttons.clear(); focusIndex = 0; render(); });
        } else if (s == Call.STATE_RINGING) {
            add(labels, values, "Answer", "", () -> c.answer(VideoProfile.STATE_AUDIO_ONLY));
            add(labels, values, "Reject", "", () -> c.reject(false, null));
            add(labels, values, "Reply by SMS", "", () -> {
                silence();
                replying = true;
                builtFor = "";
                buttons.clear();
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

        avatar.setName(name);
        avatar.setVisibility(keypad || replying || s == Call.STATE_SELECT_PHONE_ACCOUNT ? View.GONE : View.VISIBLE);
        boolean list = (s == Call.STATE_RINGING && replying) || s == Call.STATE_SELECT_PHONE_ACCOUNT;

        // Rebuild only when the set of buttons changes, so the cursor does not jump every second.
        String sig = labels.toString() + keypad + silenced;
        if (!sig.equals(builtFor)) {
            for (int i = 0; i < buttons.size(); i++) if (buttons.get(i).isFocused()) focusIndex = i;
            focusIndex = Math.min(focusIndex, labels.size() - 1);
            if (!builtFor.isEmpty() && !sig.startsWith(labels.toString())) focusIndex = 0;
            builtFor = sig;
            rows.removeAllViews();
            buttons.clear();
            for (int i = 0; i < labels.size(); i++) buttons.add(null);
            // With the keypad open the number keys send tones, so nothing is numbered.
            boolean numbered = !keypad && labels.size() <= 9;
            if (list) {
                for (int i = 0; i < labels.size(); i++) {
                    Ui.ActionRow r = new Ui.ActionRow(this, numbered ? String.valueOf(i + 1) : "",
                            labels.get(i), values.get(i));
                    boolean first = i == 0, last = i == labels.size() - 1;
                    LinearLayout holder = Ui.column(this);
                    holder.setBackground(new Group(first, last, Theme.card, Theme.px(18), Theme.px(16)));
                    holder.addView(r, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                    rows.addView(holder, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                    place(i, r);
                }
            } else {
                if (keypad) rows.addView(keypadView(call));
                ArrayList<Integer> upper = new ArrayList<>(), lower = new ArrayList<>();
                for (int i = 0; i < labels.size(); i++) {
                    String l = labels.get(i);
                    if (s == Call.STATE_RINGING) {
                        (l.equals("Answer") || l.equals("Reject") ? lower : upper).add(i);
                    } else if (!l.equals("End call")) {
                        upper.add(i);
                    }
                }
                if (s == Call.STATE_RINGING) {
                    // Reject on the left, answer on the right.
                    java.util.Collections.swap(lower, 0, 1);
                    buttonRow(upper, labels, numbered);
                    buttonRow(lower, labels, numbered);
                } else {
                    int end = labels.indexOf("End call");
                    if (end >= 0) upper.add(end);
                    for (int from = 0; from < upper.size(); from += 3) {
                        buttonRow(new ArrayList<>(upper.subList(from, Math.min(from + 3, upper.size()))),
                                labels, numbered);
                    }
                }
            }
            View f = buttons.get(Math.max(0, focusIndex));
            if (f != null) f.requestFocus();
        }
        for (int i = 0; i < labels.size() && i < buttons.size(); i++) {
            View b = buttons.get(i);
            if (b instanceof Ui.ActionRow) {
                ((Ui.ActionRow) b).setValue(values.get(i));
            } else if (b instanceof Ui.RoundButton) {
                // Mute and Hold light up when on, and Speaker when sound is not at the ear.
                String v = values.get(i);
                ((Ui.RoundButton) b).setOn(v.equals("on") || v.equals("speaker") || v.equals("bluetooth"));
            }
        }
        updateState();
        updateCover();
    }

    private void place(int index, View v) {
        v.setOnClickListener(x -> { focusIndex = index; actions.get(index).run(); });
        buttons.set(index, v);
    }

    private void buttonRow(ArrayList<Integer> which, ArrayList<String> labels, boolean numbered) {
        if (which.isEmpty()) return;
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        for (int i : which) {
            String l = labels.get(i);
            int icon = l.equals("Answer") || l.equals("End & answer") ? R.drawable.act_answer
                    : l.equals("Reject") || l.equals("End call") ? R.drawable.act_end
                    : l.equals("Mute") ? R.drawable.act_mute
                    : l.equals("Speaker") ? R.drawable.act_speaker
                    : l.equals("Keypad") || l.equals("Close keypad") ? R.drawable.ic_dialpad
                    : l.equals("Hold") ? R.drawable.act_hold
                    : l.equals("Swap calls") ? R.drawable.act_swap
                    : l.equals("Silence") ? R.drawable.act_silence : R.drawable.act_message;
            int fill = icon == R.drawable.act_answer ? Theme.green : icon == R.drawable.act_end ? Theme.red : 0;
            String shown = l.equals("Reply by SMS") ? "Message" : l.equals("Close keypad") ? "Hide keypad" : l;
            Ui.RoundButton b = new Ui.RoundButton(this, icon, numbered ? String.valueOf(i + 1) : "", shown, fill);
            row.addView(b, Ui.lp(Theme.px(142), ViewGroup.LayoutParams.WRAP_CONTENT));
            place(i, b);
        }
        rows.addView(row, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    /** Round keys that send tones; the phone's own keys do the same, so these are for touch. */
    private View keypadView(final Call call) {
        LinearLayout pad = Ui.column(this);
        String keys = "123456789*0#";
        for (int r = 0; r < 4; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER);
            for (int col = 0; col < 3; col++) {
                final char tone = keys.charAt(r * 3 + col);
                TextView k = Ui.text(this, String.valueOf(tone), 30, Theme.text);
                k.setGravity(Gravity.CENTER);
                k.setBackground(new Frame(Theme.card, 0, 0, Theme.px(34)));
                k.setOnTouchListener((v, e) -> {
                    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                        call.playDtmfTone(tone);
                        typed += tone;
                        updateState();
                        v.setAlpha(0.5f);
                    } else if (e.getActionMasked() == MotionEvent.ACTION_UP
                            || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                        call.stopDtmfTone();
                        v.setAlpha(1f);
                    }
                    return true;
                });
                LinearLayout.LayoutParams lp = Ui.lp(Theme.px(68), Theme.px(68));
                lp.setMargins(Theme.px(22), Theme.px(3), Theme.px(22), Theme.px(3));
                row.addView(k, lp);
            }
            pad.addView(row);
        }
        return pad;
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
