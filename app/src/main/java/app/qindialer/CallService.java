package app.qindialer;

import android.content.Intent;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.InCallService;

/** Telecom's way into the app. Bound by the system only while this app is the default phone app. */
@SuppressWarnings("deprecation")
public class CallService extends InCallService {
    private InCall inCall;
    private final Calls.Listener notifier = new Calls.Listener() {
        @Override public void changed() {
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
        Calls.removeListener(notifier);
        inCall.stop();
        if (Calls.service == this) Calls.service = null;
        Notif.update(this);
        super.onDestroy();
    }

    @Override
    public void onCallAdded(Call call) {
        Calls.add(call);
        showScreen();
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
