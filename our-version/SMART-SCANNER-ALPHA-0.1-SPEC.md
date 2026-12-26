# Money Hunters Smart Scanner — Android Alpha 0.1 Product & Technical Specification

**Project:** Money Hunters Smart Wallet  
**Module:** Smart Scanner  
**Version:** Alpha 0.1  
**Platform:** Native Android  
**Approach:** Hybrid — background offer-notification detection plus user-initiated screen scanning  
**Status:** Prototype specification; not yet an implemented Android application

## 1. Purpose

Smart Scanner helps a user discover, structure, verify and organise card-linked and retailer offers from apps they already use. Confirmed offers can later be shared with Money Hunters Smart Wallet for Best Card comparisons and **THE SMARTER MOVE** recommendations.

The goal is to reduce the need to manually search several banking and rewards apps. The scanner must be transparent, permission-based and privacy-first.

## 2. Product principles

1. Never ask users to give Smart Scanner their bank passwords, PINs, CVVs, one-time passcodes, recovery codes or session cookies.
2. Never store or transmit bank credentials or authenticated session tokens.
3. Do not bypass bank authentication, MFA, app security controls, anti-bot measures or technical restrictions.
4. Use official issuer APIs, authorised Open Banking providers or documented partner integrations where available and permitted.
5. Prefer on-device processing. Raw screenshots and notification text should be transient and discarded after extraction unless the user explicitly chooses otherwise for a clearly explained debugging flow.
6. Do not silently capture screens or secretly monitor app activity.
7. The user chooses which apps to monitor, can pause scanning and can delete discovered data.
8. Extracted offers are untrusted until reviewed. Never invent missing conditions or imply an offer is active when that has not been verified.
9. The deterministic offer engine calculates values. AI may explain or help structure data, but must not invent rewards, eligibility or stacking rules.
10. Alpha 0.1 must work with sample data and must not require paid APIs or subscriptions.

## 3. Hybrid discovery model

### A. Background notification scanner

Use Android `NotificationListenerService` only after the user explicitly enables Notification Access in Android Settings and sees an in-app explanation.

- Let the user select supported apps/package names to monitor.
- Inspect only notifications from selected apps.
- Filter locally for likely offer/reward content.
- Do not retain unrelated notification content.
- Do not copy OTPs, authentication codes, balances, payment alerts or personal messages into the offer database.
- Extract a candidate offer and show it in the review queue.
- Notification access is not equivalent to access to the full contents of a bank app. Some notifications may be hidden, redacted, unavailable or contain no offer details.
- Provide a persistent, obvious pause/disable control and a clear permission status.

### B. User-initiated screen scan

Use Android `MediaProjection` with the system consent flow. The user must explicitly start each scan and approve Android's capture prompt.

- Where Android supports it, let the user select a single app window.
- Capture only during the user-approved session.
- Run OCR/text recognition on-device.
- Do not upload raw screenshots.
- Discard the captured image after text extraction.
- Never run continuous or covert screen capture.
- Respect secure-window protections and inaccessible content; do not attempt to bypass them.
- Show extracted fields for user confirmation before saving.

### C. No automatic foreground-app surveillance in Alpha 0.1

Do not use Accessibility Services or broad Usage Access to detect every app launch. Do not promise automatic pop-ups whenever a bank app opens. Provide a user-invoked Scan action, notification action or optional Android Quick Settings tile only if it can be implemented through normal supported APIs.

## 4. Main screens and UX

Use a polished, premium fintech design consistent with Money Hunters Smart Wallet: deep navy surfaces, restrained emerald/green accents, clean typography, rounded cards, clear hierarchy, accessible contrast, responsive layouts, and both dark and light themes.

### Screen 1 — Scanner dashboard
- Scanner status: Off / Active / Paused.
- Notification permission status.
- Notifications checked (demonstration or real count, clearly distinguished).
- Candidate offers discovered.
- Offers needing review.
- Primary action: **Scan an offer**.
- Recent discoveries.
- Clear privacy status and pause control.

### Screen 2 — Scan an offer
- Explain what will be captured and why.
- Start Android's MediaProjection consent flow.
- Show scanning state and allow cancel.
- Explain if capture is unavailable or blocked.
- Never simulate a successful real scan with fake results without labelling them as demo data.

### Screen 3 — Offer review
Show extracted fields, confidence/verification state and source:
- Merchant / retailer
- Issuer or source app
- Reward amount or percentage
- Reward type (cashback, statement credit, points, miles, discount, other)
- Minimum spend
- Maximum reward / cap
- Currency
- Start date and expiry date
- Activation required: Yes / No / Unknown
- Eligible payment method / card, if stated
- Exclusions and terms
- Stacking restrictions, if known
- Source method: notification / user-approved screen scan / official integration / manual entry
- Extraction confidence and fields requiring confirmation

Actions: Save offer, Edit details, Discard. User confirmation is required.

### Screen 4 — Offer library
Tabs or filters:
- New / Needs review
- Confirmed
- Expired
- Archived
- Duplicates

Show source, status, expiry, issuer and reward. Detect likely duplicates but do not silently merge offers with materially different terms.

### Screen 5 — Privacy & permissions
- Notification access status and Settings shortcut.
- Selected monitored apps.
- Screen scanning is user-initiated.
- Pause all scanning.
- Delete all scanner data.
- Clear explanation of what is read, processed, saved and not collected.
- No bank credentials are requested or stored.

## 5. Offer data model

Use a local Room database. Suggested entity:

```kotlin
data class OfferEntity(
    val id: String,
    val merchantName: String?,
    val issuerName: String?,
    val sourcePackage: String?,
    val sourceMethod: String,
    val rewardType: String?,
    val rewardValue: Double?,
    val currency: String?,
    val minimumSpend: Double?,
    val maximumReward: Double?,
    val startDate: String?,
    val expiryDate: String?,
    val activationRequired: String, // YES, NO, UNKNOWN
    val eligibleCard: String?,
    val terms: String?,
    val exclusions: String?,
    val stackingNotes: String?,
    val confidence: Double?,
    val reviewStatus: String, // NEEDS_REVIEW, CONFIRMED, DISCARDED, EXPIRED
    val createdAt: Long,
    val updatedAt: Long
)
```

Do not store raw screenshots, full notification payloads, passwords, PINs, CVVs, OTPs, bank session cookies or access tokens in this entity or elsewhere.

Use nullable fields for information that was not found. Never convert unknown to false or zero.

## 6. Offer extraction and validation

Alpha 0.1 should use on-device OCR and deterministic parsing rules. Avoid paid AI APIs.

Examples to parse:
- “Spend £500, get £100 back”
- “5% cashback up to £30”
- “Earn 2 points per £1”
- “Offer ends 31 January”

Important parsing requirements:
- Distinguish minimum spend from reward amount.
- Correctly parse comma-separated amounts (e.g. £1,000).
- Distinguish a percentage from a fixed reward.
- Identify currency and avoid assuming GBP if not shown.
- Preserve unknown expiry/activation/eligibility as Unknown.
- Do not infer the merchant solely from an unrelated number.
- Require user review for ambiguous or low-confidence extraction.
- Do not calculate a guaranteed saving where the offer is conditional.

## 7. Architecture and suggested stack

- Kotlin
- Jetpack Compose
- MVVM or clean, small modular architecture
- Room for local structured offer data
- DataStore for settings
- Android Keystore only if a future feature genuinely needs a local secret
- NotificationListenerService for explicitly authorised notification access
- MediaProjection for user-approved screen capture
- On-device OCR (for example, ML Kit Text Recognition, subject to current terms and SDK compatibility)
- Coroutines and Flow
- No backend required for Alpha 0.1
- No paid API required for Alpha 0.1

Keep scanner functionality in a separate Android module/project initially. Do not overwrite or modify the existing Claude PWA or the existing ChatGPT PWA unless explicitly requested.

## 8. Integration with Money Hunters Smart Wallet

For Alpha 0.1, provide a clean export/import boundary, such as a versioned JSON export or shared local interface. Do not assume the PWA can directly access Android Room.

Later integration should send only confirmed offer fields to Smart Wallet. Smart Wallet can then use its deterministic comparison engine to support:
- Best Card: which configured card gives the best result.
- THE SMARTER MOVE: additional steps such as activating an eligible issuer offer, starting a purchase through a shopping portal, checking Airtime Rewards or Zilch, subject to verified terms and stacking rules.

Never claim that offers stack unless the terms establish that they do.

## 9. Alpha 0.1 delivery scope

Must have:
- Native Android app shell and navigation.
- Premium dark and light themes.
- Dashboard with clearly labelled demo data.
- Permission explanation and status.
- Notification listener implementation with local filtering and user-selected apps.
- Candidate-offer review queue.
- User-initiated MediaProjection flow.
- On-device OCR pipeline.
- Offer parser for fixed reward, percentage, minimum spend, cap and dates.
- Edit / confirm / discard workflow.
- Room persistence for structured offers.
- Duplicate detection.
- Privacy settings, pause and delete controls.
- Sample notifications and sample screenshots/test fixtures.
- Unit tests for parser edge cases.
- README with build/run instructions and known limitations.

Out of scope:
- Bank credential collection or storage.
- Automated bank login or session replay.
- MFA/OTP handling.
- Scraping private authenticated bank pages without a documented, authorised integration.
- Accessibility Service surveillance.
- Covert screen recording.
- Automatic offer activation or purchases.
- Background app-opening detection.
- Live issuer coverage claims without testing.
- Paid AI APIs or subscriptions.
- Cloud upload of raw screenshots or notifications.

## 10. Acceptance tests

1. App launches and displays a clear demo/real-data distinction.
2. Without Notification Access, notification scanning is Off and no notification content is read.
3. After permission, only selected app notifications are considered.
4. An unrelated notification is discarded without being stored.
5. A notification containing an OTP or authentication code is not stored as an offer.
6. A candidate notification offer is shown for review, not automatically marked confirmed.
7. Screen capture cannot begin before the user taps Scan and accepts Android's system prompt.
8. The scan can be cancelled.
9. OCR works on supplied sample fixtures without a network connection.
10. “Spend £500, get £100 back” parses minimum spend £500 and reward £100.
11. “Spend £1,000, get £100 back” parses £1,000 correctly.
12. “5% cashback up to £30” parses 5% and cap £30.
13. Missing expiry and activation remain Unknown.
14. User can edit, confirm or discard a candidate.
15. Confirmed offers survive app restart.
16. User can pause monitoring and delete local scanner data.
17. No credentials, OTPs, screenshots or full notification payloads are written to persistent storage or sent to a server.
18. Build and tests run using documented instructions.

## 11. Important implementation caveats

Android OS versions, manufacturer customisations and bank apps may restrict what notifications or screen content are available. Some banking apps may use secure windows that block capture. Notification access may expose sensitive notification content to the app, so minimise access, filter locally and explain the permission clearly. Google Play policy and Android permission requirements must be checked against the exact implementation before distribution.

The prototype must report these limitations honestly. It must not claim universal bank-app scanning or complete offer coverage.
