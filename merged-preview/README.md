# Money Hunters Smart Wallet — Merged Preview 0.1

A separate, testable merge preview. It does not replace Claude's root build, Gemini's source, or the previous `our-version/` prototype.

## Included
- Deterministic card comparison and offer eligibility engine from the available Alpha PWA source: merchant matching, owned-card checks, base rewards, minimum spend, caps, expiry, activation and offer status.
- Compact dashboard/KPI layout, card-provider visual treatment and guided card setup, using design assets currently available in the repository.
- Local offer vault, editable card records, bonus tracker and transaction activity.
- Dark and light themes, local browser persistence and offline shell.
- Privacy-first notice and honest prototype limitations.

## Test
https://panzadeferr.github.io/Smart-wallet/merged-preview/

Use demo data only as an illustration. Edit card reward assumptions and offer terms to match your real products. Do not enter bank passwords, full card numbers, CVVs or other security credentials. This preview does not connect to banks, credit bureaus, Awin, impact.com or any live offer feed.

## Known limits
- No live bank balances, credit utilisation, due dates or Direct Debit settings.
- No credit bureau integration or card application/referral flow.
- No live affiliate feeds or verified community offers.
- No OCR, notification scanning or email ingestion yet.
- Reward estimates depend on details entered by the user and must be checked against issuer terms.
- Annual fees are recorded but not amortised into per-purchase recommendations; only the first eligible offer per card is included and offers are not stacked.
