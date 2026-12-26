package uk.co.moneyhunters.reader;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Offers and settings, kept only in this app's private storage. */
public final class Store {
    public static SharedPreferences prefs(Context c) { return c.getSharedPreferences("reader", Context.MODE_PRIVATE); }
    public static Set<String> apps(Context c) { return new HashSet<>(prefs(c).getStringSet("apps", new HashSet<>())); }
    public static boolean paused(Context c) { return prefs(c).getBoolean("paused", false); }

    /** Saved offers, with the ones past their end date removed. */
    public static synchronized List<Offer> all(Context c) {
        List<Offer> list = new ArrayList<>();
        boolean dropped = false;
        try {
            JSONArray a = new JSONArray(prefs(c).getString("offers", "[]"));
            for (int i = 0; i < a.length(); i++) {
                Offer o = read(a.getJSONObject(i));
                if (expired(o)) dropped = true; else list.add(o);
            }
        } catch (JSONException ignored) { }
        if (dropped) save(c, list);
        return list;
    }

    private static boolean expired(Offer o) {
        return o.expiryDate != null && o.expiryDate.matches("\\d{4}-\\d\\d-\\d\\d") && o.expiryDate.compareTo(LocalDate.now().toString()) < 0;
    }

    private static boolean same(Offer a, Offer b) {
        return a.merchant != null && a.merchant.equalsIgnoreCase(b.merchant) && a.rewardType.equals(b.rewardType)
                && a.rewardValue.equals(b.rewardValue) && a.sourcePackage.equals(b.sourcePackage);
    }

    /** Adds an offer, or refreshes the one already saved. Returns true when it is new. */
    public static synchronized boolean upsert(Context c, Offer o) {
        if (o.merchant == null || expired(o)) return false;
        List<Offer> list = all(c);
        long now = System.currentTimeMillis();
        for (Offer x : list) {
            if (!same(x, o)) continue;
            if (o.expiryDate != null) x.expiryDate = o.expiryDate;
            if (o.minimumSpend != null) x.minimumSpend = o.minimumSpend;
            if (o.maximumReward != null) x.maximumReward = o.maximumReward;
            x.updatedAt = now;
            save(c, list);
            return false;
        }
        o.id = UUID.randomUUID().toString();
        o.createdAt = o.updatedAt = now;
        list.add(o);
        save(c, list);
        return true;
    }

    public static synchronized void remove(Context c, String id) {
        List<Offer> list = all(c);
        list.removeIf(x -> x.id.equals(id));
        save(c, list);
    }

    private static void save(Context c, List<Offer> list) {
        JSONArray a = new JSONArray();
        for (Offer o : list) {
            JSONObject j = new JSONObject();
            try {
                for (java.lang.reflect.Field f : Offer.class.getFields()) {
                    Object v = f.get(o);
                    if (v != null) j.put(f.getName(), v);
                }
            } catch (IllegalAccessException | JSONException ignored) { }
            a.put(j);
        }
        prefs(c).edit().putString("offers", a.toString()).apply();
    }

    private static Offer read(JSONObject j) {
        Offer o = new Offer();
        try {
            for (java.lang.reflect.Field f : Offer.class.getFields()) {
                String n = f.getName();
                if (!j.has(n)) continue;
                if (f.getType() == String.class) f.set(o, j.getString(n));
                else if (f.getType() == Double.class) f.set(o, j.getDouble(n));
                else if (f.getType() == boolean.class) f.setBoolean(o, j.getBoolean(n));
                else if (f.getType() == long.class) f.setLong(o, j.getLong(n));
            }
        } catch (IllegalAccessException | JSONException ignored) { }
        return o;
    }
}
