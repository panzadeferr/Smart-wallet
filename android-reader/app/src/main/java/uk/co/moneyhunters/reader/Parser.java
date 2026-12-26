package uk.co.moneyhunters.reader;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Fixed rules that turn text into offer fields. No AI and no guessing. */
public final class Parser {
    public static final class Word {
        final String t; final int x0, y0, x1, y1;
        public Word(String t, int x0, int y0, int x1, int y1) { this.t = t; this.x0 = x0; this.y0 = y0; this.x1 = x1; this.y1 = y1; }
    }
    private static final class Seg {
        String t; int x0, y0, x1, y1;
        Seg(Word w) { t = w.t; x0 = w.x0; y0 = w.y0; x1 = w.x1; y1 = w.y1; }
        int h() { return y1 - y0; }
    }

    private static Pattern p(String r) { return Pattern.compile(r, Pattern.CASE_INSENSITIVE); }
    private static final String AMT = "(\\d{1,3}(?:,\\d{3})+(?:\\.\\d+)?|\\d+(?:\\.\\d+)?)";
    private static final String CUR = "([£$€])\\s?";
    private static final Pattern POINTS_PER = p(AMT + "\\s*(?:x\\s*)?(?:bonus\\s+|extra\\s+)?(points?|miles?|avios)\\s*(?:per|for every)\\s*" + CUR + "?1\\b");
    private static final Pattern PERCENT = p(AMT + "\\s?%\\s*(cash\\s?back|back|off|statement credit|discount)");
    private static final Pattern FIXED = p(CUR + AMT + "\\s*(cash\\s?back|back|statement credit|credit|off|discount)");
    private static final Pattern BONUS = p(AMT + "\\s*(?:bonus\\s+|extra\\s+)?(points|miles|avios)\\b");
    private static final Pattern MIN = p("(?:min(?:imum|\\.)?\\s+spend(?:\\s+of)?|spend(?:\\s+(?:at least|over|a minimum of|min\\.?))?)\\s*:?\\s*" + CUR + AMT);
    private static final Pattern CAP = p("(?:up to|max(?:imum)?(?:\\s+of)?|capped at)\\s*" + CUR + AMT);
    private static final Pattern DATE = p("(expir\\w*|ends?|until|valid (?:to|till|until)|use by|starts?|from)\\s*(?:on\\s+)?:?\\s*(?:(\\d{1,2})(?:st|nd|rd|th)?\\s+(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\\.?(?:\\s+(\\d{4}|\\d{2})\\b)?|(\\d{1,2})/(\\d{1,2})/(\\d{4}|\\d{2}))");
    private static final Pattern MERCHANT = Pattern.compile("\\b(?:at|At|with|With)\\s+([A-Z][A-Za-z0-9&'.\\-]*(?:\\s+[A-Z&][A-Za-z0-9&'.\\-]*){0,3})");
    private static final Pattern SECRET = p("one.?time|\\botp\\b|passcode|security code|verification|verify|authenticat|do not share|never share|\\bpin\\b|password|sign.?in|log.?in|\\bcode is\\b");
    private static final Pattern MONEY_ALERT = p("balance|you(?:'ve| have)? (?:spent|paid|received|sent)|payment (?:of|to|from|received)|transaction|direct debit|declined|overdraft|statement is ready|transfer(?:red)?\\b|withdraw");
    private static final Pattern REWARD_HINT = p("cash\\s?back|\\bback\\b|statement credit|points|miles|avios|discount|\\boffer\\b|%\\s*off");
    private static final String MONTHS = "janfebmaraprmayjunjulaugsepoctnovdec";

    /** Security messages and account alerts are thrown away before anything is stored. */
    public static boolean sensitive(String s) {
        return SECRET.matcher(s).find() || MONEY_ALERT.matcher(s).find();
    }

    private static double num(String s) { return Double.parseDouble(s.replace(",", "")); }
    private static String cur(String symbol) { return "£".equals(symbol) ? "GBP" : "$".equals(symbol) ? "USD" : "€".equals(symbol) ? "EUR" : null; }
    private static String type(String w) {
        w = w.toLowerCase(Locale.UK);
        if (w.startsWith("statement") || w.equals("credit")) return "STATEMENT_CREDIT";
        if (w.equals("off") || w.equals("discount")) return "DISCOUNT";
        if (w.startsWith("point")) return "POINTS";
        if (w.startsWith("mile") || w.equals("avios")) return "MILES";
        return "CASHBACK";
    }

    /** Reward fields only. rewardType stays null when there is no reward in the text. */
    private static void reward(String s, Offer o) {
        Matcher m = POINTS_PER.matcher(s);
        if (m.find()) {
            o.rewardType = type(m.group(2)); o.rewardValue = num(m.group(1)); o.currency = cur(m.group(3));
            o.terms = "Per 1 spent";
            return;
        }
        m = PERCENT.matcher(s);
        if (m.find()) {
            o.rewardType = type(m.group(2)); o.rewardValue = num(m.group(1));
            o.terms = s.substring(0, m.start()).toLowerCase(Locale.UK).trim().endsWith("up to") ? "Percent (up to)" : "Percent";
            return;
        }
        // skip "up to £30 cashback" style caps and "spend £x" amounts
        m = FIXED.matcher(s);
        while (m.find()) {
            o.rewardType = type(m.group(3)); o.rewardValue = num(m.group(2)); o.currency = cur(m.group(1));
            o.terms = "Fixed amount";
            return;
        }
        m = BONUS.matcher(s);
        if (m.find()) { o.rewardType = type(m.group(2)); o.rewardValue = num(m.group(1)); o.terms = "Fixed amount"; }
    }

    /** Fields from one block of text. Returns null when it holds no reward. */
    public static Offer parse(String text, LocalDate today) {
        String s = text.replace('\u2019', '\'').replaceAll("\\s+", " ").trim();
        Offer o = new Offer();
        reward(s, o);
        if (o.rewardType == null) return null;
        Matcher m = MIN.matcher(s);
        if (m.find()) { o.minimumSpend = num(m.group(2)); if (o.currency == null) o.currency = cur(m.group(1)); }
        m = CAP.matcher(s);
        if (m.find()) { o.maximumReward = num(m.group(2)); if (o.currency == null) o.currency = cur(m.group(1)); }
        boolean yearMissing = false;
        m = DATE.matcher(s);
        while (m.find()) {
            int d, mo; String y;
            if (m.group(2) != null) { d = Integer.parseInt(m.group(2)); mo = MONTHS.indexOf(m.group(3).toLowerCase(Locale.UK)) / 3 + 1; y = m.group(4); }
            else { d = Integer.parseInt(m.group(5)); mo = Integer.parseInt(m.group(6)); y = m.group(7); }
            String value;
            if (y == null) { value = String.format(Locale.UK, "%02d/%02d (year not shown)", d, mo); yearMissing = true; }
            else {
                int year = Integer.parseInt(y); if (year < 100) year += 2000;
                try { value = LocalDate.of(year, mo, d).toString(); } catch (DateTimeException e) { continue; }
            }
            String word = m.group(1).toLowerCase(Locale.UK);
            if (word.startsWith("start") || word.equals("from")) o.startDate = value; else o.expiryDate = value;
        }
        String low = s.toLowerCase(Locale.UK);
        if (low.contains("no activation") || low.matches(".*\\bactivated\\b.*")) o.activationRequired = "NO";
        else if (low.matches(".*(activate|add to (your )?card|opt.?in).*")) o.activationRequired = "YES";
        m = MERCHANT.matcher(s);
        if (m.find()) o.merchant = m.group(1).replaceAll("[.]+$", "");
        double c = 0.4 + (o.merchant != null ? 0.3 : 0) + (o.expiryDate != null && !yearMissing ? 0.2 : 0) + (o.currency != null || "Percent".equals(o.terms) ? 0.1 : 0);
        o.confidence = Math.round(c * 100) / 100.0;
        return o;
    }

    /** A notification: only offer-like, non-sensitive text is turned into a candidate. */
    public static Offer fromNotification(String text, LocalDate today) {
        if (text == null || sensitive(text) || !REWARD_HINT.matcher(text).find()) return null;
        return parse(text, today);
    }

    private static List<Seg> segments(List<Word> words) {
        List<Word> sorted = new ArrayList<>(words);
        sorted.sort((a, b) -> (a.y0 + a.y1) - (b.y0 + b.y1));
        List<List<Word>> rows = new ArrayList<>();
        for (Word w : sorted) {
            List<Word> row = null;
            for (List<Word> r : rows) {
                Word f = r.get(0);
                if (Math.abs((f.y0 + f.y1) - (w.y0 + w.y1)) / 2.0 < Math.min(f.y1 - f.y0, w.y1 - w.y0) * 0.6) { row = r; break; }
            }
            if (row == null) { row = new ArrayList<>(); rows.add(row); }
            row.add(w);
        }
        List<Seg> out = new ArrayList<>();
        for (List<Word> r : rows) {
            r.sort((a, b) -> a.x0 - b.x0);
            Seg s = null;
            for (Word w : r) {
                if (s != null && w.x0 - s.x1 < Math.max(s.h(), w.y1 - w.y0) * 1.1) {
                    s.t += " " + w.t; s.x1 = w.x1; s.y0 = Math.min(s.y0, w.y0); s.y1 = Math.max(s.y1, w.y1);
                } else { s = new Seg(w); out.add(s); }
            }
        }
        out.sort((a, b) -> a.y0 - b.y0);
        return out;
    }

    private static boolean hasReward(String t) { Offer o = new Offer(); reward(t, o); return o.rewardType != null; }

    /** A screen full of offers: group the words around each reward line, keeping side-by-side cards apart. */
    public static List<Offer> fromScreen(List<Word> words, LocalDate today) {
        return fromSegments(segments(words), today);
    }

    /**
     * On-screen text as the phone describes it: each item is already a whole line, or a whole card in one item.
     * Whole cards are read on their own; single lines are grouped by where they sit.
     */
    public static List<Offer> fromNodes(List<Word> nodes, LocalDate today) {
        List<Offer> found = new ArrayList<>();
        List<Seg> lines = new ArrayList<>();
        for (Word n : rateFirstCards(nodes, today, found)) {
            String name = hasReward(n.t) ? cardName(n.t) : null;
            Offer o = name == null ? null : parse(n.t, today);
            if (o == null) lines.add(new Seg(n));
            else { o.merchant = name; found.add(o); }
        }
        lines.sort((a, b) -> a.y0 - b.y0);
        found.addAll(fromSegments(lines, today));
        for (Offer o : found) o.merchant = shopName(o.merchant);
        return found;
    }

    /**
     * Shop pages that put the rate first: "5% Cashback - see terms", then the shop or its logo, then the rate again
     * followed by "Save". Takes those cards out into found and returns everything else, with its text cleaned.
     */
    private static List<Word> rateFirstCards(List<Word> nodes, LocalDate today, List<Offer> found) {
        List<Word> list = new ArrayList<>();
        for (Word raw : nodes) list.add(new Word(clean(raw.t).replaceAll("\\s+", " ").trim(), raw.x0, raw.y0, raw.x1, raw.y1));
        boolean[] used = new boolean[list.size()];
        for (int i = 1; i < list.size(); i++) {
            String end = list.get(i).t;
            if (!end.matches("(?i).* save") || !hasReward(end) || used[i - 1]) continue;
            String rate = end.substring(0, end.length() - 5).trim(), name = list.get(i - 1).t.replaceFirst("(?i) logo$", "");
            if (hasReward(name) || name.length() < 2 || name.length() > 40) continue;
            Offer o = parse(rate, today);
            if (o == null) continue;
            o.merchant = name;
            found.add(o);
            used[i] = used[i - 1] = true;
            if (i >= 2 && list.get(i - 2).t.equalsIgnoreCase(rate)) used[i - 2] = true;
        }
        List<Word> rest = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) if (!used[i]) rest.add(list.get(i));
        return rest;
    }

    /** Banks mix in look-alike spaces and invisible marks, which would stop the rules matching. */
    static String clean(String t) {
        return java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFKC)
                .replaceAll("[\\u00ad\\u200b-\\u200f\\u2028-\\u202e\\u2060-\\u2064\\ufeff]", "")
                .replaceAll("[\\u2010-\\u2015\\u2212]", "-")
                .replaceAll("\\p{Zs}", " ");
    }

    /** Drops labels that sit in front of a name, and page headings that are not shops. */
    private static String shopName(String name) {
        if (name == null) return null;
        String n = name.replaceFirst("(?i)^(must use link|new)\\s+", "").trim();
        return n.matches("(?i)back|close|offers?|offer details|discover offers.*|activated offers.*|help.*|skip to .*") ? null : n;
    }

    private static String cardName(String text) {
        String[] parts = text.split("\\n|,\\s|\\s\\|\\s");
        if (parts.length < 2) return null;
        for (String part : parts) {
            String t = part.trim();
            if (t.length() < 2 || t.length() > 40 || !t.matches(".*[A-Za-z].*") || hasReward(t)) continue;
            if (t.toLowerCase(Locale.UK).matches(".*(expir|online|in-?store|spend|cashback|offer|activat|\\bnew\\b|\\bend|valid|up to|button).*")) continue;
            return t;
        }
        return null;
    }

    private static List<Offer> fromSegments(List<Seg> segs, LocalDate today) {
        List<Offer> found = new ArrayList<>();
        for (Seg r : segs) {
            if (!hasReward(r.t)) continue;
            int h = Math.max(r.h(), 1);
            List<String> name = new ArrayList<>();
            int top = r.y0;
            for (int i = segs.size() - 1; i >= 0; i--) {
                Seg s = segs.get(i);
                if (s == r || Math.abs(s.x0 - r.x0) >= h * 0.9 || s.y1 > r.y0 + h * 0.3) continue;
                if (top - s.y1 > h * 1.2 || name.size() == 2 || hasReward(s.t) || s.t.toLowerCase(Locale.UK).matches(".*(expir|online|in-?store|spend).*")) break;
                name.add(0, s.t); top = s.y0;
            }
            StringBuilder block = new StringBuilder(r.t);
            int bottom = r.y1;
            for (Seg s : segs) {
                if (s == r || Math.abs(s.x0 - r.x0) >= h * 0.9 || s.y0 < r.y1 - h * 0.3) continue;
                if (s.y0 - bottom > h * 1.6 || hasReward(s.t)) break;
                block.append(' ').append(s.t); bottom = s.y1;
            }
            Offer o = parse(block.toString(), today);
            if (o == null) continue;
            String n = String.join(" ", name).replace('\u2019', '\'').replaceAll("[^A-Za-z0-9&'.\\- ]", "").trim();
            if (n.matches(".*[A-Za-z].*")) o.merchant = n;
            o.confidence = Math.round((0.4 + (o.merchant != null ? 0.3 : 0) + (o.expiryDate != null ? 0.2 : 0)) * 100) / 100.0;
            found.add(o);
        }
        return found;
    }

    /** Adds what one frame showed to what earlier frames showed, so an offer seen twice is kept once, in its fullest form. */
    public static void merge(List<Offer> seen, List<Offer> frame) {
        for (Offer o : frame) {
            // a card cut off at the screen edge has no name or date yet; the next frame shows it whole
            if (o.merchant == null && o.expiryDate == null) continue;
            Offer match = null;
            for (Offer x : seen) {
                if (x.rewardType.equals(o.rewardType) && x.rewardValue.equals(o.rewardValue) && x.merchant != null
                        && x.merchant.equalsIgnoreCase(o.merchant)
                        && (x.expiryDate == null || o.expiryDate == null || x.expiryDate.equals(o.expiryDate))) { match = x; break; }
            }
            if (match == null) { seen.add(o); continue; }
            if (match.expiryDate == null) match.expiryDate = o.expiryDate;
            if (match.minimumSpend == null) match.minimumSpend = o.minimumSpend;
            if (match.maximumReward == null) match.maximumReward = o.maximumReward;
            match.confidence = Math.max(match.confidence, o.confidence);
        }
    }
}
