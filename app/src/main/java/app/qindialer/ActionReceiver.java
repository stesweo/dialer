package app.qindialer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.telecom.Call;
import android.telecom.VideoProfile;

/** Answer / Decline / Hang up buttons on the notifications. */
public class ActionReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Call call = Calls.primary();
        if (call == null || i.getAction() == null) return;
        switch (i.getAction()) {
            case Notif.ACT_ANSWER:
                call.answer(VideoProfile.STATE_AUDIO_ONLY);
                c.startActivity(new Intent(c, CallActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                break;
            case Notif.ACT_DECLINE:
                call.reject(false, null);
                break;
            case Notif.ACT_HANGUP:
                call.disconnect();
                break;
            default:
        }
    }
}
