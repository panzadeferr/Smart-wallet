# Money Hunters Smart Wallet — Alpha 0.2

This is the ChatGPT-built PWA prototype in `our-version/`. It is kept separate from the Claude prototype at the repository root.

## Open
https://panzadeferr.github.io/Smart-wallet/our-version/

## Alpha 0.2 features
- Mobile-first dark and light appearance
- Provider-only card wallet setup (no card numbers, expiry dates or CVVs)
- Privacy-first Money Health placeholders: no invented balances or payment settings
- Local offer vault with manual text import and deletion
- Discover offers with source and verification labels
- The Smarter Move purchase checklist and local offer matching
- Card Finder entry point and comparison criteria
- Local browser storage, JSON export, reset and delete controls
- Installable PWA shell with updated offline cache

## Important limitations
- No bank accounts or Open Banking providers are connected.
- No credit bureau, Awin or impact.com integration is active.
- Balances, credit limits, utilisation, due dates and auto-pay are not available yet.
- Offer records entered by the user are unverified until checked against original terms.
- No card applications, payments or transactions are initiated.
- All sample offers are illustrative, not live benefits.
- This is a personal-use prototype, not a public financial service.

## Smart Scanner
The native Android Smart Scanner remains a separate project/specification. It is not silently enabled by this PWA and must not collect bank credentials or payment-card security details.
