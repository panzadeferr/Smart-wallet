package uk.co.moneyhunters.scanner;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Offers and settings, kept only in this app's private storage. */
public final class Store {
    public static SharedPreferences prefs(Context c) { return c.getSharedPreferences("scanner", Context.MODE_PRIVATE); }
    public static Set<String> watched(Context c) { return new HashSet<>(prefs(c).getStringSet("apps", new HashSet<>())); }

    public static synchronized List<Offer> all(Context c) {
        List<Offer> list = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString("offers", "[]"));
            for (int i = 0; i < a.length(); i++) list.add(read(a.getJSONObject(i)));
        } catch (JSONException ignored) { }
        return list;
    }

    private static void save(Context c, List<Offer> list) {
        JSONArray a = new JSONArray();
        for (Offer o : list) a.put(json(o));
        prefs(c).edit().putString("offers", a.toString()).apply();
    }

    private static String key(Offer o) {
        return (o.merchant == null ? "" : o.merchant.toLowerCase(Locale.UK)) + "|" + o.rewardType + "|" + o.rewardValue;
    }

    /** New candidates always wait for review. Exact repeats are skipped; similar ones are flagged. */
    public static synchronized boolean add(Context c, Offer o) {
        List<Offer> list = all(c);
        for (Offer x : list) {
            if (!key(x).equals(key(o)) || x.demo != o.demo) continue;
            if (Objects.equals(x.minimumSpend, o.minimumSpend) && Objects.equals(x.maximumReward, o.maximumReward)
                    && Objects.equals(x.expiryDate, o.expiryDate) && Objects.equals(x.issuer, o.issuer)) return false;
            o.duplicate = true;
        }
        o.id = UUID.randomUUID().toString();
        o.createdAt = o.updatedAt = System.currentTimeMillis();
        list.add(0, o);
        save(c, list);
        return true;
    }

    public static synchronized void update(Context c, Offer o) {
        List<Offer> list = all(c);
        o.updatedAt = System.currentTimeMillis();
        for (int i = 0; i < list.size(); i++) if (list.get(i).id.equals(o.id)) list.set(i, o);
        save(c, list);
    }

    public static synchronized void remove(Context c, Offer o) {
        List<Offer> list = all(c);
        list.removeIf(x -> x.id.equals(o.id));
        save(c, list);
    }

    public static synchronized void deleteEverything(Context c) { prefs(c).edit().clear().apply(); }

    public static boolean expired(Offer o) {
        return o.expiryDate != null && o.expiryDate.matches("\\d{4}-\\d\\d-\\d\\d") && o.expiryDate.compareTo(LocalDate.now().toString()) < 0;
    }

    public static String export(Context c) {
        JSONArray a = new JSONArray();
        for (Offer o : all(c)) if ("CONFIRMED".equals(o.reviewStatus) && !o.demo && !expired(o)) a.put(json(o));
        try { return new JSONObject().put("schema", "mh-offers").put("version", 1).put("offers", a).toString(2); }
        catch (JSONException e) { return "{}"; }
    }

    private static JSONObject json(Offer o) {
        JSONObject j = new JSONObject();
        try {
            for (java.lang.reflect.Field f : Offer.class.getFields()) {
                Object v = f.get(o);
                if (v != null) j.put(f.getName(), v);
            }
        } catch (IllegalAccessException | JSONException ignored) { }
        return j;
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
