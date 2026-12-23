# PureSMS development status

## Milestone 3 — persistence, reliability and hardening

### Completed in this milestone

- Persisted theme mode, custom accent and foreground color, custom palette, font selection, typography scale, spacing scale/tokens, and shape scale/tokens in a dedicated Preferences DataStore. Missing or malformed values fall back safely; invalid custom palettes are discarded if important text pairs fail WCAG AA contrast checks.
- Theme state remains a `StateFlow`; settings are applied immediately, restored on startup, and saved independently of the Android SMS provider.
- Added Settings controls for theme mode, centrally defined accent presets, font family, text size, and shape roundness. No feature screen owns theme color, typography, spacing, or shape literals.
- Added `AGENTS.md` with permanent design-system requirements and a theme-extension procedure; audited feature screens and moved accent values into central theme defaults.
- Added a runtime SIM chooser to new-message composition and conversation replies. Active subscription labels include SIM slot, carrier and Android display name when available. Per-conversation choices are remembered, unavailable IDs fall back to an active conversation SIM, then a sole active SIM, then Android's default. `READ_PHONE_STATE` is requested only when the user asks to choose a SIM.
- Hardened inbound `SMS_DELIVER`: short asynchronous work uses `goAsync()`, always calls `PendingResult.finish()`, catches scheduling/provider failures, and logs operational errors without SMS content or phone numbers. Provider duplicate checks and inserts are synchronized within the process; a null query now fails closed rather than skipping duplicate detection.
- Hardened send callback metadata persistence: failure to commit callback state stops submission rather than sending without reliable callback aggregation. Callback/provider failures are logged without message content. Callback `PendingIntent`s remain explicit and immutable, with request-specific data URIs.
- Inbox and Settings refresh permission/default-role state when returning to the foreground. Content observer cleanup remains tied to Flow collection via `awaitClose`.
- Added tests for theme preference serialization/restoration and invalid values, reactive ViewModel updates, contrast rejection, multipart edge cases and callback ordering, and SIM-selection fallback logic.
- Added a root `.gitignore` for build output, local configuration, signing material and credentials. Git was not initialized in the supplied directory; it will be initialized and a milestone commit created only after final verification.

### SMS reliability review and remaining caveats

- Multipart incoming content is assembled from Android's `Telephony.Sms.Intents.getMessagesFromIntent()` results in the order Android provides. This code does not independently decode 3GPP/3GPP2 concatenation headers; modem/PDU ordering still needs device testing.
- Incoming duplicate detection matches exact address, timestamp, body, and subscription when available. The process-level lock closes concurrent receiver races within this app process; Android's provider query/insert sequence is not a cross-process transaction.
- Broadcast work is completed with `PendingResult.finish()` in a `finally` block. `goAsync()` does not grant unlimited time or survive every process kill; there is no durable retry queue for an unavailable SMS provider. Failures are no longer silently swallowed, but hardware testing is required for timeout/provider failure scenarios.
- Send callbacks use a unique request ID and data URI per message/action/part and `FLAG_IMMUTABLE`. Per-part state distinguishes submission, sent, delivered, send failure and delivery failure. Delivery reports may never arrive; missing reports are not treated as delivered.
- Duplicate taps are blocked while a send is submitting. A removed/invalid SIM now produces a recoverable selection error; carrier rejection, lost callbacks and provider failure remain possible.
- Provider observer registration is scoped to active collection and unregistered in `awaitClose`. Runtime permission errors are surfaced by Inbox/Conversation. Foreground refresh checks permissions again after returning from Settings.
- Default SMS role changes are reflected in Settings and trigger inbox refresh. This is not a full role/permission compliance implementation: SMS permissions are declared, not all role-entry points exist, and Play distribution must not be considered compliant based on this milestone.

### Known product limitations

- **Not a complete default SMS/MMS handler.** `WAP_PUSH_DELIVER`, MMS processing, the complete `SENDTO`/`RESPOND_VIA_MESSAGE` entry points, default-role eligibility, notification behavior, and full role lifecycle validation remain incomplete. No complete MMS support is claimed.
- Non-default sending remains dependent on Android permissions and available platform behavior. Non-default sends may not create a provider-backed history row.
- SMS provider writes are supported only while PureSMS is the default handler. Android/provider and carrier behavior can vary by device and OEM.
- Dual-SIM selection depends on device telephony support and `READ_PHONE_STATE` approval. When unavailable or denied, Android's default subscription is used. Physical hot-swap and eSIM behavior are not tested.
- Insights and scheduled messaging remain honest placeholders. No sample messages, invented insights, advertising, billing, subscriptions, analytics or AI features were added.
- No physical-device or emulator testing was performed for this milestone.

## Android compatibility and target SDK migration plan

### Current configuration (reviewed, not changed)

- `minSdk = 26`, `compileSdk = 36`, `targetSdk = 28` in `app/build.gradle.kts`.
- Current checked-in toolchain: Android Gradle Plugin 8.13.2, Gradle 8.13, Kotlin 2.0.21, JDK 17. The installed SDK/build already compiles against API 36; changing `targetSdk` changes runtime behavior and is not equivalent to changing `compileSdk`.
- Android's current Play target-level guidance says new apps and updates must target API 36 or later from August 31, 2026; existing-app availability also has a minimum target requirement. Confirm the current Play Console deadline and any exceptions before release: [Google Play target API requirements](https://developer.android.com/google/play/requirements/target-sdk).

### Recommended staged work before changing `targetSdk`

1. Complete default-SMS role eligibility and its lifecycle first: declare/test required `SENDTO` schemes, `RESPOND_VIA_MESSAGE`, SMS/MMS delivery entry points, and required user-visible behavior. The current app is explicitly incomplete and must not claim Play policy compliance.
2. Audit runtime permissions on supported Android versions. Request the SMS role before SMS permission prompts where required; stop using SMS data immediately after losing the role. Review `READ_SMS`, `RECEIVE_SMS`, `SEND_SMS`, and the optional `READ_PHONE_STATE` chooser permission against Play's restricted-permission policy and submit a declaration only if eligible. See [Default handler permissions](https://developer.android.com/guide/topics/permissions/default-handlers) and [Play SMS/Call Log policy](https://support.google.com/googleplay/android-developer/answer/10208820).
3. Keep `compileSdk` 36 and validate the present JDK 17 / AGP 8.13.2 / Gradle 8.13 toolchain against the selected Android Studio stable release and every dependency. Upgrade the toolchain only if the required target or dependency requires it; pin compatible versions and run clean builds.
4. Test target behavior in stages (API 28 baseline, API 29 role-based default handling, API 31+ pending intent/export behavior, API 33 permission/notification behavior where applicable, API 35 edge-to-edge changes, then API 36). Update system-bar/insets handling before targeting API levels that enforce edge-to-edge.
5. Keep `SMS_DELIVER` processing bounded. Android background limits apply to app work; SMS delivery broadcasts receive special system treatment but do not make `goAsync()` unbounded. If durable retry is needed, design and privacy-review a minimal encrypted/short-lived staging mechanism before adding a worker. Do not rely on a background service to keep the receiver alive.
6. On API 29+, use `RoleManager` and re-check role state on return; retain the legacy role request only for older supported API levels. Test role acquisition/loss, permission revocation, provider access, and incoming message behavior. Do not imply full compliance until all required handler components work.

This plan deliberately does **not** change target or major toolchain versions without staged compatibility and device validation.

## Manual physical-device testing checklist

- [ ] Install on a single-SIM phone, a dual-SIM phone, and (if available) an eSIM/multi-profile device; verify no-telephony behavior remains graceful.
- [ ] Check displayed SIM slot/carrier labels, permission denial/regrant, remembered selection per conversation, a single-SIM fallback, Android-default choice, SIM removal/hot swap, and sending after a selected SIM disappears.
- [ ] Send a short SMS and a multipart SMS to a controlled test phone; verify sent callback, delivery callback where carrier supports it, send failure, delivery failure, retry, and duplicate-tap prevention. Confirm carrier charges and avoid emergency numbers.
- [ ] Receive single-part and multipart SMS while app is foregrounded, backgrounded, process-killed, and under battery restrictions. Verify text/order/sender/timestamp and that a replay does not duplicate provider rows.
- [ ] Test unavailable/restricted provider writes and inspect logs for useful diagnostics without SMS text or phone numbers. Verify callback/provider rows remain truthful when a delivery report never arrives.
- [ ] Change the default SMS app outside PureSMS and revoke/regrant SMS/contacts/phone-state permissions. Confirm Settings and Inbox refresh after return and failures are visible rather than stale.
- [ ] Switch system/light/dark/AMOLED themes; change accent/font/text scale/shape; force-stop and relaunch to verify restoration. Check contrast, large fonts, talkback labels, and light/dark system bars.
- [ ] Exercise the app on API 26, 28, 29, 31+, 33+, 35 and 36 (or representative supported devices/emulators), including edge-to-edge and role prompts.
- [ ] Verify non-telephony devices can install and show an understandable empty/unavailable state.

## Verification

- `./gradlew.bat :app:assembleDebug` — **BUILD SUCCESSFUL** after all milestone code changes.
- `./gradlew.bat :app:testDebugUnitTest` — **BUILD SUCCESSFUL**, 29 tests, 0 failures, 0 errors, 0 skipped after all milestone code changes.
- Physical-device/emulator testing — **not performed**.

## Earlier milestones

Milestones 1 and 2 established the Compose shell, centralized design system, provider-backed SMS conversation UI, SMS send/receive paths, and callback aggregation. This repository had no prior Git history, so those baseline files are included in the initial milestone commit rather than represented as separate historical commits.
