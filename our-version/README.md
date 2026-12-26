# Money Hunters Smart Wallet — Merge Preview

This folder is a separate prototype and does not replace the original Claude version at the repository root.

## Open
https://panzadeferr.github.io/Smart-wallet/our-version/

## Features in this preview
- Mobile-first dark and light themes
- Dashboard and sample card wallet
- Nearby offers demonstration
- Best-card comparison against manually configured sample offers
- Travel & Shopping offers
- Spending bonus tracker
- Scripted AI assistant demonstration
- Insights, transaction history and refund toggles
- Browser-local persistence and basic offline shell

## Important
All card rewards and offers in this preview are illustrative demonstration data. They are not verified live benefits. The assistant is scripted, nearby shops are sample data, and no bank accounts are connected. Data is stored in this browser only.


## Smart Scanner Android prototype

The Android scanner is specified separately so it can be built and tested without changing this PWA:

- [Smart Scanner Alpha 0.1 specification](SMART-SCANNER-ALPHA-0.1-SPEC.md)
- [Independent AI build prompt](SMART-SCANNER-INDEPENDENT-AI-BUILD-PROMPT.md)

The scanner is a separate native Android project, not part of this browser PWA. Its hybrid design uses user-authorised notification filtering and user-initiated screen scanning. It does not collect bank credentials.
