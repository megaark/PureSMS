# PureSMS

PureSMS is a free, open-source Android SMS application focused on privacy and local-first messaging. It contains no advertising, analytics, billing or subscription restrictions. The project is licensed under the Apache License, Version 2.0; see [LICENSE](LICENSE).

## Current functionality

- Compose/Material 3 shell with Inbox, Insights, Scheduled and Settings navigation.
- Smart Inbox classifies real SMS provider rows locally into Personal, OTP, Banking, Promotions, Services, Spam/Suspicious, or Unknown; All and category counts use provider rows. Users can filter messages, correct categories, create sender rules, reorder/hide categories, and undo the latest correction.
- OTP recognition uses conservative local patterns; a nearby code is extracted only when explicit OTP wording has exactly one plausible numeric candidate. Copy is user-triggered. No OTP is automatically forwarded, deleted, or placed in notification previews.
- Banking auto-classification is off by default and can be disabled. It only recognizes local wording; it does not extract amounts/balances, construct financial profiles, aggregate activity, or create financial summaries. User-entered categories/rules remain explicit user choices.
- Conversation detail shows provider messages chronologically, offers a draft-preserving multiline composer, and tracks multipart send and delivery callback states when Android reports them.
- Incoming `SMS_DELIVER` PDUs are combined and inserted into Android's SMS provider with duplicate checks. Android's provider remains the authoritative source for SMS messages.
- SMS role acquisition is explicit and user-driven through Android's role UI. SMS provider reads and writes are gated on the active role; restricted SMS permission prompts occur only after role acquisition.
- Android's required `SENDTO`, `RESPOND_VIA_MESSAGE`, `SMS_DELIVER`, and protected MMS WAP-Push manifest entry points are present. Their static presence is not proof of complete default-handler functionality or MMS support.
- Incoming MMS remains unsupported. PureSMS does not download, save, or create an MMS message row. A WAP-Push attempt records a count-only local reminder and tries to notify the user; notification permission/device behavior can prevent notification delivery. Android does not guarantee forwarding or preservation in another app.
- Light, dark, AMOLED and system theme modes are selectable and persisted. Accent, custom palette, font, typography scale, spacing and shape preferences restore from Preferences DataStore and apply reactively.
- A SIM chooser displays active subscription and carrier labels when Android grants `READ_PHONE_STATE`; selections are remembered per conversation, with a safe system-default fallback.

Insights and scheduled messaging remain honest placeholders. No sample messages or fabricated statistics are shown. See [DEVELOPMENT_STATUS.md](DEVELOPMENT_STATUS.md) for limitations and pending work.

## Build

- Android Studio with Android SDK Platform 36 (or a compatible newer stable platform)
- JDK 17

On Windows:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## SMS and privacy notes

- SMS text and metadata are read from and, when permitted by the default role, written to Android's SMS provider. See [PRIVACY_POLICY.md](PRIVACY_POLICY.md) for a draft that still requires release, dependency, legal and privacy review; it is not a verified public policy.
- `READ_SMS` and `SEND_SMS` are requested only after the SMS role is held and when the feature needs them. `RECEIVE_SMS` is declared for SMS delivery. `READ_CONTACTS` is requested only for opt-in contact-name lookup. `READ_PHONE_STATE` is requested separately when the user asks to choose a SIM. MMS permissions are not requested for the deferred MMS feature.
- Multipart sending uses sent and delivery `PendingIntent` callbacks. A successful send callback is distinct from a delivery report; missing reports remain unconfirmed. Carrier/network behavior requires device testing.
- The `SMS_DELIVER` receiver parses multipart SMS, performs synchronized duplicate checks and logs provider failures without message content. It uses `goAsync()` with guaranteed `PendingResult.finish()`; Android broadcast timeouts and provider outages still require physical-device validation.
- The WAP-Push receiver is required for role-component eligibility but only reports unsupported delivery; MMS handling remains incomplete. PureSMS does not claim complete MMS, complete default-handler compliance, or Google Play approval. Do not select PureSMS as the active default messaging app on devices where MMS delivery is required.
- SMS charges may apply depending on carrier and plan. Android role, runtime permission, and Google Play SMS permission policies apply. See [DEVELOPMENT_STATUS.md](DEVELOPMENT_STATUS.md) for the target SDK migration plan and device checklist.
- Smart Inbox uses deterministic on-device rules, not machine learning or an AI model. There is no model/runtime dependency, remote inference, or classifier service. App-specific SQLite stores only classification metadata and preferences, not duplicate SMS bodies. See [PRIVACY_POLICY.md](PRIVACY_POLICY.md) for the current draft and data-flow boundaries.

## Architecture

The project remains a single `:app` module. `core/design/theme` owns semantic Material 3 and PureSMS color tokens, typography, spacing, shapes and theme configuration; `core/design/components` owns reusable theme-aware controls. Feature screens consume those tokens. `data/sms` separates provider, contacts and SmsManager data sources from models and the repository; `data/smartinbox` contains the pure local classifier and app-private SQLite metadata store. The Android SMS provider remains authoritative and full SMS messages are not copied into the classification database. See [ROLE_SMS_SMS_FIRST_FEASIBILITY.md](ROLE_SMS_SMS_FIRST_FEASIBILITY.md) for role/MMS boundaries and [DEVELOPMENT_STATUS.md](DEVELOPMENT_STATUS.md) for migration and device-validation plans.

Project-wide UI rules and the theme-extension procedure are in [AGENTS.md](AGENTS.md).
