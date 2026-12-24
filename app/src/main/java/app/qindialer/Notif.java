package app.qindialer;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.telecom.Call;

/** The incoming-call and ongoing-call notifications: the way back to a call you backed out of. */
@SuppressWarnings("deprecation")
final class Notif {
    private Notif() {}

    static final String ACT_ANSWER = "app.qindialer.ANSWER";
    static final String ACT_DECLINE = "app.qindialer.DECLINE";
    static final String ACT_HANGUP = "app.qindialer.HANGUP";
    private static final int ID = 1;
    private static final String INCOMING = "incoming", ONGOING = "ongoing";

    static void channels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel in = new NotificationChannel(INCOMING, "Incoming calls", NotificationManager.IMPORTANCE_HIGH);
        in.setSound(null, null); // the system plays the ringtone
        in.enableVibration(false);
        nm.createNotificationChannel(in);
        nm.createNotificationChannel(new NotificationChannel(ONGOING, "Ongoing call", NotificationManager.IMPORTANCE_LOW));
    }

    static void update(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        Call call = Calls.primary();
        if (call == null) {
            nm.cancel(ID);
            return;
        }
        String number = Calls.number(call);
        String name = Calls.name(c, call);
        String title = name != null ? name : Data.pretty(number);
        PendingIntent open = PendingIntent.getActivity(c, 0,
                new Intent(c, CallActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b;
        if (Calls.isRinging(call)) {
            b = new Notification.Builder(c, INCOMING)
                    .setContentText("Incoming call")
                    .setFullScreenIntent(open, true)
                    .addAction(new Notification.Action.Builder(0, "Answer", act(c, ACT_ANSWER)).build())
                    .addAction(new Notification.Action.Builder(0, "Decline", act(c, ACT_DECLINE)).build());
        } else {
            b = new Notification.Builder(c, ONGOING)
                    .setContentText("Ongoing call")
                    .addAction(new Notification.Action.Builder(0, "Hang up", act(c, ACT_HANGUP)).build());
            long t = call.getDetails().getConnectTimeMillis();
            if (t > 0) b.setWhen(t).setUsesChronometer(true);
        }
        b.setContentTitle(title)
                .setSmallIcon(android.R.drawable.sym_action_call)
                .setColor(Theme.call)
                .setCategory(Notification.CATEGORY_CALL)
                .setOngoing(true)
                .setContentIntent(open);
        nm.notify(ID, b.build());
    }

    private static PendingIntent act(Context c, String action) {
        return PendingIntent.getBroadcast(c, action.hashCode(),
                new Intent(c, ActionReceiver.class).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
