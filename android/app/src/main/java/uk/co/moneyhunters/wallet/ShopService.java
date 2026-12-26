package uk.co.moneyhunters.wallet;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

/** Watches location while alerts are on; notifies when you stop next to a shop. */
public class ShopService extends Service implements LocationListener {
    private static final float NEAR_M = 35, REFETCH_M = 600, MAX_ACCURACY_M = 60;
    private static final long SHOP_AGAIN_MS = 4 * 3600_000L, ANY_AGAIN_MS = 180_000L, DWELL_MS = 20_000L, FETCH_GAP_MS = 60_000L;

    private static class Shop { String name, cat; Location at; }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final HashMap<String, Long> told = new HashMap<>();
    private LocationManager lm;
    private List<Shop> shops = new ArrayList<>();
    private Location centre, last;
    private boolean fetching, wantTest, listening;
    private long lastFetch, lastAlert, candidateSince;
    private String candidate = "", problem = "";

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i == null || "stop".equals(i.getAction())) { stopSelf(); return START_NOT_STICKY; }
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("watch", "Watching for shops", NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel("shop", "Best card alerts", NotificationManager.IMPORTANCE_HIGH));
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(1, status("Waiting for your location…"), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
            else startForeground(1, status("Waiting for your location…"));
            if (!listening) {
                lm = getSystemService(LocationManager.class);
                for (String p : lm.getProviders(true)) {
                    if (p.equals(LocationManager.PASSIVE_PROVIDER)) continue;
                    lm.requestLocationUpdates(p, 20_000L, 0f, this, Looper.getMainLooper());
                    Location k = lm.getLastKnownLocation(p);
                    if (k != null && (last == null || k.getTime() > last.getTime())) last = k;
                }
                listening = true;
            }
        } catch (SecurityException | IllegalStateException e) { stopSelf(); return START_NOT_STICKY; }
        if (i.getBooleanExtra("test", false)) { wantTest = true; if (last != null) { refresh(last); test(); } }
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        if (lm != null) lm.removeUpdates(this);
        super.onDestroy();
    }

    @Override public void onProviderEnabled(String p) { }
    @Override public void onProviderDisabled(String p) { }
    @Override public void onStatusChanged(String p, int s, Bundle e) { }

    @Override public void onLocationChanged(Location l) {
        if (l.hasAccuracy() && l.getAccuracy() > MAX_ACCURACY_M) { if (last == null) last = l; return; }
        last = l;
        refresh(l);
        if (wantTest) { test(); return; }
        Shop s = nearest(l);
        int d = s == null ? -1 : Math.round(l.distanceTo(s.at));
        update(shops.size() + " shops known" + (s == null ? "" : ". Nearest: " + s.name + " " + d + " m"));
        if (s == null || d > NEAR_M || (l.hasSpeed() && l.getSpeed() > 2.5f)) { candidate = ""; return; }
        long now = SystemClock.elapsedRealtime();
        if (!s.name.equals(candidate)) { candidate = s.name; candidateSince = now; return; }
        Long before = told.get(s.name);
        if (now - candidateSince < DWELL_MS || (before != null && now - before < SHOP_AGAIN_MS) || (lastAlert > 0 && now - lastAlert < ANY_AGAIN_MS)) return;
        if (alert(s)) { told.put(s.name, now); lastAlert = now; }
    }

    private void test() {
        Shop s = nearest(last);
        if (s == null) { update(problem.isEmpty() ? "Getting the shop list…" : problem); return; }
        wantTest = false;
        alert(s);
    }

    private Shop nearest(Location l) {
        Shop best = null;
        for (Shop s : shops) if (best == null || l.distanceTo(s.at) < l.distanceTo(best.at)) best = s;
        return best;
    }

    private boolean alert(Shop s) {
        try {
            JSONObject t = new JSONObject(getSharedPreferences("w", 0).getString("table", "{}"));
            String text = null, name = " " + s.name.toLowerCase(Locale.UK).replace('\u2019', '\'') + " ";
            JSONObject offers = t.optJSONObject("offers");
            if (offers != null) for (Iterator<String> it = offers.keys(); it.hasNext(); ) {
                String k = it.next();
                if (name.contains(" " + k.replace('\u2019', '\'') + " ")) { text = offers.getJSONObject(k).optString(s.cat, null); break; }
            }
            if (text == null) text = t.getJSONObject("cats").optString(s.cat, null);
            if (text == null) return false;
            getSystemService(NotificationManager.class).notify(2 + (s.name.hashCode() & 0xffff), base("shop")
                    .setContentTitle("At " + s.name + "?").setContentText(text)
                    .setStyle(new Notification.BigTextStyle().bigText(text)).setAutoCancel(true).build());
            return true;
        } catch (Exception e) { update("Open the app and choose your cards"); return false; }
    }

    private Notification.Builder base(String channel) {
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, channel).setSmallIcon(android.R.drawable.ic_menu_mylocation).setContentIntent(open);
    }

    private Notification status(String text) {
        PendingIntent stop = PendingIntent.getService(this, 1, new Intent(this, ShopService.class).setAction("stop"), PendingIntent.FLAG_IMMUTABLE);
        String at = new SimpleDateFormat("HH:mm", Locale.UK).format(new Date());
        return base("watch").setContentTitle("Card alerts on (" + at + ")").setContentText(text).setOngoing(true).setOnlyAlertOnce(true)
                .addAction(new Notification.Action.Builder(null, "Turn off", stop).build()).build();
    }

    private void update(String text) { getSystemService(NotificationManager.class).notify(1, status(text)); }

    /** Fetch named shops around you from OpenStreetMap when you move far enough. */
    private void refresh(Location l) {
        long now = SystemClock.elapsedRealtime();
        if (fetching || (centre != null && l.distanceTo(centre) < REFETCH_M) || (lastFetch > 0 && now - lastFetch < FETCH_GAP_MS)) return;
        fetching = true;
        lastFetch = now;
        new Thread(() -> {
            try {
                String at = String.format(Locale.US, "(around:1200,%.4f,%.4f)", l.getLatitude(), l.getLongitude());
                String q = "[out:json][timeout:20];(nwr[\"shop\"~\"^(supermarket|convenience)$\"][\"name\"]" + at
                        + ";nwr[\"amenity\"~\"^(restaurant|cafe|pub|fast_food|fuel)$\"][\"name\"]" + at
                        + ";nwr[\"railway\"=\"station\"][\"name\"]" + at + ";nwr[\"tourism\"=\"hotel\"][\"name\"]" + at + ";);out center 800;";
                HttpURLConnection c = (HttpURLConnection) new URL("https://overpass-api.de/api/interpreter").openConnection();
                c.setConnectTimeout(20000);
                c.setReadTimeout(30000);
                c.setRequestMethod("POST");
                c.setDoOutput(true);
                c.setRequestProperty("User-Agent", "MoneyHuntersSmartWalletTest/0.1 (moneyhunters.co.uk)");
                try (OutputStream o = c.getOutputStream()) { o.write(("data=" + URLEncoder.encode(q, "UTF-8")).getBytes("UTF-8")); }
                if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
                String body;
                try (InputStream in = c.getInputStream(); Scanner sc = new Scanner(in, "UTF-8")) { body = sc.useDelimiter("\\A").next(); }
                JSONArray a = new JSONObject(body).getJSONArray("elements");
                List<Shop> list = new ArrayList<>();
                for (int i = 0; i < a.length(); i++) {
                    JSONObject e = a.getJSONObject(i), tags = e.getJSONObject("tags"), mid = e.optJSONObject("center");
                    String cat = category(tags);
                    if (cat == null || (mid == null && !e.has("lat"))) continue;
                    Shop s = new Shop();
                    s.name = tags.getString("name");
                    s.cat = cat;
                    s.at = new Location("osm");
                    s.at.setLatitude(mid != null ? mid.getDouble("lat") : e.getDouble("lat"));
                    s.at.setLongitude(mid != null ? mid.getDouble("lon") : e.getDouble("lon"));
                    list.add(s);
                }
                main.post(() -> { shops = list; centre = l; problem = ""; fetching = false; if (wantTest) test(); });
            } catch (Exception e) {
                main.post(() -> { fetching = false; problem = "Shop list did not load. Trying again."; update(problem); });
            }
        }).start();
    }

    private static String category(JSONObject t) {
        String shop = t.optString("shop"), amenity = t.optString("amenity");
        if (shop.equals("supermarket") || shop.equals("convenience")) return "Supermarket";
        if (amenity.equals("restaurant") || amenity.equals("cafe") || amenity.equals("pub")) return "Eating out";
        if (amenity.equals("fast_food")) return "Takeaway";
        if (amenity.equals("fuel")) return "Fuel";
        if (t.optString("railway").equals("station")) return "Transport";
        if (t.optString("tourism").equals("hotel")) return "Hotels";
        return null;
    }
}
