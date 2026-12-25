# Money Hunters Smart Wallet — PWA Alpha 0.1

A mobile-first, installable Progressive Web App prototype. It is deliberately local-first and uses browser `localStorage`; it does not connect to a bank or send wallet records to a server.

## Included
- Responsive dashboard with dark and light themes.
- Cards: add, edit, delete; configure issuer, product, annual fee, cashback, points earn rate, point value and ownership.
- Offers: add, edit, delete; fixed cashback, percentage cashback or points; minimum spend, cap, expiry, activation, source, status, optional eligible card and terms.
- Deterministic best-card comparison: base cashback + configured points value + first eligible saved offer; checks exact normalised merchant match, owned cards, issuer/card, minimum spend, activation, expiry and status; caps cashback.
- Bonus tracker based on posted transactions; pending transactions excluded; negative posted refunds reduce progress using the qualifying purchase date.
- Transactions: add, edit and delete.
- Offline app shell via service worker; installable on supported browsers.

## Run locally
Because service workers require HTTPS or localhost, do not open `index.html` directly. From this folder run:

```bash
python3 -m http.server 8080
```

Then open `http://localhost:8080` in a browser. For phone testing, deploy the folder to an HTTPS host (for example GitHub Pages or your existing website hosting). On Android Chrome use the browser menu → **Install app** / **Add to Home screen**.

## Important prototype limits
- Demo cards and offers are illustrative and unverified. Edit them to match real issuer terms before relying on comparisons.
- Browser localStorage is not encrypted, is specific to this browser/device, and can be cleared by browser data cleanup. Do not store bank passwords, full card numbers, CVV or other credentials.
- No bank connections, notification access, OCR, email imports, Money Hunters feed sync, location alerts, AI assistant or cloud sync.
- Annual fees are shown on card records but not amortised into individual purchase recommendations.
- Only the first eligible matching offer per card is included; offers are not stacked.
- The dashboard potential-rewards figure is an illustrative headline, not a guaranteed or transaction-specific forecast.
- This PWA is a testable alpha, not a regulated financial product. Always verify issuer terms.

## Moving to Android
Once the PWA behaviour and calculations are accepted, the reward rules and data model can be ported to the Kotlin/Room app. The PWA is a working prototype, not an Android APK.
