package uk.co.moneyhunters.reader;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Reads text from the apps the user chose, keeps offer fields only. It never taps, types or scrolls. */
public class ReaderService extends AccessibilityService {
    static ReaderService instance;
    /** Shape of the last offer-like screen with every number hidden. Held in memory only. */
    static String report = "", status = "";
    private static final Pattern ACCOUNT_SCREEN = Pattern.compile("available balance|sort code|account number", Pattern.CASE_INSENSITIVE);
    private static final long NEW_VISIT_MS = 2 * 60 * 1000;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Set<String> added = new HashSet<>(), again = new HashSet<>();
    private boolean pending, unlocked;
    private String reading = "", lastApp = "";
    private AccessibilityNodeInfo lastSource;
    private int textSeen, retries;
    private long lastEvent;

    @Override protected void onServiceConnected() { instance = this; apply(); note("connectedAt", System.currentTimeMillis()); }

    /** Counts and short results for the check screen. Saved, so they survive the phone closing the app. No screen text. */
    private void note(String key, long value) { Store.prefs(this).edit().putLong(key, value).apply(); }
    private void count(String key) { note(key, Store.prefs(this).getLong(key, 0) + 1); }
    private void result(String s) { status = s; Store.prefs(this).edit().putString("lastResult", s).apply(); }
    @Override public boolean onUnbind(Intent i) { instance = null; main.removeCallbacksAndMessages(null); return false; }
    @Override public void onInterrupt() { }

    /** Android only sends screens from the packages named here. */
    void apply() {
        AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) return;
        Set<String> apps = Store.apps(this);
        // our own screen is included only to prove the reader is running
        Set<String> wanted = new HashSet<>(apps);
        wanted.add(getPackageName());
        info.packageNames = wanted.toArray(new String[0]);
        setServiceInfo(info);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getPackageName() == null) return;
        if (getPackageName().contentEquals(e.getPackageName())) { note("aliveAt", System.currentTimeMillis()); return; }
        if (Store.paused(this) || !Store.apps(this).contains(e.getPackageName().toString())) return;
        count("events");
        lastApp = e.getPackageName().toString();
        count("sig:" + lastApp);
        AccessibilityNodeInfo source = e.getSource();
        if (source != null) lastSource = source;
        note("eventAt", System.currentTimeMillis());
        long now = SystemClock.elapsedRealtime();
        if (now - lastEvent > NEW_VISIT_MS) { added.clear(); again.clear(); unlocked = false; }
        lastEvent = now;
        retries = 0;
        if (!pending) { pending = true; main.postDelayed(this::read, 500); }
    }

    private static final class Screen {
        final List<Parser.Word> words = new ArrayList<>();
        final StringBuilder text = new StringBuilder(), shape = new StringBuilder();
        boolean password;
        int count;
    }

    private static String visible(String t) {
        StringBuilder out = new StringBuilder();
        for (char c : t.toCharArray())
            if (c < 127 || c == '£') out.append(c); else out.append(String.format(Locale.UK, "{%04x}", (int) c));
        return out.toString();
    }

    private void walk(AccessibilityNodeInfo n, int depth, Screen s) {
        if (n == null || depth > 60 || s.count++ > 3000) return;
        if (n.isPassword()) { s.password = true; return; }
        CharSequence t = n.getText(), d = n.getContentDescription();
        String value = t != null && t.length() > 0 ? t.toString() : d != null ? d.toString() : "";
        // a box the user types in is never read
        if (n.isEditable()) value = "";
        if (n.isVisibleToUser() && !value.trim().isEmpty() && value.length() < 400) {
            Rect r = new Rect();
            n.getBoundsInScreen(r);
            s.words.add(new Parser.Word(value.trim(), r.left, r.top, r.right, r.bottom));
            s.text.append(value).append('\n');
            String cls = String.valueOf(n.getClassName());
            s.shape.append(depth).append(' ').append(cls.substring(cls.lastIndexOf('.') + 1)).append(' ').append(r.toShortString())
                    .append(t != null && t.length() > 0 ? " text: " : " label: ")
                    .append(visible(value.replaceAll("\\S+@\\S+", "(email)").replaceAll("\\d", "#").replace("\n", " / "))).append('\n');
        }
        for (int i = 0; i < n.getChildCount(); i++) walk(n.getChild(i), depth + 1, s);
    }

    private void read() {
        pending = false;
        count("reads");
        textSeen = 0;
        // a failure is shown on the check screen instead of stopping the reader silently
        try { readScreen(); }
        catch (RuntimeException | StackOverflowError e) {
            StringBuilder where = new StringBuilder(e.getClass().getSimpleName());
            for (StackTraceElement at : e.getStackTrace())
                if (at.getClassName().startsWith("uk.co.moneyhunters")) { where.append(" at ").append(at.getFileName()).append(':').append(at.getLineNumber()); break; }
            result("Reading failed: " + where);
            trace("FAILED " + where);
        }
        // some apps fill the page after telling us it changed, so look again a few times while it is still nearly empty
        if (textSeen < 5 && retries < 6 && !pending && !Store.paused(this)) {
            retries++;
            pending = true;
            main.postDelayed(this::read, 1200);
        }
    }

    /** What happened on the last offer screen of each bank. Counts only, no screen text. */
    private void trace(String s) {
        if (reading.isEmpty()) return;
        String time = new java.text.SimpleDateFormat("HH:mm:ss", Locale.UK).format(new java.util.Date());
        Store.prefs(this).edit().putString("trace:" + reading, time + " " + s).apply();
    }

    private boolean chosen(AccessibilityNodeInfo n, Set<String> apps) {
        return n != null && n.getPackageName() != null && apps.contains(n.getPackageName().toString());
    }

    /**
     * The screen can be asked for in three ways and some apps answer only some of them: the active window, the list
     * of windows, and the part that just changed. Only chosen apps are ever walked; the fullest answer wins.
     */
    private void readScreen() {
        reading = "";
        if (Store.paused(this)) return;
        if (android.os.Build.VERSION.SDK_INT >= 33) clearCache();
        Set<String> apps = Store.apps(this);
        List<AccessibilityNodeInfo> roots = new ArrayList<>();
        AccessibilityNodeInfo active = getRootInActiveWindow();
        if (chosen(active, apps)) roots.add(active);
        for (android.view.accessibility.AccessibilityWindowInfo w : getWindows()) {
            AccessibilityNodeInfo r = w.getRoot();
            if (chosen(r, apps)) roots.add(r);
        }
        AccessibilityNodeInfo top = lastSource;
        if (chosen(top, apps) && top.refresh()) {
            for (int up = 0; up < 80; up++) {
                AccessibilityNodeInfo parent = top.getParent();
                if (!chosen(parent, apps)) break;
                top = parent;
            }
            roots.add(top);
        }
        Screen s = null;
        String app = "";
        for (AccessibilityNodeInfo root : roots) {
            Screen next = new Screen();
            walk(root, 0, next);
            if (s == null || next.password || (!s.password && next.words.size() > s.words.size())) {
                s = next;
                app = root.getPackageName().toString();
            }
        }
        if (s == null) {
            if (active != null && active.getPackageName() != null && !getPackageName().contentEquals(active.getPackageName())) {
                result("Another window was in front when reading");
                Store.prefs(this).edit().putString("front:" + lastApp, active.getPackageName().toString()).apply();
            } else if (active == null) result("The app sent a signal, but Android gave no screen content");
            return;
        }
        textSeen = s.password ? 100 : s.words.size();
        count("reads:" + app);
        if (s.words.isEmpty()) count("empty:" + app);
        if (s.words.size() > Store.prefs(this).getLong("words:" + app, 0)) note("words:" + app, s.words.size());
        // an empty screen is usually one that is still loading or closing: keep the last useful result
        if (!s.password && s.words.isEmpty()) return;
        if (s.password) { result("Skipped a screen with a password box"); return; }
        String all = s.text.toString(), low = all.toLowerCase(Locale.UK);
        if (ACCOUNT_SCREEN.matcher(all).find()) { result("Skipped a screen showing account details"); return; }
        if (low.contains("offer") || low.contains("cashback")) {
            report = s.shape.length() > 20000 ? s.shape.substring(0, 20000) : s.shape.toString();
            // only offer screens with a rate on them are recorded, so other pages do not overwrite it
            if (low.contains("% cashback") || low.contains("% back")) reading = app;
        }
        trace("text items " + s.words.size() + ", started reading");
        List<Offer> found = new ArrayList<>();
        Parser.merge(found, Parser.fromNodes(s.words, LocalDate.now()));
        int withName = 0;
        for (Offer o : found) if (o.merchant != null) withName++;
        trace("text items " + s.words.size() + ", offers " + found.size() + ", with shop name " + withName);
        if (found.isEmpty() || !(unlocked || found.size() > 1 || low.contains("offer"))) {
            result("Read " + s.words.size() + " text items, no offers recognised");
            return;
        }
        unlocked = true;
        int named = 0;
        for (Offer o : found) if (o.merchant != null) named++;
        if (named > Store.prefs(this).getLong("most:" + app, 0)) note("most:" + app, named);
        String label = app;
        try { label = getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(app, 0)).toString(); }
        catch (PackageManager.NameNotFoundException ignored) { }
        int fresh = 0, kept = 0;
        for (Offer o : found) {
            if (o.merchant == null) continue;
            o.issuer = label;
            o.sourcePackage = app;
            o.sourceMethod = "ACCESSIBILITY";
            String key = o.merchant.toLowerCase(Locale.UK) + "|" + o.rewardValue;
            if (Store.upsert(this, o)) { added.add(key); fresh++; }
            else { kept++; if (!added.contains(key)) again.add(key); }
        }
        trace("text items " + s.words.size() + ", offers " + found.size() + ", with shop name " + withName + ", new " + fresh + ", not new " + kept);
        result(added.size() + " new and " + again.size() + " already saved on your last visit");
        main.removeCallbacks(summary);
        main.postDelayed(summary, 6000);
    }

    private final Runnable summary = () -> {
        if (added.isEmpty() && again.isEmpty()) return;
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("result", "Offers saved", NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE);
        nm.notify(1, new Notification.Builder(this, "result").setSmallIcon(android.R.drawable.ic_menu_view)
                .setContentTitle(added.size() + " new offers, " + again.size() + " already saved")
                .setContentText(Store.all(this).size() + " offers in total").setContentIntent(open).setOnlyAlertOnce(true).setAutoCancel(true).build());
    };
}
