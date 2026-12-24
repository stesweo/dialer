package app.qindialer;

import android.app.NotificationManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.telecom.Call;

import java.util.HashMap;

/** The "During calls" settings: vibrations, and do not disturb while a call is connected. */
@SuppressWarnings("deprecation")
final class InCall {
    private final Context c;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final HashMap<Call, Integer> states = new HashMap<>();
    private int oldFilter;          // 0: we have not changed do not disturb

    private final Runnable at45 = new Runnable() {
        @Override public void run() {
            buzz(200);
            handler.postDelayed(this, 60000);
        }
    };

    InCall(Context c) {
        this.c = c;
    }

    /** Call after any change to the calls. */
    void update() {
        Call active = null;
        for (Call call : Calls.calls) {
            int now = call.getState();
            Integer old = states.put(call, now);
            if (old == null && now == Call.STATE_RINGING && Calls.calls.size() > 1) {
                if (Prefs.on(c, Prefs.VIB_WAITING)) buzz(400);
            }
            if (old != null && old != now) {
                if (now == Call.STATE_ACTIVE && (old == Call.STATE_DIALING || old == Call.STATE_CONNECTING)
                        && Prefs.on(c, Prefs.VIB_ANSWERED)) buzz(100);
                if (now == Call.STATE_DISCONNECTED && (old == Call.STATE_ACTIVE || old == Call.STATE_HOLDING
                        || old == Call.STATE_DISCONNECTING) && Prefs.on(c, Prefs.VIB_HANGUP)) buzz(100);
            }
            if (now == Call.STATE_ACTIVE) active = call;
        }
        states.keySet().retainAll(Calls.calls);

        handler.removeCallbacks(at45);
        if (active != null && Prefs.on(c, Prefs.VIB_45)) {
            long since = active.getDetails().getConnectTimeMillis();
            if (since > 0) {
                long into = (System.currentTimeMillis() - since) % 60000;
                handler.postDelayed(at45, (45000 - into + 60000) % 60000);
            }
        }
        quiet(active != null || (oldFilter != 0 && !Calls.calls.isEmpty()));
    }

    void stop() {
        handler.removeCallbacks(at45);
        quiet(false);
    }

    private void quiet(boolean want) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        try {
            if (want && oldFilter == 0 && Prefs.on(c, Prefs.DND) && nm.isNotificationPolicyAccessGranted()
                    && nm.getCurrentInterruptionFilter() == NotificationManager.INTERRUPTION_FILTER_ALL) {
                oldFilter = nm.getCurrentInterruptionFilter();
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
            } else if (!want && oldFilter != 0) {
                nm.setInterruptionFilter(oldFilter);
                oldFilter = 0;
            }
        } catch (RuntimeException ignored) {
        }
    }

    private void buzz(long ms) {
        Vibrator v = c.getSystemService(Vibrator.class);
        if (v != null) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
    }
}
