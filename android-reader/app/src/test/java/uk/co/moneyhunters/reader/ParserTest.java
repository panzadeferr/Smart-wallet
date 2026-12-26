package uk.co.moneyhunters.reader;

import static org.junit.Assert.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class ParserTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 26);
    private static Offer p(String s) { return Parser.parse(s, DAY); }

    @Test public void spendAndRewardStaySeparate() {
        Offer o = p("Spend £500, get £100 back");
        assertEquals(500, o.minimumSpend, 0); assertEquals(100, o.rewardValue, 0); assertEquals("GBP", o.currency);
    }
    @Test public void thousandsWithComma() {
        Offer o = p("Spend £1,000, get £100 back");
        assertEquals(1000, o.minimumSpend, 0); assertEquals(100, o.rewardValue, 0);
    }
    @Test public void percentWithCap() {
        Offer o = p("5% cashback up to £30");
        assertEquals(5, o.rewardValue, 0); assertEquals(30, o.maximumReward, 0); assertEquals("Percent", o.terms);
    }
    @Test public void pointsAreNotPounds() {
        Offer o = p("Earn 2 points per £1");
        assertEquals("POINTS", o.rewardType); assertEquals(2, o.rewardValue, 0); assertNull(o.minimumSpend);
    }
    @Test public void missingStaysUnknown() {
        Offer o = p("10% back at Demo Shop");
        assertNull(o.expiryDate); assertNull(o.minimumSpend); assertEquals("UNKNOWN", o.activationRequired);
    }
    @Test public void dateWithoutYear() { assertEquals("31/01 (year not shown)", p("£5 off. Offer ends 31 January").expiryDate); }
    @Test public void securityAndAlertsIgnored() {
        assertNull(Parser.fromNotification("Your one-time passcode is 123456. Get £5 back", DAY));
        assertNull(Parser.fromNotification("You spent £20 at Demo Shop. Balance £100", DAY));
        assertNull(Parser.fromNotification("Dinner tonight?", DAY));
        assertNotNull(Parser.fromNotification("New offer: 5% cashback at Demo Shop", DAY));
    }

    private static void line(List<Parser.Word> w, String text, int x, int y) {
        for (String t : text.split(" ")) { w.add(new Parser.Word(t, x, y, x + t.length() * 20, y + 40)); x += t.length() * 20 + 14; }
    }
    @Test public void sideBySideCardsStayApart() {
        List<Parser.Word> w = new ArrayList<>();
        line(w, "Sainsbury's", 100, 300); line(w, "Morrisons", 640, 300);
        line(w, "8% cashback", 100, 350); line(w, "10% cashback", 640, 350);
        line(w, "In-store Online", 100, 400); line(w, "Online", 640, 400);
        line(w, "Expires: 31 Dec 26", 100, 450); line(w, "Expires: 31 Dec 26", 640, 450);
        List<Offer> o = Parser.fromScreen(w, DAY);
        assertEquals(2, o.size());
        assertEquals("Sainsbury's", o.get(0).merchant); assertEquals(8, o.get(0).rewardValue, 0); assertEquals("2026-12-31", o.get(0).expiryDate);
        assertEquals("Morrisons", o.get(1).merchant); assertEquals(10, o.get(1).rewardValue, 0);
    }

    @Test public void scrollingKeepsEachOfferOnce() {
        List<Offer> seen = new ArrayList<>();
        Offer cut = p("8% cashback"); cut.merchant = "Demo Shop";
        Offer whole = p("8% cashback Expires: 31 Dec 26"); whole.merchant = "Demo Shop";
        Offer other = p("5% cashback Expires: 31 Dec 26"); other.merchant = "Demo Shop";
        Offer nameless = p("8% cashback");
        nameless.merchant = null;
        Parser.merge(seen, java.util.Arrays.asList(cut, nameless));
        Parser.merge(seen, java.util.Arrays.asList(whole, other));
        Parser.merge(seen, java.util.Arrays.asList(whole));
        assertEquals(2, seen.size());
        assertEquals("2026-12-31", seen.get(0).expiryDate);
    }

    @Test public void wholeCardInOneItem() {
        List<Parser.Word> w = new ArrayList<>();
        w.add(new Parser.Word("Demo Shop, 8% cashback, In-store and online, Expires: 31 Dec 26", 40, 300, 500, 700));
        w.add(new Parser.Word("Other Shop, 10% cashback, Online, Expires: 31 Dec 26", 540, 300, 1000, 700));
        List<Offer> o = Parser.fromNodes(w, DAY);
        assertEquals(2, o.size());
        assertEquals("Demo Shop", o.get(0).merchant); assertEquals("2026-12-31", o.get(0).expiryDate);
        assertEquals("Other Shop", o.get(1).merchant);
    }
    @Test public void oneItemPerLine() {
        List<Parser.Word> w = new ArrayList<>();
        w.add(new Parser.Word("Demo Shop", 40, 300, 500, 340));
        w.add(new Parser.Word("Other Shop", 540, 300, 1000, 340));
        w.add(new Parser.Word("8% cashback", 40, 350, 500, 390));
        w.add(new Parser.Word("10% cashback", 540, 350, 1000, 390));
        List<Offer> o = Parser.fromNodes(w, DAY);
        assertEquals(2, o.size());
        assertEquals("Demo Shop", o.get(0).merchant); assertEquals("Other Shop", o.get(1).merchant);
    }

    @Test public void specialSpacesAndHeadings() {
        List<Parser.Word> w = new ArrayList<>();
        w.add(new Parser.Word("Demo\u00a0Shop", 312, 461, 500, 530));
        w.add(new Parser.Word("10%\u00a0cash\u200bback", 312, 530, 674, 604));
        w.add(new Parser.Word("Must use link Other Shop", 312, 787, 700, 856));
        w.add(new Parser.Word("5% cashback", 312, 856, 674, 930));
        w.add(new Parser.Word("Back", 48, 1200, 200, 1270));
        w.add(new Parser.Word("3% cashback", 48, 1270, 674, 1340));
        List<Offer> o = Parser.fromNodes(w, DAY);
        assertEquals("Demo Shop", o.get(0).merchant); assertEquals(10, o.get(0).rewardValue, 0);
        assertEquals("Other Shop", o.get(1).merchant);
        assertNull(o.get(2).merchant);
    }

    @Test public void rateBeforeShopName() {
        String[] lines = {"Featured offers", "All Sports & Outdoors offers", "3.4% Cashback \u2011 see terms", "Chelsea Megastore", "3.4% Cashback \u2011 see terms Save", "Up to 5.1% Cashback \u2011 see terms", "Kitbag", "Up to 5.1% Cashback \u2011 see terms Save", "15% off At Under Armour", "Under Armour logo", "15% off At Under Armour Save", "last chance", "Grab a bargain today at Fanatics", "Fanatics", "Grab a bargain today at Fanatics Save", "Card-linked offer", "Get 2% cashback \u2011 see terms", "eBay logo", "Get 2% cashback \u2011 see terms Save"};
        List<Parser.Word> w = new ArrayList<>();
        for (int i = 0; i < lines.length; i++) w.add(new Parser.Word(lines[i], 40, 200 + i * 60, 900, 250 + i * 60));
        List<Offer> o = Parser.fromNodes(w, DAY);
        StringBuilder got = new StringBuilder();
        for (Offer x : o) got.append(x.merchant).append('=').append(x.rewardValue).append(';');
        assertEquals("Chelsea Megastore=3.4;Kitbag=5.1;Under Armour=15.0;eBay=2.0;", got.toString());
    }
}
