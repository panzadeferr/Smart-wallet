package uk.co.moneyhunters.reader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;

public class MainActivity extends Activity {
    private LinearLayout page;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 1);
    }
    @Override protected void onResume() { super.onResume(); draw(); }

    private boolean on() {
        String s = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return s != null && s.contains(getPackageName() + "/");
    }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView text(String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setPadding(0, dp(8), 0, 0);
        page.addView(t);
        return t;
    }
    private void button(String s, Runnable run) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(v -> run.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(10);
        page.addView(b, p);
    }

    private void draw() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#071428"));
        scroll.setFitsSystemWindows(true);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(18), dp(16), dp(18), dp(32));
        scroll.addView(page);
        setContentView(scroll);
        int ink = Color.parseColor("#F4F8FF"), soft = Color.parseColor("#9DB0CB"), accent = Color.parseColor("#35E0A1");

        Set<String> apps = Store.apps(this);
        boolean on = on(), paused = Store.paused(this);
        text("Smart Reader", 28, ink);
        text(paused ? "Paused" : !on ? "Permission off" : apps.isEmpty() ? "Choose an app" : "Ready. Open your app and its offers page.", 18, accent);
        text("Check", 20, ink);
        text(check(apps, on), 14, soft);
        button("Refresh check", this::draw);
        button(apps.isEmpty() ? "1. Choose apps to read" : "Apps to read (" + apps.size() + ")", this::choose);
        button(on ? "Permission is on. Open settings" : "2. Turn on the reading permission", this::permission);
        button(paused ? "Resume" : "Pause", () -> {
            Store.prefs(this).edit().putBoolean("paused", !paused).apply();
            draw();
        });

        List<Offer> offers = Store.all(this);
        offers.sort((a, b) -> !a.issuer.equals(b.issuer) ? a.issuer.compareTo(b.issuer) : Double.compare(b.rewardValue, a.rewardValue));
        TreeMap<String, Integer> banks = new TreeMap<>();
        for (Offer o : offers) banks.merge(o.issuer, 1, Integer::sum);
        text("Saved offers (" + offers.size() + ")", 20, ink);
        if (offers.isEmpty()) text("Nothing yet.", 15, soft);
        for (java.util.Map.Entry<String, Integer> bank : banks.entrySet()) text(bank.getKey() + ": " + bank.getValue(), 16, accent);
        String group = "";
        for (Offer o : offers) {
            if (!o.issuer.equals(group)) { group = o.issuer; text(group, 18, accent); }
            String value = o.rewardValue % 1 == 0 ? String.valueOf(o.rewardValue.intValue()) : String.valueOf(o.rewardValue);
            String reward = o.terms != null && o.terms.startsWith("Percent") ? value + "%" : ("GBP".equals(o.currency) ? "£" : "") + value;
            long days = (System.currentTimeMillis() - o.updatedAt) / 86400000L;
            if (o.terms != null && o.terms.contains("up to")) reward = "up to " + reward;
            text(o.merchant + "  " + reward + " " + o.rewardType.toLowerCase(Locale.UK).replace('_', ' ')
                    + "\n" + o.issuer + (o.expiryDate == null ? " · end date not seen" : " · ends " + o.expiryDate)
                    + " · " + (days == 0 ? "seen today" : "last seen " + days + " days ago"), 15, ink)
                    .setOnClickListener(v -> new AlertDialog.Builder(this).setMessage("Delete the " + o.merchant + " offer?")
                            .setPositiveButton("Delete", (d, w) -> { Store.remove(this, o.id); draw(); })
                            .setNegativeButton("Keep", null).show());
        }
        if (!offers.isEmpty()) text("Tap an offer to delete it.", 13, soft);
        button("Nothing found? See layout report", this::report);
        button("Delete all data", () -> new AlertDialog.Builder(this).setMessage("Delete every saved offer and setting?")
                .setPositiveButton("Delete", (d, w) -> {
                    Store.prefs(this).edit().clear().apply();
                    ReaderService.report = "";
                    if (ReaderService.instance != null) ReaderService.instance.apply();
                    draw();
                }).setNegativeButton("Cancel", null).show());
    }

    private String when(long at) {
        if (at == 0) return "never";
        return new java.text.SimpleDateFormat("HH:mm:ss", Locale.UK).format(new java.util.Date(at));
    }

    private String check(Set<String> apps, boolean on) {
        android.content.SharedPreferences p = Store.prefs(this);
        StringBuilder names = new StringBuilder();
        for (String a : apps) {
            try { names.append(getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(a, 0))); }
            catch (PackageManager.NameNotFoundException e) { names.append("?"); }
            names.append(" (").append(a).append("), most offers seen on one screen: ").append(p.getLong("most:" + a, 0))
                    .append("\nSignals ").append(p.getLong("sig:" + a, 0)).append(", read ").append(p.getLong("reads:" + a, 0))
                    .append(", empty ").append(p.getLong("empty:" + a, 0)).append(", most text ").append(p.getLong("words:" + a, 0))
                    .append("\nOther window in front: ").append(p.getString("front:" + a, "no"))
                    .append("\nLast offer screen: ").append(p.getString("trace:" + a, "none recorded")).append("\n");
        }
        return "Permission: " + (on ? "on" : "off")
                + "\nReader running now: " + (ReaderService.instance != null ? "yes" : "NO")
                + "\nLast saw this screen: " + when(p.getLong("aliveAt", 0))
                + "\nReading: " + (apps.isEmpty() ? "no app chosen" : names.toString())
                + "\nSignals from that app: " + p.getLong("events", 0) + ", last " + when(p.getLong("eventAt", 0))
                + "\nScreens read: " + p.getLong("reads", 0)
                + "\nLast result: " + p.getString("lastResult", "nothing yet")
                + "\nAndroid " + Build.VERSION.RELEASE + ", " + Build.MANUFACTURER;
    }

    private void choose() {
        PackageManager pm = getPackageManager();
        TreeMap<String, String> found = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0))
            if (!r.activityInfo.packageName.equals(getPackageName()))
                found.put(r.loadLabel(pm) + "\n" + r.activityInfo.packageName, r.activityInfo.packageName);
        List<String> names = new ArrayList<>(found.keySet()), packages = new ArrayList<>(found.values());
        Set<String> picked = Store.apps(this);
        boolean[] ticked = new boolean[names.size()];
        for (int i = 0; i < ticked.length; i++) ticked[i] = picked.contains(packages.get(i));
        new AlertDialog.Builder(this).setTitle("Apps to read")
                .setMultiChoiceItems(names.toArray(new String[0]), ticked, (d, i, checked) -> {
                    if (checked) picked.add(packages.get(i)); else picked.remove(packages.get(i));
                })
                .setPositiveButton("Save", (d, w) -> {
                    Store.prefs(this).edit().putStringSet("apps", picked).apply();
                    if (ReaderService.instance != null) ReaderService.instance.apply();
                    draw();
                }).show();
    }

    private void permission() {
        new AlertDialog.Builder(this).setTitle("What this permission does")
                .setMessage("It lets Smart Reader see the text on screen in the apps you chose, and nothing from other apps. It saves offer details only, on this phone. It cannot use the internet and it never taps or types.\n\n"
                        + "Next screen: find 'Smart Reader offers' (sometimes under Downloaded apps) and turn it on. If Android says it is restricted: App info, three dots, Allow restricted settings, then try again.")
                .setPositiveButton("I agree, open settings", (d, w) -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                .setNeutralButton("App info", (d, w) -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))))
                .setNegativeButton("Cancel", null).show();
    }

    private void report() {
        String r = ReaderService.report;
        if (r.isEmpty()) {
            Toast.makeText(this, "Nothing to report yet. Open your offers page first.", Toast.LENGTH_LONG).show();
            return;
        }
        TextView t = new TextView(this);
        t.setText("Numbers are hidden. Check for your name before sending.\n\n" + r);
        t.setTextSize(11);
        t.setTextIsSelectable(true);
        t.setPadding(dp(16), dp(8), dp(16), dp(8));
        ScrollView s = new ScrollView(this);
        s.addView(t);
        new AlertDialog.Builder(this).setTitle("Layout report").setView(s)
                .setPositiveButton("Copy", (d, w) -> ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("layout report", r)))
                .setNegativeButton("Close", null).show();
    }
}
