# PureSMS

PureSMS is a free, open-source Android SMS application focused on privacy and local-first messaging. It contains no advertising, analytics, billing or subscription restrictions. The project is licensed under the Apache License, Version 2.0; see [LICENSE](LICENSE).

## Current functionality

- Compose/Material 3 shell with Inbox, Insights, Scheduled and Settings navigation.
- Inbox groups real sent and received SMS provider rows by normalized address, sorts by latest activity, and optionally resolves names after the user grants `READ_CONTACTS`.
- Conversation detail shows provider messages chronologically, offers a draft-preserving multiline composer, and tracks multipart send and delivery callback states when Android reports them.
- Incoming `SMS_DELIVER` PDUs are combined and inserted into Android's SMS provider with duplicate checks. Android's provider remains the authoritative source for SMS messages.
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

- SMS text and metadata are read from and, when permitted by the default role, written to Android's SMS provider. PureSMS does not upload messages.
- `READ_SMS`, `SEND_SMS` and `RECEIVE_SMS` remain declared. `READ_CONTACTS` is requested only for opt-in contact-name lookup. `READ_PHONE_STATE` is requested only when the user asks to choose a SIM.
- Multipart sending uses sent and delivery `PendingIntent` callbacks. A successful send callback is distinct from a delivery report; missing reports remain unconfirmed. Carrier/network behavior requires device testing.
- The `SMS_DELIVER` receiver parses multipart SMS, performs synchronized duplicate checks and logs provider failures without message content. It uses `goAsync()` with guaranteed `PendingResult.finish()`; Android broadcast timeouts and provider outages still require physical-device validation.
- MMS/WAP push, `WAP_PUSH_DELIVER`, `SENDTO`, `RESPOND_VIA_MESSAGE`, complete default-role eligibility and full default-handler compliance remain pending. The app does not claim complete MMS or default-handler support.
- SMS charges may apply depending on carrier and plan. Android role, runtime permission, and Google Play SMS permission policies apply. See [DEVELOPMENT_STATUS.md](DEVELOPMENT_STATUS.md) for the target SDK migration plan and device checklist.

## Architecture

The project remains a single `:app` module. `core/design/theme` owns semantic Material 3 and PureSMS color tokens, typography, spacing, shapes and theme configuration; `core/design/components` owns reusable theme-aware controls. Feature screens consume those tokens. `data/sms` separates provider, contacts and SmsManager data sources from models and the repository. Room is intentionally not used for system SMS; Hilt and other storage infrastructure are deferred until needed.

Project-wide UI rules and the theme-extension procedure are in [AGENTS.md](AGENTS.md).
