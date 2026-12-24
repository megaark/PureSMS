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
