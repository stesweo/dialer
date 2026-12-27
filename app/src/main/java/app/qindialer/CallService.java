package app.qindialer;

import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.InCallService;

/** Telecom's way into the app. Bound by the system only while this app is the default phone app. */
@SuppressWarnings("deprecation")
public class CallService extends InCallService {
    private InCall inCall;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable screenCheck = () -> {
        Call call = Calls.primary();
        if (!CallActivity.appeared && call != null && Calls.isRinging(call)) {
            Notif.banner = true;
            Notif.update(this);
        }
    };
    private final Calls.Listener notifier = new Calls.Listener() {
        @Override public void changed() {
            // The name can arrive after the call does.
            for (Call call : Calls.calls) Names.remember(CallService.this, call);
            Notif.update(CallService.this);
            inCall.update();
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        Calls.service = this;
        Notif.channels(this);
        inCall = new InCall(this);
        Calls.addListener(notifier);
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(screenCheck);
        Calls.removeListener(notifier);
        inCall.stop();
        if (Calls.service == this) Calls.service = null;
        Notif.update(this);
        super.onDestroy();
    }

    @Override
    public void onCallAdded(Call call) {
        CallActivity.appeared = false;
        Notif.banner = false;
        Calls.add(call);
        showScreen();
        handler.removeCallbacks(screenCheck);
        handler.postDelayed(screenCheck, 2000);
    }

    @Override
    public void onCallRemoved(Call call) {
        Calls.remove(call);
    }

    @Override
    public void onCallAudioStateChanged(CallAudioState state) {
        Calls.fire();
    }

    @Override
    public void onBringToForeground(boolean showDialpad) {
        showScreen();
    }

    private void showScreen() {
        startActivity(new Intent(this, CallActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
}
