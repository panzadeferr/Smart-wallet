package uk.co.moneyhunters.scanner;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public class MainActivity extends Activity {
    private static final String[] TABS = {"Home", "Scan", "Offers", "Privacy"};
    private static final String[] FILTERS = {"Needs review", "Confirmed", "Expired", "Archived", "Duplicates"};
    private static final int CAPTURE = 7;
    static volatile boolean visible;
    static Runnable onSaved;
    private int tab, filter;
    private Offer editing;
    private boolean choosingApps;
    private LinearLayout page;
    private int bg, card, ink, soft, accent, onAccent;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        tab = getIntent().getIntExtra("tab", 0);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 1);
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); tab = i.getIntExtra("tab", tab); editing = null; choosingApps = false; }
    @Override protected void onResume() {
        super.onResume();
        visible = true;
        onSaved = () -> { if (visible && editing == null && !choosingApps) draw(); };
        // coming back after scrolling ends the scan
        if (ScanService.running && ScanService.leftApp) startService(new Intent(this, ScanService.class).setAction("stop"));
        draw();
    }
    @Override protected void onPause() { visible = false; super.onPause(); }
    @Override protected void onStop() { if (ScanService.running) ScanService.leftApp = true; super.onStop(); }
    @Override public void onBackPressed() {
        if (editing != null || choosingApps) { editing = null; choosingApps = false; draw(); }
        else if (tab != 0) { tab = 0; draw(); }
        else super.onBackPressed();
    }

    private boolean paused() { return Store.prefs(this).getBoolean("paused", false); }
    private boolean listening() {
        String s = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return s != null && s.contains(getPackageName() + "/");
    }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private void say(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private void draw() {
        boolean light = Store.prefs(this).getBoolean("light", false);
        bg = Color.parseColor(light ? "#F1F5F9" : "#071428");
        card = Color.parseColor(light ? "#FFFFFF" : "#10233F");
        ink = Color.parseColor(light ? "#0B1B33" : "#F4F8FF");
        soft = Color.parseColor(light ? "#52627A" : "#9DB0CB");
        accent = Color.parseColor(light ? "#0B7A55" : "#35E0A1");
        onAccent = Color.parseColor(light ? "#FFFFFF" : "#04251D");
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(light ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);
        root.setFitsSystemWindows(true);
        ScrollView scroll = new ScrollView(this);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(18), dp(12), dp(18), dp(24));
        scroll.addView(page);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout nav = new LinearLayout(this);
        for (int i = 0; i < TABS.length; i++) {
            final int n = i;
            TextView t = label(TABS[i], 14, i == tab ? accent : soft, i == tab);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(16), 0, dp(16));
            t.setOnClickListener(v -> { tab = n; editing = null; choosingApps = false; draw(); });
            nav.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        }
        root.addView(nav);
        setContentView(root);
        if (editing != null) review();
        else if (choosingApps) apps();
        else if (tab == 0) home();
        else if (tab == 1) scan();
        else if (tab == 2) library();
        else privacy();
    }

    private TextView label(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    private void add(View v, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        page.addView(v, p);
    }
    private void title(String s) { add(label(s, 28, ink, true), 4); }
    private void text(String s) { add(label(s, 15, soft, false), 8); }
    private GradientDrawable box(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(16));
        return g;
    }
    private void panel(String head, String body, Runnable tap) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(box(card));
        l.setPadding(dp(16), dp(14), dp(16), dp(14));
        l.addView(label(head, 17, ink, true));
        if (body != null) l.addView(label(body, 14, soft, false));
        if (tap != null) l.setOnClickListener(v -> tap.run());
        add(l, 12);
    }
    private void button(String s, boolean main, Runnable r) {
        TextView t = label(s, 16, main ? onAccent : accent, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12), dp(15), dp(12), dp(15));
        t.setBackground(box(main ? accent : card));
        t.setOnClickListener(v -> r.run());
        add(t, 12);
    }

    private static String money(Double v) { return v == null ? null : String.format(Locale.UK, v % 1 == 0 ? "%.0f" : "%.2f", v); }
    private static String sign(Offer o) { return "GBP".equals(o.currency) ? "£" : "USD".equals(o.currency) ? "$" : "EUR".equals(o.currency) ? "€" : ""; }
    private static String reward(Offer o) {
        String v = money(o.rewardValue);
        if (v == null) return "Reward unknown";
        if (o.terms != null && o.terms.startsWith("Percent")) return (o.terms.contains("up to") ? "Up to " : "") + v + "% " + ("DISCOUNT".equals(o.rewardType) ? "off" : "back");
        if ("POINTS".equals(o.rewardType) || "MILES".equals(o.rewardType)) return v + " " + o.rewardType.toLowerCase(Locale.UK) + ("Per 1 spent".equals(o.terms) ? " per " + (sign(o).isEmpty() ? "1" : sign(o) + "1") : "");
        return sign(o) + v + ("DISCOUNT".equals(o.rewardType) ? " off" : " back");
    }
    private void offerRow(Offer o) {
        String head = (o.demo ? "DEMO  " : "") + (o.merchant == null ? "Unknown shop" : o.merchant) + "  ·  " + reward(o);
        String body = (o.expiryDate == null ? "Expiry unknown" : "Ends " + o.expiryDate)
                + (o.minimumSpend == null ? "" : " · spend " + sign(o) + money(o.minimumSpend))
                + "\n" + (o.issuer == null ? "Screen scan" : o.issuer) + (o.duplicate ? " · possible duplicate" : "");
        panel(head, body, () -> { editing = o; draw(); });
    }

    private void home() {
        List<Offer> all = Store.all(this);
        int review = 0;
        for (Offer o : all) if (o.reviewStatus.equals("NEEDS_REVIEW")) review++;
        title("Smart Scanner");
        boolean on = listening() && !Store.watched(this).isEmpty();
        panel(paused() ? "Paused" : on ? "Active" : "Notification scanning off",
                "Notification access: " + (listening() ? "on" : "off") + "\nApps watched: " + Store.watched(this).size()
                        + "\nNotifications checked: " + Store.prefs(this).getInt("checked", 0), null);
        panel(all.size() + " offers found", review + " need your review", () -> { tab = 2; filter = 0; draw(); });
        button("Scan an offer", true, () -> { tab = 1; draw(); });
        button(paused() ? "Resume scanning" : "Pause scanning", false, () -> { Store.prefs(this).edit().putBoolean("paused", !paused()).apply(); draw(); });
        add(label("Recent", 18, ink, true), 20);
        int n = 0;
        for (Offer o : all) if (n++ < 4) offerRow(o);
        if (all.isEmpty()) text("Nothing yet. Scan a screen, or add demo offers to try the app.");
        button("Add demo offers", false, () -> {
            demo("Spend £500, get £100 back at Demo Airlines. Offer ends 31 January 2027");
            demo("5% cashback up to £30 at Demo Grocers. Activate in the app");
            draw();
        });
        button("Send a test notification", false, this::testNotification);
    }

    private void demo(String s) {
        Offer o = Parser.parse(s, java.time.LocalDate.now());
        o.demo = true;
        o.issuer = "Demo data";
        o.sourceMethod = "MANUAL";
        Store.add(this, o);
    }

    private void testNotification() {
        if (!listening()) { say("Turn on notification access first (Privacy tab)"); return; }
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(OfferListener.TEST_CHANNEL, "Test offers", NotificationManager.IMPORTANCE_DEFAULT));
        nm.notify(9, new Notification.Builder(this, OfferListener.TEST_CHANNEL).setSmallIcon(android.R.drawable.ic_menu_search)
                .setContentTitle("New offer").setContentText("Spend £50, get £10 back at Demo Cafe. Activate by opening the app.").setAutoCancel(true).build());
        new Handler(Looper.getMainLooper()).postDelayed(this::draw, 1500);
    }

    private void scan() {
        title("Scan an offer");
        text("1. Tap Start scan and agree to Android's screen question.\n2. Open your offers and scroll down slowly. Do not open the notification panel.\n3. Come back to Smart Scanner to stop and save. It also stops after 3 minutes.\n\nPictures are read on your phone, then deleted.");
        text("Show only the offers. Everything visible is read, so avoid screens with balances or card numbers.");
        button("Start scan", true, () -> {
            if (paused()) { say("Scanning is paused"); return; }
            startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(), CAPTURE);
        });
    }

    @Override protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req != CAPTURE) return;
        if (result != RESULT_OK || data == null) { say("Scan cancelled. Nothing was captured."); return; }
        startForegroundService(new Intent(this, ScanService.class).putExtra("code", result).putExtra("data", data));
        say("Open your offers page now");
        moveTaskToBack(true);
    }

    private boolean in(Offer o, int f) {
        if (f == 4) return o.duplicate;
        if (f == 2) return Store.expired(o);
        if (f == 3) return o.reviewStatus.equals("ARCHIVED");
        if (Store.expired(o)) return false;
        return o.reviewStatus.equals(f == 0 ? "NEEDS_REVIEW" : "CONFIRMED");
    }
    private void library() {
        title("Offers");
        List<Offer> all = Store.all(this);
        for (int i = 0; i < FILTERS.length; i++) {
            final int f = i;
            int n = 0;
            for (Offer o : all) if (in(o, i)) n++;
            TextView t = label((i == filter ? "● " : "○ ") + FILTERS[i] + " (" + n + ")", 15, i == filter ? accent : soft, i == filter);
            t.setPadding(0, dp(8), 0, dp(8));
            t.setOnClickListener(v -> { filter = f; draw(); });
            add(t, 0);
        }
        for (Offer o : all) if (in(o, filter)) offerRow(o);
        button("Share confirmed offers (JSON)", false, () -> startActivity(Intent.createChooser(
                new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, Store.export(this)), "Share offers")));
    }

    private EditText field(String name, String value, int type) {
        add(label(name, 13, soft, false), 10);
        EditText e = new EditText(this);
        e.setText(value == null ? "" : value);
        e.setHint("Unknown");
        e.setTextColor(ink);
        e.setHintTextColor(soft);
        e.setInputType(type);
        add(e, 0);
        return e;
    }
    private static String clean(EditText e) { String s = e.getText().toString().trim(); return s.isEmpty() ? null : s; }
    private static Double number(EditText e) {
        try { return clean(e) == null ? null : Double.valueOf(clean(e).replace(",", "")); } catch (NumberFormatException x) { return null; }
    }
    private void review() {
        Offer o = editing;
        title((o.demo ? "DEMO: " : "") + "Check this offer");
        text(reward(o) + "\nSource: " + o.sourceMethod + (o.issuer == null ? "" : " · " + o.issuer)
                + (o.confidence == null ? "" : "\nReading confidence: " + Math.round(o.confidence * 100) + "%") + "\nEmpty fields were not found.");
        int words = InputType.TYPE_CLASS_TEXT, digits = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;
        EditText merchant = field("Shop", o.merchant, words), issuer = field("Bank or app", o.issuer, words),
                value = field("Reward number", money(o.rewardValue), digits), currency = field("Currency (GBP, USD, EUR)", o.currency, words),
                min = field("Minimum spend", money(o.minimumSpend), digits), cap = field("Maximum reward", money(o.maximumReward), digits),
                start = field("Starts", o.startDate, words), end = field("Ends (YYYY-MM-DD)", o.expiryDate, words),
                activation = field("Activation needed (YES, NO, UNKNOWN)", o.activationRequired, words),
                eligible = field("Which card", o.eligibleCard, words), exclusions = field("Exclusions", o.exclusions, words),
                stacking = field("Stacking rules", o.stackingNotes, words);
        Runnable keep = () -> {
            o.merchant = clean(merchant); o.issuer = clean(issuer); o.rewardValue = number(value); o.currency = clean(currency);
            o.minimumSpend = number(min); o.maximumReward = number(cap); o.startDate = clean(start); o.expiryDate = clean(end);
            String a = clean(activation) == null ? "" : clean(activation).toUpperCase(Locale.UK);
            o.activationRequired = a.equals("YES") || a.equals("NO") ? a : "UNKNOWN";
            o.eligibleCard = clean(eligible); o.exclusions = clean(exclusions); o.stackingNotes = clean(stacking);
        };
        button("Confirm and save", true, () -> { keep.run(); o.reviewStatus = "CONFIRMED"; o.duplicate = false; Store.update(this, o); editing = null; draw(); });
        button("Archive", false, () -> { keep.run(); o.reviewStatus = "ARCHIVED"; Store.update(this, o); editing = null; draw(); });
        button("Discard", false, () -> { Store.remove(this, o); editing = null; draw(); });
    }

    private void privacy() {
        title("Privacy");
        text("This app has no internet access. It reads notifications only from apps you tick, and your screen only when you start a scan. It keeps offer details, never pictures, full messages or passwords.");
        panel("Notification access: " + (listening() ? "On" : "Off"), "Android lets an app with this access see notifications. This app ignores apps you did not tick and drops security codes and account alerts.", null);
        button("Open notification access settings", !listening(), () -> new AlertDialog.Builder(this)
                .setMessage("Turn on 'Smart Scanner offers' on the next screen. If Android says the setting is restricted: open this app's App info, tap the three dots, choose Allow restricted settings, then try again.")
                .setPositiveButton("Open settings", (d, w) -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)))
                .setNeutralButton("App info", (d, w) -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + getPackageName()))))
                .show());
        button("Choose apps to watch (" + Store.watched(this).size() + ")", false, () -> { choosingApps = true; draw(); });
        button(paused() ? "Resume scanning" : "Pause all scanning", false, () -> { Store.prefs(this).edit().putBoolean("paused", !paused()).apply(); draw(); });
        button(Store.prefs(this).getBoolean("light", false) ? "Use dark theme" : "Use light theme", false,
                () -> { Store.prefs(this).edit().putBoolean("light", !Store.prefs(this).getBoolean("light", false)).apply(); draw(); });
        button("Delete all scanner data", false, () -> new AlertDialog.Builder(this).setMessage("Delete every offer and setting in this app?")
                .setPositiveButton("Delete", (d, w) -> { Store.deleteEverything(this); draw(); }).setNegativeButton("Keep", null).show());
    }

    private void apps() {
        title("Apps to watch");
        text("Tick your bank and rewards apps only.");
        TreeMap<String, String> names = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        PackageManager pm = getPackageManager();
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            String pkg = r.activityInfo.packageName;
            if (!pkg.equals(getPackageName())) names.put(r.loadLabel(pm) + "\n" + pkg, pkg);
        }
        Set<String> on = Store.watched(this);
        for (Map.Entry<String, String> e : new ArrayList<>(names.entrySet())) {
            android.widget.CheckBox c = new android.widget.CheckBox(this);
            c.setText(e.getKey().split("\n")[0]);
            c.setTextColor(ink);
            c.setTextSize(16);
            c.setChecked(on.contains(e.getValue()));
            c.setOnCheckedChangeListener((v, checked) -> {
                Set<String> s = Store.watched(this);
                if (checked) s.add(e.getValue()); else s.remove(e.getValue());
                Store.prefs(this).edit().putStringSet("apps", s).apply();
            });
            add(c, 6);
        }
        button("Done", true, () -> { choosingApps = false; draw(); });
    }
}
