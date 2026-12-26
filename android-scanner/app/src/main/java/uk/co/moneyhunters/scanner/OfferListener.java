package uk.co.moneyhunters.scanner;

import android.app.Notification;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.time.LocalDate;

/** Looks only at notifications from apps the user ticked. The text is never stored. */
public class OfferListener extends NotificationListenerService {
    static final String TEST_CHANNEL = "demo";

    @Override public void onNotificationPosted(StatusBarNotification n) {
        String pkg = n.getPackageName();
        boolean test = pkg.equals(getPackageName()) && TEST_CHANNEL.equals(n.getNotification().getChannelId());
        if (Store.prefs(this).getBoolean("paused", false)) return;
        if (!test && !Store.watched(this).contains(pkg)) return;
        Bundle x = n.getNotification().extras;
        StringBuilder text = new StringBuilder();
        for (String k : new String[]{Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT}) {
            CharSequence v = x.getCharSequence(k);
            if (v != null && text.indexOf(v.toString()) < 0) text.append(v).append(". ");
        }
        Store.prefs(this).edit().putInt("checked", Store.prefs(this).getInt("checked", 0) + 1).apply();
        Offer o = Parser.fromNotification(text.toString(), LocalDate.now());
        if (o == null) return;
        o.sourcePackage = pkg;
        o.sourceMethod = "NOTIFICATION";
        o.demo = test;
        try {
            PackageManager pm = getPackageManager();
            o.issuer = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) { o.issuer = pkg; }
        Store.add(this, o);
    }
}
