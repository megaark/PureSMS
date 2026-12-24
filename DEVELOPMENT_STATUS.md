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
- Added a root `.gitignore` for build output, local configuration, signing material and credentials. Git was initialized with milestone commit `0f50e15eec130965cc07933b8fca2b0a0e5dd32c`; the working tree was clean at the Milestone 4A audit start.

### SMS reliability review and remaining caveats

- Multipart incoming content is assembled from Android's `Telephony.Sms.Intents.getMessagesFromIntent()` results in the order Android provides. This code does not independently decode 3GPP/3GPP2 concatenation headers; modem/PDU ordering still needs device testing.
- Incoming duplicate detection matches exact address, timestamp, body, and subscription when available. The process-level lock closes concurrent receiver races within this app process; Android's provider query/insert sequence is not a cross-process transaction.
- Broadcast work is completed with `PendingResult.finish()` in a `finally` block. `goAsync()` does not grant unlimited time or survive every process kill; there is no durable retry queue for an unavailable SMS provider. Failures are no longer silently swallowed, but hardware testing is required for timeout/provider failure scenarios.
- Send callbacks use a unique request ID and data URI per message/action/part and `FLAG_IMMUTABLE`. Per-part state distinguishes submission, sent, delivered, send failure and delivery failure. Delivery reports may never arrive; missing reports are not treated as delivered.
- Duplicate taps are blocked while a send is submitting. A removed/invalid SIM now produces a recoverable selection error; carrier rejection, lost callbacks and provider failure remain possible.
- Provider observer registration is scoped to active collection and unregistered in `awaitClose`. Runtime permission errors are surfaced by Inbox/Conversation. Foreground refresh checks permissions again after returning from Settings.
- At Milestone 3, role changes were reflected in Settings and inbox refresh, but all role entry points and repository-wide role gating were still missing. Milestone 4B below records the current implementation state.

### Known product limitations

- **Not a complete default SMS/MMS handler.** Role-component manifest entry points are now present, but complete MMS, dependable user notification behavior, device-verified role eligibility, and full default-handler behavior remain incomplete. No complete MMS support or Play approval is claimed.
- SMS send and provider-backed history now require the default SMS role and relevant permission. Android/provider and carrier behavior can vary by device and OEM.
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

## Milestone 3 verification (historical)

- `./gradlew.bat :app:assembleDebug` — **BUILD SUCCESSFUL** after Milestone 3 code changes.
- `./gradlew.bat :app:testDebugUnitTest` — **BUILD SUCCESSFUL**, 29 tests, 0 failures, 0 errors, 0 skipped after Milestone 3 code changes.
- Physical-device/emulator testing — **not performed**.

## Earlier milestones

Milestones 1 and 2 established the Compose shell, centralized design system, provider-backed SMS conversation UI, SMS send/receive paths, and callback aggregation. This repository had no prior Git history, so those baseline files are included in the initial milestone commit rather than represented as separate historical commits.

## Milestone 4A — SMS/MMS and default-handler audit

- **Planning only; no implementation or dependency changes.** Inspected the committed manifest, activities, receivers, role code, SMS repository/provider and installed API 36/37 SDK surfaces.
- Exact missing default-handler filters/components, the public MMS transport/PDU boundary, proposed provider/security architecture, API 37 toolchain plan, dependencies, and JVM/emulator/physical-carrier test matrix are documented in [MILESTONE_4A_PLAN.md](MILESTONE_4A_PLAN.md).
- Framework ROLE_SMS eligibility, SMS-first/MMS-deferred tradeoffs, WAP-Push unsupported-delivery behavior, Google Play policy separation, and device/Play validation are in [ROLE_SMS_SMS_FIRST_FEASIBILITY.md](ROLE_SMS_SMS_FIRST_FEASIBILITY.md). That was the Milestone 4A research conclusion; implementation is recorded below.

## Milestone 4B — SMS reliability and role-first architecture

### Implemented

- Added the exported `SENDTO` activity filters for `sms`, `smsto`, `mms`, and `mmsto`, the protected `RESPOND_VIA_MESSAGE` SMS reply service, protected `SMS_DELIVER`, and protected WAP-Push receiver with the MMS MIME filter. Added the Android 11+ package-visibility query. Callback receivers remain non-exported.
- Added `RoleManager.isRoleAvailable` and `isRoleHeld` checks on API 29+ with the supported legacy default-SMS chooser before API 29. Role acquisition is explicit, user-triggered, preceded by a themed MMS-risk confirmation, and completed through Android system UI; manifest eligibility never auto-selects PureSMS.
- Gated SMS provider read paths by current role plus `READ_SMS`; gated outgoing SMS and provider insertion by current role plus `SEND_SMS`; gated SMS delivery persistence by role plus `RECEIVE_SMS`; gated callback provider writes on current role. Foreground return and repository failure handling cover role/permission loss. Inbox does not prompt for restricted SMS permission until after role acquisition. Contacts and phone-state permission paths remain separate and opt-in.
- `SMS_DELIVER` continues Android PDU multipart combination and provider persistence; duplicate query/insert remains synchronized and fails closed on unavailable provider query. Receiver work and callback work now use bounded queues, retain `PendingResult.finish()` in `finally`, report generic operational failures, and do not claim a durable retry after process termination/provider failure.
- Sent/delivery callbacks remain explicit, immutable and uniquely keyed; a sent callback is distinct from a delivery report. Subscription selection revalidates active SIM choices and reports unavailable selection rather than silently switching. Device validation remains required for dual-SIM routing, callback process death and OEM behavior.
- SMS `SENDTO` opens a draft without auto-sending. MMS URI composition shows unsupported status. The response service submits SMS replies through the existing repository/callback flow and refuses MMS reply schemes.
- The WAP receiver stores only a count marker and attempts a content-free notification; it creates no MMS message/provider row and does not parse or download payload data. A generic processing-error result is not documented as forwarding or preserving MMS. Android notification permission/device behavior can block the notification, while the local warning is shown when PureSMS next opens. There is no guarantee of another app receiving the MMS.
- Added SMS role/permission-order unit tests. Added a draft [PRIVACY_POLICY.md](PRIVACY_POLICY.md) that clearly distinguishes source-review observations from unverified release claims.

### Known reliability and product boundaries

- `goAsync()` is not durable work. A killed process, bounded-queue rejection, provider outage, revoked role/permission or lost callback can leave an SMS unpersisted or status unknown. There is no durable incoming retry queue. Device fault-injection is still needed.
- Incoming duplicate detection uses exact sender, timestamp, body and subscription when available; the provider query/insert is synchronized only within this process, not transactionally across processes.
- The app does not show saved/delivered status if Android/carrier does not provide a report. A successful send callback only means Android reported submission success, not recipient delivery.
- A device where MMS delivery is required should not use PureSMS as the active default messaging app until incoming MMS can be handled safely. The unsupported result code and notification attempt are not a fallback or preservation mechanism.
- Static manifest matching, role picker display, permission grants, SMS notifications, physical carrier behavior and OEM WAP routing have not been verified on devices. No complete default-handler, complete MMS, or Google Play approval claim is made.

### SDK/toolchain migration research (no version changes in Milestone 4B)

- Current values remain `minSdk 26`, `compileSdk 36`, `targetSdk 28`, AGP `8.13.2`, Gradle `8.13`, Kotlin `2.0.21`, and JDK `17`. AGP 8.13's [official release notes](https://developer.android.com/build/releases/past-releases/agp-8-13-0-release-notes) list Gradle 8.13, JDK 17, and a maximum API level of 36.1. Google Play's [official target API page](https://developer.android.com/google/play/requirements/target-sdk), checked for this milestone, states new apps/updates need target API 36 or higher from August 31, 2026. **The current targetSdk 28 is not an appropriate Play submission target.**
- The official [Kotlin/AGP compatibility table](https://developer.android.com/build/kotlin-support) currently lists Kotlin 2.3 with AGP through 8.13 and notes AGP 8.13.2 R8 support for Kotlin 2.3. Its Kotlin 2.0 row lists AGP only through 8.3. This repository's Kotlin 2.0.21 + AGP 8.13.2 build succeeds locally, but the published table does not document that pairing as supported. Do not infer formal support from a local build.
- Staged path before release: (1) retain the working config and update plugin/dependency compatibility inventory; (2) select a current Kotlin 2.3 patch compatible with AGP 8.13.2 or upgrade AGP/Gradle/JDK as a tested set, then run clean assemble/unit/instrumented tests; (3) retain compileSdk 36 and stage targetSdk through 29 (RoleManager/runtime permissions), 30 (package visibility), 31 (exported components/PendingIntent behavior), 33 (notification permission), 35 (edge-to-edge), and finally 36; (4) validate each target transition on representative API/OEM devices and only submit after target 36 behavior and policy review are complete. Recheck official compatibility/deadline pages at the time of each change. No Gradle, AGP, Kotlin, compileSdk, or targetSdk values were changed in Milestone 4B.

### Device-validation requirements

- [ ] API 26–28 legacy default selection and API 29+ RoleManager unavailable/available, grant, deny, loss, reacquisition and process restart. Confirm no permission prompt precedes role acquisition; revoke `READ_SMS`, `SEND_SMS`, `RECEIVE_SMS`, Contacts, phone-state and notification access independently.
- [ ] Resolve all `SENDTO` and `RESPOND_VIA_MESSAGE` schemes; inspect exported flags and component permissions; verify user confirmation and that no SENDTO intent auto-sends.
- [ ] Receive real single and multipart SMS in foreground/background/process-killed conditions; replay duplicates; inject provider query/insert failures and queue saturation; check accurate provider rows and privacy-safe logs.
- [ ] Send single/multipart SMS and quick replies on one and two active SIMs; test SIM removal/hot swap, callback order, callback process death, missing/late/failure delivery reports and role loss while callbacks are pending.
- [ ] Deliver real WAP-Push MMS only on a test device/SIM where data loss is acceptable. Inspect notification permission granted/denied, local reminder, provider (no fabricated row), result behavior, PDU cleanup, and whether another app receives anything. Do not infer forwarding from a result code or emulator-only tests.
- [ ] Check themes, accessibility, large text, notification appearance/permission and all receiver/service user-visible UI across light, dark and AMOLED. Verify backup/device-transfer and final merged-manifest behavior.

### Milestone 4B verification

- `:app:assembleDebug` — **BUILD SUCCESSFUL**.
- `:app:testDebugUnitTest` — **BUILD SUCCESSFUL**, 31 tests, 0 failures, 0 errors.
- Physical-device/emulator validation — **not performed** in this work session; follow the checklist above.

## Milestone 5 — Private Smart Inbox and on-device classification

### Classification and data flow

- Smart Inbox reads actual SMS rows from Android's SMS provider through `SmsRepository`. Message records are classified in memory by the pure Kotlin `LocalSmsClassifier` on the device. It uses deterministic keyword/regex rules for likely OTP, banking wording (only when enabled), promotions, services, some conversational wording, and suspicious solicitations; unmatched records remain Unknown. The heuristic score/reason is advisory and not a calibrated probability.
- **This is rule-based classification, not machine learning or AI.** No model, tokenizer, model file, LiteRT/ONNX Runtime dependency, cloud inference, remote classifier, or external message-processing service was added. The app code has no network classification path. There is no separate corpus/training pipeline.
- LiteRT's Android APIs (CompiledModel/Interpreter) and ONNX Runtime Mobile are viable Android inference runtimes, but both require a selected model and input/preprocessing pipeline. The [LiteRT Android documentation](https://ai.google.dev/edge/litert/android) and [ONNX Runtime Mobile documentation](https://onnxruntime.ai/docs/get-started/with-mobile.html) were reviewed at an architectural level only. No trained SMS model or labeled evaluation set exists here, and current rules meet the initial narrow feature set, so introducing either runtime would add unmeasured APK/runtime/memory/battery cost without demonstrated classification benefit. No model-size, memory, battery, or latency claims are made. Benchmark those on supported devices before any later ML proposal.
- Metadata is persisted in platform SQLite (`SQLiteOpenHelper`) in `pure_sms_smart_inbox.db`: message provider ID + normalized sender key + category override; sender-address rule + effective date; visible category/order; and automatic Banking preference. Full SMS bodies and extracted OTP values are not copied into that DB. No separate SQLCipher/encryption layer was introduced. Android SMS provider remains authoritative.
- Category chips display All plus configurable categories; counts are calculated from the loaded provider records by assigned category. Users can hide/reorder categories. All remains available. Provider-query failure is treated as an error rather than an empty inbox; stale per-message override metadata is pruned only after a successful provider load.

### User corrections, Banking, OTP and spam

- User corrections cover Personal, OTP, Banking, Promotions, Services, Spam/Suspicious and Unknown. Scopes are message-only, selected message plus future sender messages, and existing/future sender messages. Future-only uses the provider message timestamp as a cutoff. Message-specific corrections outrank sender rules; sender rules outrank local predictions. Rule editing/removal lives in Settings. Rules match normalized sender addresses, not verified identities. The latest correction has an in-app Undo action; its undo token is in memory and may not survive process termination.
- Banking auto-detection defaults off and is user-configurable. Turning it off prevents automatic Banking predictions; explicit user-selected Banking categories/rules remain user choices. No amount/balance extraction, financial aggregation/profiling, or automatic financial summary is implemented.
- OTP extraction requires explicit OTP/verification wording plus exactly one nearby 4–8 digit candidate. Multiple/no candidates produce no copied code. The message is marked OTP from wording even when no code is extracted. Copy requires a user tap. No forwarding, automatic deletion, or OTP notification preview is implemented. False positives/negatives remain possible.
- Spam is a category only; it does not automatically block or delete. A separate confirmed action uses Android `BlockedNumberContract` when available. It cannot guarantee that all future messages are blocked and has not been device-verified. Messages can be corrected out of Spam and recover in other category filters.
- No classification code logs message text, addresses or OTPs. The safe diagnostic structure contains only category/source/heuristic score and is not currently emitted. Automated tests use synthetic fixtures only.

### Known limitations and verification

- Rule matching is language/wording dependent and may misclassify legitimate or malicious messages. Confidence figures are heuristic scores, not calibrated statistical probabilities. Sender-address rules do not establish sender authenticity.
- No model dependency/files were added, so model runtime and model size are zero additional project artifacts; total app/APK size, device memory, battery and inference latency were not benchmarked in this milestone. Classification of a full provider result set happens locally on refresh; performance with very large histories needs device measurement.
- SQLite metadata persistence has no instrumentation/device test in this milestone. App-private storage is not a separate encrypted database. Sender addresses remain in local rules until removed; message overrides are pruned on the next successful provider refresh after source-message deletion.
- Blocking behavior depends on Android role/provider/device policy. Notification preview behavior, accessibility, large histories, app-process restart, database restore, and database migration require device testing.
- `PRIVACY_POLICY.md`, `README.md`, and this status document were updated. The privacy policy remains a draft requiring release artifact, dependency, legal and privacy review.

### Milestone 5 verification

- `./gradlew.bat :app:assembleDebug` — **BUILD SUCCESSFUL**. Debug APK: 21,274,452 bytes; this is the full debug artifact, not an ML/model-size benchmark.
- `./gradlew.bat :app:testDebugUnitTest` — **BUILD SUCCESSFUL**, 45 tests, 0 failures, 0 errors.
- Tests use synthetic fixtures; no real personal SMS contents are included. Device/emulator testing — **not performed**; no device was connected. SQLite persistence, system block-provider behavior, large inbox performance, theme/accessibility and Android lifecycle cases still need device/instrumented validation.
