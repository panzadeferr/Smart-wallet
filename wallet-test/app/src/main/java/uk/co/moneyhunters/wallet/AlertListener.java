package uk.co.moneyhunters.wallet;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/** Looks only at Google payment alerts. Keeps the last one in memory; nothing is written to disk. */
public class AlertListener extends NotificationListenerService {
    static volatile String last = "";
    static volatile boolean connected = false;
    static volatile Runnable changed;

    @Override public void onListenerConnected() {
        connected = true;
        StatusBarNotification[] now = getActiveNotifications();
        if (now != null) for (StatusBarNotification n : now) read(n);
        tell();
    }

    @Override public void onListenerDisconnected() { connected = false; tell(); }

    @Override public void onNotificationPosted(StatusBarNotification n) { read(n); }

    private void read(StatusBarNotification n) {
        String pkg = n.getPackageName();
        if (!Alert.WALLET.equals(pkg) && !Alert.PLAY.equals(pkg)) return;
        if ((n.getNotification().flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        Bundle e = n.getNotification().extras;
        String title = str(e.getCharSequence(Notification.EXTRA_TITLE));
        String text = str(e.getCharSequence(Notification.EXTRA_BIG_TEXT));
        if (text.isEmpty()) text = str(e.getCharSequence(Notification.EXTRA_TEXT));
        if (!Alert.wanted(pkg, title, text)) return;
        last = Alert.describe(title, text);
        tell();
    }

    private static String str(CharSequence c) { return c == null ? "" : c.toString(); }

    private static void tell() { Runnable r = changed; if (r != null) r.run(); }
}
