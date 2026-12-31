package app.qindialer;

import android.content.Context;
import android.os.PowerManager;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.PhoneAccountHandle;

import java.util.ArrayList;
import java.util.List;

/** The live calls, handed to us by [CallService], and what the screens do with them. */
@SuppressWarnings("deprecation")
final class Calls {
    private Calls() {}

    interface Listener {
        void changed();
    }

    static final ArrayList<Call> calls = new ArrayList<>();
    private static final ArrayList<Listener> listeners = new ArrayList<>();
    static CallService service;
    private static PowerManager.WakeLock proximity;

    private static final Call.Callback CB = new Call.Callback() {
        @Override public void onStateChanged(Call call, int state) { fire(); }
        @Override public void onDetailsChanged(Call call, Call.Details d) { fire(); }
    };

    static void add(Call c) {
        if (!calls.contains(c)) calls.add(c);
        c.registerCallback(CB);
        fire();
    }

    static void remove(Call c) {
        c.unregisterCallback(CB);
        calls.remove(c);
        fire();
    }

    static void addListener(Listener l) { listeners.add(l); }

    static void removeListener(Listener l) { listeners.remove(l); }

    static void fire() {
        for (Listener l : new ArrayList<>(listeners)) l.changed();
        updateProximity();
    }

    static int state(Call c) {
        return c.getState();
    }

    static boolean isRinging(Call c) {
        return state(c) == Call.STATE_RINGING;
    }

    /** The call the screen is about: a ringing one first, then the one in progress. */
    static Call primary() {
        for (Call c : calls) if (isRinging(c)) return c;
        for (Call c : calls) {
            int s = state(c);
            if (s != Call.STATE_HOLDING && s != Call.STATE_DISCONNECTED && s != Call.STATE_DISCONNECTING) return c;
        }
        return calls.isEmpty() ? null : calls.get(0);
    }

    /** Any call other than [not]. */
    static Call other(Call not) {
        for (Call c : calls) if (c != not) return c;
        return null;
    }

    static String number(Call c) {
        if (c.getDetails().getHandle() == null) return null;
        String n = c.getDetails().getHandle().getSchemeSpecificPart();
        return n == null || n.isEmpty() ? null : n;
    }

    static String name(Context ctx, Call c) {
        String n = number(c);
        String saved = n == null ? null : Data.nameFor(ctx, n);
        if (saved != null) return saved;
        CharSequence d = c.getDetails().getCallerDisplayName();
        return d != null && d.length() > 0 ? d.toString() : null;
    }

    // ---- audio ----

    static CallAudioState audio() {
        return service == null ? null : service.getCallAudioState();
    }

    static boolean muted() {
        CallAudioState a = audio();
        return a != null && a.isMuted();
    }

    static void setMuted(boolean m) {
        if (service != null) service.setMuted(m);
    }

    static String routeLabel() {
        CallAudioState a = audio();
        if (a == null) return "EARPIECE";
        switch (a.getRoute()) {
            case CallAudioState.ROUTE_SPEAKER: return "SPEAKER";
            case CallAudioState.ROUTE_BLUETOOTH: return "BLUETOOTH";
            case CallAudioState.ROUTE_WIRED_HEADSET: return "HEADSET";
            default: return "EARPIECE";
        }
    }

    /** Earpiece -> speaker -> Bluetooth (if one is connected) -> earpiece. */
    static void cycleRoute() {
        CallAudioState a = audio();
        if (a == null || service == null) return;
        int mask = a.getSupportedRouteMask();
        int[] order = {CallAudioState.ROUTE_EARPIECE | CallAudioState.ROUTE_WIRED_HEADSET,
                CallAudioState.ROUTE_SPEAKER, CallAudioState.ROUTE_BLUETOOTH};
        int cur = 0;
        for (int i = 0; i < order.length; i++) if ((order[i] & a.getRoute()) != 0) cur = i;
        for (int step = 1; step <= order.length; step++) {
            int group = order[(cur + step) % order.length] & mask;
            if (group == 0) continue;
            service.setAudioRoute((group & CallAudioState.ROUTE_WIRED_HEADSET) != 0
                    ? CallAudioState.ROUTE_WIRED_HEADSET : group);
            return;
        }
    }

    // ---- proximity: screen off against the cheek ----

    private static void updateProximity() {
        if (service == null) return;
        boolean want = false;
        CallAudioState a = audio();
        boolean ear = a == null || a.getRoute() == CallAudioState.ROUTE_EARPIECE;
        for (Call c : calls) {
            int s = state(c);
            if (s == Call.STATE_ACTIVE || s == Call.STATE_DIALING || s == Call.STATE_CONNECTING
                    || s == Call.STATE_HOLDING) want = true;
        }
        want &= ear;
        try {
            if (proximity == null) {
                PowerManager pm = (PowerManager) service.getSystemService(Context.POWER_SERVICE);
                if (!pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) return;
                proximity = pm.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "dialer:proximity");
                proximity.setReferenceCounted(false);
            }
            if (want && !proximity.isHeld()) proximity.acquire(4 * 60 * 60 * 1000L);
            if (!want && proximity.isHeld()) proximity.release();
        } catch (RuntimeException ignored) {
        }
    }

    static List<PhoneAccountHandle> accounts(Context c) {
        try {
            android.telecom.TelecomManager tm = (android.telecom.TelecomManager) c.getSystemService(Context.TELECOM_SERVICE);
            List<PhoneAccountHandle> l = tm.getCallCapablePhoneAccounts();
            return l == null ? new ArrayList<PhoneAccountHandle>() : l;
        } catch (RuntimeException e) {
            return new ArrayList<>();
        }
    }

    /**
     * The F21 Pro's green key arrives as "OK" (DPAD_CENTER, scan code 28; the real OK key is scan
     * code 353). Turns it into the call key it is.
     */
    static android.view.KeyEvent greenKey(android.view.KeyEvent e) {
        if (e.getKeyCode() != android.view.KeyEvent.KEYCODE_DPAD_CENTER || e.getScanCode() != 28) return e;
        return new android.view.KeyEvent(e.getDownTime(), e.getEventTime(), e.getAction(),
                android.view.KeyEvent.KEYCODE_CALL, e.getRepeatCount(), e.getMetaState(), e.getDeviceId(),
                e.getScanCode(), e.getFlags(), e.getSource());
    }
}
