# Build Brief for an Independent AI — Money Hunters Smart Scanner Android Alpha 0.1

You are an expert Android product designer and Kotlin engineer. Build a working native Android prototype called **Money Hunters Smart Scanner**, part of the Money Hunters Smart Wallet ecosystem.

I am a beginner and do not want a conceptual answer only. I want you to create the actual Android project, source files, build configuration, tests and clear instructions to run it on a physical Android phone or emulator. Make sensible decisions without asking me to code.

## Product goal

The app helps users discover offers inside bank, card and retailer apps and organise them in one private offer library. It uses a **hybrid approach**:

1. Background detection of relevant notifications from apps the user explicitly selects and authorises.
2. User-initiated screen scanning when the user opens an offer in another app and taps Scan in Smart Scanner. Android must show its own screen-capture permission prompt.

The purpose is to reduce manual checking across bank apps. We want to investigate the most comprehensive legitimate ways to retrieve issuer offers, but we do NOT want to collect bank login details.

## Critical security rules — non-negotiable

- Never ask for or store bank usernames, passwords, PINs, CVVs, OTPs, recovery codes, session cookies or reusable authenticated tokens.
- Never automate bank login, bypass MFA, defeat app protections, evade anti-bot controls or replay private sessions.
- Do not send raw screenshots or full notification payloads to an AI service or cloud.
- Process locally wherever possible. Discard screenshots after OCR.
- Notification access must be explicitly enabled by the user and limited to user-selected apps. Filter locally and discard unrelated content.
- Do not store OTPs, security codes, balances, transaction alerts or unrelated messages.
- Screen capture must only happen after the user initiates it and accepts Android's system MediaProjection prompt.
- Do not use Accessibility Services or broad app-usage surveillance to detect app openings.
- Do not claim that every bank app can be scanned. Secure windows, notification redaction and issuer restrictions may prevent access.
- Make privacy permissions and data deletion obvious and accessible.
- No paid APIs, subscriptions or backend are required for the first prototype.

## Design direction

Create a premium fintech interface consistent with Money Hunters Smart Wallet:
- Deep navy / midnight blue surfaces.
- Emerald and green accents used sparingly.
- Modern, clear typography and rounded cards.
- Excellent readability on Android phones.
- Both dark and light themes.
- Simple navigation and clear status labels.
- Do not cram too many bottom navigation items together.
- Distinguish real findings from demonstration data.

## Main screens

### 1. Scanner dashboard
- Status: Off / Active / Paused.
- Notification access status.
- Selected apps being monitored.
- Number of notifications checked (only if real).
- Candidate offers found.
- Offers needing review.
- Large Scan an offer button.
- Recent discoveries.
- Pause scanner control.

### 2. Scan an offer
- Explain exactly what screen content may be captured.
- User taps Scan.
- Launch Android MediaProjection consent.
- Support single-app/window capture where the OS supports it.
- Show scanning progress and Cancel.
- Run on-device OCR.
- Discard the image immediately after text extraction.
- Handle permission denial, secure-window blocking and no-text results gracefully.

### 3. Review detected offer
Extract and display:
- Merchant
- Issuer/source app
- Reward amount or percentage
- Reward type (cashback, statement credit, points, miles, discount)
- Minimum spend
- Reward cap
- Currency
- Start and expiry dates
- Activation required: Yes / No / Unknown
- Eligible card/payment method
- Terms, exclusions and stacking notes
- Source method (notification or screen scan)
- Confidence and fields needing review

Actions: Save/Confirm, Edit, Discard. Never silently confirm uncertain data.

### 4. Offer library
- Needs review
- Confirmed
- Expired
- Archived
- Duplicate candidates
- Search/filter by issuer, retailer, status and expiry.
- Show where each offer came from.

### 5. Privacy & permissions
- Notification access status and Android Settings shortcut.
- App selection for notification monitoring.
- Screen scanning is user initiated.
- Pause all scanning.
- Delete all local scanner data.
- Plain-English explanation of what is read, processed, retained and never collected.

## Notification scanning

Implement Android NotificationListenerService correctly:
- Provide an in-app rationale before directing the user to Notification Access settings.
- Monitor only selected package names.
- Extract only candidate offer text.
- Ignore unrelated notifications.
- Explicitly reject likely OTP/security/authentication notifications.
- Do not persist full notification objects or raw notification text.
- Create a structured candidate and show it in the review queue.
- Do not promise full bank offer catalogue access through notifications.

For demo/testing, provide sample notification fixtures so I can test without linking real accounts.

## Screen scanning

Implement MediaProjection using Android's supported consent flow:
- No capture until user presses Scan and grants permission.
- Use single-app capture if supported by the Android version/device.
- OCR locally (e.g. ML Kit Text Recognition if compatible, or another suitable on-device OCR library).
- Never upload the screenshot.
- Delete image buffers after processing.
- Explain when secure content cannot be captured.
- Do not try to bypass secure-window restrictions.

## Offer extraction correctness

Use deterministic parsing and tests. Do not use the first number found as the reward.

Examples:
- “Spend £500, get £100 back” → minimum spend £500; reward £100.
- “Spend £1,000, get £100 back” → minimum spend £1,000; reward £100.
- “5% cashback up to £30” → reward 5%; cap £30.
- “Earn 2 points per £1” → 2 points per £1, not £2 cashback.
- “Offer ends 31 January” → expiry date, but year may need confirmation.
- Missing conditions must remain Unknown, not be guessed.

Support GBP, EUR and USD symbols without assuming currency if none is present. Make low-confidence fields visibly editable and require review.

## Technical choices

Prefer:
- Kotlin
- Jetpack Compose
- MVVM or a small clean architecture
- Room
- DataStore
- Kotlin Coroutines / Flow
- Android NotificationListenerService
- Android MediaProjection
- On-device OCR
- Unit tests for parsing and filtering
- No backend for Alpha 0.1

Keep code modular, readable and documented. Include Android manifest permissions and service declarations correctly. Use current stable dependency versions compatible with the project's chosen Android Gradle Plugin/Kotlin versions; explain version choices.

## Offer data model

Create a structured local offer model with nullable fields for unknown values:
- id
- merchantName
- issuerName
- sourcePackage
- sourceMethod
- rewardType
- rewardValue
- currency
- minimumSpend
- maximumReward
- startDate
- expiryDate
- activationRequired (YES / NO / UNKNOWN)
- eligibleCard
- terms
- exclusions
- stackingNotes
- confidence
- reviewStatus (NEEDS_REVIEW / CONFIRMED / DISCARDED / EXPIRED)
- createdAt / updatedAt

Never persist raw screenshots, credentials, OTPs, complete notification payloads or session data.

## Smart Wallet integration

For the first version, provide an export/import interface such as versioned JSON for confirmed offers. Document the schema. Do not assume a PWA can directly read Android Room. Later, Smart Wallet will use confirmed offers for:
- Best Card — calculate which configured card is best.
- THE SMARTER MOVE — identify extra reward steps such as activating an eligible issuer offer, starting a purchase through an eligible shopping portal, checking Airtime Rewards or Zilch, subject to verified terms and stacking rules.

Do not claim rewards stack unless terms support it.

## Alpha 0.1 deliverables

1. Complete Android Studio project.
2. Kotlin source code and Compose UI.
3. Room entities/DAO/database.
4. Notification listener and settings flow.
5. User-initiated MediaProjection and OCR flow.
6. Deterministic offer parser and validation.
7. Review/edit/confirm/discard flow.
8. Offer library with duplicate candidates.
9. Privacy settings and delete/pause controls.
10. Sample data and test fixtures.
11. Unit tests, especially for amount parsing and OTP filtering.
12. README with build, install and test instructions.
13. Known limitations and permission explanation.
14. A debug APK or a reproducible Gradle build if your environment supports it.

## Acceptance tests

- App builds and launches.
- Demo data is labelled.
- No notification reading before user permission.
- Only selected apps are monitored.
- OTP/security notifications are not saved.
- Unrelated notifications are discarded.
- Screen capture requires a user tap and Android consent.
- Capture can be cancelled.
- OCR runs locally.
- No screenshot or raw notification content is uploaded or persistently stored.
- Correctly parse minimum spend and reward separately.
- Correctly parse £1,000.
- Correctly parse percentage and cap.
- Unknown dates/activation remain unknown.
- User can edit, confirm and discard.
- Confirmed offers persist after restart.
- Pause and delete controls work.
- No credentials are requested or stored.
- README explains device/Android limitations honestly.

## How to work

First inspect the repository and existing project structure. Do not overwrite unrelated files or the existing Smart Wallet PWA. Put the Android prototype in a clearly separate directory such as `android-scanner/` or a separate repository if instructed. Work in small, verifiable steps. Run Gradle build and tests; fix errors rather than merely describing them. If you cannot run an Android build in your environment, state that clearly and provide exact local build commands.

At the end, report:
- What you created.
- Exact project directory.
- Build/test results.
- Any unimplemented features.
- How I can install and test it.
- Any Android permissions I must grant manually.

Build a real prototype, not just mock-up screenshots.
