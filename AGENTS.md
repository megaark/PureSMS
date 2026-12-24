# PureSMS project rules

## UI and design system

- Every screen must use the centralized PureSMS design system in `app/src/main/java/com/puresms/app/core/design`.
- Never hardcode theme colors inside feature screens. Use Material color roles or semantic PureSMS color tokens.
- Never introduce independent typography definitions in a feature. Extend `PureSmsTypography`/Material typography centrally instead.
- Reuse existing design-system components where practical; add shared components to `core/design/components` rather than duplicating screen controls.
- When a new visual requirement appears, add or extend semantic theme tokens centrally before using it in a screen.
- All screens must work in light, dark, and AMOLED themes. Custom theme choices must not require rewriting screen composables.
- Maintain accessibility: meaningful content descriptions, usable touch targets, readable text, and adequate contrast for text/background pairs.
- Use centralized spacing and shape tokens. Do not scatter arbitrary `dp`, corner radii, or shape literals through feature screens.
- Keep placeholder features honest; do not fabricate SMS, analytics, or insights data.

## Adding a theme or visual preference

1. Add semantic color roles to `PureSmsColorScheme` and define appropriate light, dark, and AMOLED values in `PureSmsThemeDefaults`.
2. Check text contrast for all affected foreground/background pairs. Keep custom palette decoding and accent foregrounds contrast-safe.
3. If the requirement concerns typography, spacing, or shapes, extend the corresponding central token/config type and apply it in `PureSmsTheme`; do not style individual screens independently.
4. Add reusable controls in `core/design/components`; feature screens should consume tokens and components only.
5. Persist user-selectable settings in `PureSmsThemeSettingsStore` (DataStore), with safe defaults for missing/invalid values. Keep theme preferences separate from Android SMS provider data and callback state.
6. Add unit tests for defaults, serialization/restoration, invalid settings, contrast, and reactive changes. Verify light, dark, and AMOLED behavior without changing screen composables.
7. Update this document and `DEVELOPMENT_STATUS.md` when the theme extension changes project rules or capabilities.

## SMS safety and verification

- Android's SMS provider is authoritative for message history. Do not invent messages or represent missing callbacks as confirmed delivery.
- Avoid logging SMS text, phone numbers, or other message content. Report operational receiver/provider failures without sensitive payloads.
- Preserve `PendingResult.finish()` in `finally` for asynchronous broadcast work and keep that work bounded.
- Keep callback PendingIntents explicit, uniquely identified, and immutable unless Android's API requires mutability.
- Treat permission revocation, default SMS role changes, missing subscriptions, and provider failures as normal recoverable conditions.
- Do not claim complete MMS or default SMS handler support without implementing and validating every required entry point on devices.
- Run `./gradlew :app:assembleDebug` and `./gradlew :app:testDebugUnitTest` after changes; state clearly when device testing was not performed.
- Request `ROLE_SMS` only after a clear user action and an honest MMS-risk warning; static manifest eligibility is not proof of working handler behavior or Play approval.
- Gate every SMS provider read/write and SMS send on the currently held default SMS role and the relevant runtime permission. Do not prompt for restricted SMS permissions before role acquisition; contacts and phone-state permissions stay independently user-triggered.
- Keep `WAP_PUSH_DELIVER` protected and narrowly matched. Until MMS is implemented, never create a fabricated MMS provider row or claim that a failed/unsupported result forwards or preserves content. Record an explicit, content-free failure notice where possible and document notification/permission limitations.
- Keep diagnostics free of SMS bodies and phone numbers. When a role or permission is lost, clear/refrain from reading restricted provider data and treat callbacks/provider failures as recoverable.

## Smart Inbox and on-device classification

- All SMS classification must run locally on the Android device. Never add cloud inference, remote classification APIs, message-content uploads, or analytics containing message content.
- Clearly call deterministic keyword/regex logic a local rule-based classifier, not AI or machine learning. Do not add a model/runtime dependency without measuring packaged size, memory, battery, inference latency, and supported Android versions.
- Keep Android's SMS provider authoritative. Store only app-specific category/rule/preferences metadata in local storage; do not duplicate message bodies or OTP values there.
- Treat Banking content as sensitive: automatic detection is off by default/configurable, and no transaction amounts/balances, financial profiles, activity aggregation, or financial summaries are allowed without a separately approved milestone and explicit opt-in.
- Never log SMS bodies, sender addresses, or OTP values. OTP extraction must be conservative, user-correctable, user-copy-only, and never auto-forwarded/deleted or placed in notification previews.
- Spam classification is only a local label. Never automatically block or delete on a spam decision; keep Android-supported blocking as a separate user-confirmed action and make no guarantee that it prevents every future message.
- Sender rules match normalized addresses but do not authenticate sender identity. Keep message-level corrections, sender-rule precedence, edits/removal, and undo explicit and testable.
- Smart Inbox screens, correction dialogs, settings, category chips, and controls must use the centralized PureSMS theme and semantic spacing/tokens.
