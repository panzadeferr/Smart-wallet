package uk.co.moneyhunters.wallet;

public class AlertCheck {
    static void eq(String got, String want) {
        if (!got.equals(want)) throw new AssertionError("got [" + got + "] want [" + want + "]");
    }
    static void yes(boolean b) { if (!b) throw new AssertionError(); }

    public static void main(String[] args) {
        // Made-up samples: the real Google Wallet wording is what the phone test will show.
        eq(Alert.amount("£4.50 with Visa •••• 1234"), "£4.50");
        eq(Alert.amount("GBP 1,204.00 at shop"), "GBP 1,204.00");
        eq(Alert.amount("Your pass is ready"), "");
        eq(Alert.card("£4.50 with Lloyds Visa •••• 1234"), "Lloyds Visa •••• 1234");
        eq(Alert.card("£4.50"), "");
        eq(Alert.shop("Tesco"), "Tesco");
        eq(Alert.shop("£4.50 at Tesco"), "");
        yes(Alert.wanted(Alert.WALLET, "Tesco", ""));
        yes(Alert.wanted(Alert.PLAY, "Tesco", "£4.50"));
        yes(!Alert.wanted(Alert.PLAY, "Security alert", "New sign-in"));
        yes(!Alert.wanted("com.whatsapp", "Sam", "£5"));
        System.out.println("All checks passed");
    }
}
