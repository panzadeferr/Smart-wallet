package uk.co.moneyhunters.wallet;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads shop, amount and card from one payment alert. Plain Java, so it can be tested without a phone. */
public final class Alert {
    static final String WALLET = "com.google.android.apps.walletnfcrel";
    static final String PLAY = "com.google.android.gms";

    private static final Pattern MONEY = Pattern.compile("(?:£|€|US\\$|\\$|GBP ?|EUR ?)\\s?\\d[\\d,]*(?:\\.\\d{2})?");
    private static final Pattern CARD = Pattern.compile("(?i)\\b(?:with|using)\\s+(.+)$");

    /** Wallet alerts always; Play services only when the alert has an amount in it. */
    static boolean wanted(String pkg, String title, String text) {
        if (WALLET.equals(pkg)) return true;
        return PLAY.equals(pkg) && !amount(title + "\n" + text).isEmpty();
    }

    static String amount(String s) {
        Matcher m = MONEY.matcher(s);
        return m.find() ? m.group().trim() : "";
    }

    static String card(String text) {
        for (String line : text.split("\n")) {
            Matcher m = CARD.matcher(line.trim());
            if (m.find()) return m.group(1).trim();
        }
        return "";
    }

    static String shop(String title) {
        return amount(title).isEmpty() ? title.trim() : "";
    }

    private static String or(String s) { return s.isEmpty() ? "not found" : s; }

    static String describe(String title, String text) {
        return "Shop: " + or(shop(title)) + "\nAmount: " + or(amount(title + "\n" + text))
                + "\nCard: " + or(card(text)) + "\n\nThe alert said:\n" + title + "\n" + text;
    }
}
