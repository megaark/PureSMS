# PureSMS — Milestone 4A: SMS/MMS and default-handler audit

**Status:** Audit and proposed plan only. No application source, manifest, SDK, or dependency changes were made. Await approval before implementation.

**Audit date:** 2026-12-23  
**Inspected baseline:** `0f50e15eec130965cc07933b8fca2b0a0e5dd32c`  
**Installed toolchain observed:** JDK 17.0.20; Android SDK platforms 34, 35, 36 and 37.0; build-tools 34.0.0, 35.0.0 and 36.0.0; command-line tools installed.

## 1. Existing implementation and exact gaps

| Area | Present baseline | Gap for full SMS/MMS default-handler support |
|---|---|---|
| `SMS_DELIVER` | `.SmsDeliverReceiver` is `exported="true"`, protected by `BROADCAST_SMS`, and filters `android.provider.Telephony.SMS_DELIVER`. It parses Android SMS PDUs, combines segments, and inserts into `Telephony.Sms.Inbox`. | It is SMS-only. It does not notify the user. Persistence currently uses `goAsync()` and an executor; there is no durable incoming retry record if the process/provider fails. |
| `WAP_PUSH_DELIVER` | No receiver, filter, or MMS permissions exist. | Missing exported system-facing receiver protected by `BROADCAST_WAP_PUSH`, MMS MIME filter, WAP-Push/MMS permission(s), PDU processing, notification-indication retrieval, MMS provider writes and user-visible download state. |
| `SENDTO` | `MainActivity` has only the launcher `MAIN`/`LAUNCHER` filter. | Missing `ACTION_SENDTO` entry point for `sms:`, `smsto:`, `mms:` and `mmsto:`. External intents must be parsed as drafts and must not send without the user's confirmation. |
| `RESPOND_VIA_MESSAGE` | No service or manifest filter exists. | Missing exported service protected by the component permission `android.permission.SEND_RESPOND_VIA_MESSAGE`, with `RESPOND_VIA_MESSAGE`, `DEFAULT` and the four messaging schemes. It should submit a short reply without starting an activity from the background. |
| SMS role | Settings can request `RoleManager.ROLE_SMS` on API 29+ and the legacy default-SMS intent on older APIs. Settings refreshes its status on return. | Eligibility is incomplete because required `WAP_PUSH_DELIVER`, `SENDTO` and `RESPOND_VIA_MESSAGE` entry points are absent. Role state is not a repository-wide access gate. Inbox requests `READ_SMS` before onboarding to the SMS role. Role loss does not immediately stop all SMS-provider reads. There is no privacy-policy document/link. |
| Package visibility | `isDefaultSmsApp()` uses `Telephony.Sms.getDefaultSmsPackage()`. | Android 11+ package visibility documentation calls for a `<queries>` intent for `android.provider.Telephony.SMS_DELIVER` when querying matching packages. Prefer `RoleManager.isRoleHeld(ROLE_SMS)` on API 29+ and retain the legacy query where needed; add/test visibility declarations for remaining queries. |
| SMS provider | Android's provider is authoritative. Incoming SMS inserts into `Telephony.Sms.Inbox`; outgoing rows are inserted into the outbox only if PureSMS is default, and callbacks update SMS status. | No MMS provider access. Outgoing SMS insert does not explicitly associate app messages through a shared SMS/MMS thread model. Provider write/read operations are not consistently guarded by current role state. |
| MMS/PDU | No MMS source, models, screen, provider integration, PDU codec, or MMS tests exist. The public SDK `android.jar` includes `SmsManager`, `Telephony.Mms`, and MMS provider types; it does **not** expose `com.google.android.mms.pdu` parser/composer classes. | There is no supported public Android API that turns arbitrary WAP/MMS PDU bytes into a complete multipart message model or constructs a send PDU. A codec/library decision and security/license review are blockers before implementation. Do not call hidden platform APIs via reflection. |
| Components | Launcher activity and SMS delivery/status receivers are declared. `SmsStatusReceiver` is non-exported and receives explicit immutable callback PendingIntents. No app-owned `ContentProvider`, MMS service, or FGS exists. | No MMS URI/stream contract, transfer state machine, download callback, response service, or role-complete component set. |

### Current role eligibility conclusion

PureSMS is **not currently eligible to be represented as a complete default SMS/MMS handler**. The Settings role button is not proof of eligibility. Current gaps include the Android-required filters/components above, no MMS behavior, no SENDTO entry point, no respond-via-message service, no MMS notification/retrieval, and incomplete role-aware permission gating. Do not claim Android default-handler compliance or Play approval until these are implemented and verified.

Google Play's current policy restricts SMS permissions to apps actively registered as the default SMS/Assistant handler (unless an approved exception applies), requires role registration before requesting SMS permissions, and requires stopping use immediately on role loss. The current Inbox permission flow is a release blocker for Play distribution until corrected. The Play permission declaration is review/approval work, not something code can guarantee.

## 2. Proposed manifest and role changes (not applied)

The eventual manifest change should be based on the Android default-handler requirements and verified by resolving intents/roles on API 29+ and older supported versions. Proposed declarations, subject to API/min-SDK checks:

```xml
<queries>
    <intent>
        <action android:name="android.provider.Telephony.SMS_DELIVER" />
    </intent>
</queries>

<!-- Add the MMS/WAP-Push permissions required by the selected platform delivery path. -->
<uses-permission android:name="android.permission.RECEIVE_MMS" />
<uses-permission android:name="android.permission.RECEIVE_WAP_PUSH" />
```

```xml
<receiver
    android:name=".MmsWapPushReceiver"
    android:permission="android.permission.BROADCAST_WAP_PUSH"
    android:exported="true">
    <intent-filter>
        <action android:name="android.provider.Telephony.WAP_PUSH_DELIVER" />
        <data android:mimeType="application/vnd.wap.mms-message" />
    </intent-filter>
</receiver>
```

Add an `ACTION_SENDTO` + `DEFAULT` filter on the user-facing messaging activity for `sms`, `smsto`, `mms`, and `mmsto`. Add a `RESPOND_VIA_MESSAGE` service with `android:permission="android.permission.SEND_RESPOND_VIA_MESSAGE"`, `exported="true"`, `DEFAULT`, and the same schemes. The service permission is a component protection requirement; it is not a request for the app to hold that system permission.

Keep the existing SMS receiver exported and protected by `BROADCAST_SMS`; keep callback-only receivers non-exported. Add notification channels and a `POST_NOTIFICATIONS` request flow for API 33+ when the product's message notification experience is implemented. Do not ask for broad media/file permissions just to attach user-selected content.

Role onboarding should be explicit and user initiated. On Android 10/API 29+, use `RoleManager` availability/held checks and `createRequestRoleIntent(ROLE_SMS)`; retain and test the supported legacy request on API 26–28. Re-check role state on return and before provider reads/writes. Do not access SMS data or request SMS permissions while the role is absent. On loss, stop reads/writes immediately, cancel or mark app-owned work as waiting for the role, refresh the UI, and do not delete provider history.

The SMS-delivery receiver must continue to acknowledge broadcast processing truthfully. The MMS receiver should validate the action/MIME and minimal WAP envelope, persist enough durable work/provider state before finishing, and avoid doing carrier network downloads on the broadcast thread.

## 3. Proposed MMS architecture

### Key platform boundary

Public Android `SmsManager` APIs provide carrier-config access and MMS send/download transport, but **not** a public general MMS PDU parser/composer. `SmsManager.downloadMultimediaMessage(...)` accepts a carrier-provided content-location URL and a writable destination `content://` URI for the downloaded PDU. `sendMultimediaMessage(...)` accepts a URI containing a generated send PDU. Both report asynchronously through `PendingIntent`s. The platform handles carrier MMS network/APN routing; this does not remove the need to parse/generate PDU data, persist provider rows, handle callbacks, or test each carrier.

The public installed API surface is verified against the installed API 36 `android.jar`. The API 37 platform is installed too, but this project currently compiles against API 36. The API docs state these MMS methods require `FEATURE_TELEPHONY_MESSAGING` and report APN, network, data-disabled, carrier-disabled, subscription, HTTP and I/O failures. Check this feature at runtime; `uses-feature telephony` is currently optional.

### Dependency gate: PDU codec

Before building the feature, run a small, isolated codec spike and choose one of:

1. A currently maintained, license-compatible, pure JVM MMS/WSP PDU library with documented 3GPP/WAP coverage, bounded parsing, security history and test vectors; or
2. A separately owned/maintained codec based on suitable Apache-licensed source with explicit provenance, license notices, fuzzing, interop vectors and ongoing security ownership.

Do not use hidden `com.google.android.mms.pdu` framework APIs or reflection. No AndroidX MMS PDU library was identified in the public SDK/docs during this audit. **Library name/version remains unresolved** pending a current maintenance, license, security and interoperability review. If no acceptable codec is available, defer full MMS rather than imply support.

### Incoming MMS sequence

1. `MmsWapPushReceiver` accepts only the system `WAP_PUSH_DELIVER` MMS MIME. Bound the intent byte arrays/strings before parsing. Capture subscription/slot IDs without logging message fields.
2. Parse WSP/MMS notification indication using the approved codec. Validate PDU type, transaction ID, sender, content type, declared size, content-location length and required fields. Treat content-location as untrusted network input; do not use a generic app HTTP client. Pass only a validated notification from this system broadcast to the platform carrier MMS API. Preserve carrier-compatible URLs (some carrier MMSC endpoints may be HTTP); do not impose an HTTPS-only rule that breaks carrier transport.
3. Use a provider-backed pending MMS row plus minimal durable app work metadata keyed by a stable provider ID/idempotency key before asynchronous retrieval. Persist enough notification fields to resume after process death. Deduplicate using transaction/message identifiers and notification identity, not just sender/time. Define cleanup and expiry for abandoned notifications.
4. Invoke `SmsManager.downloadMultimediaMessage` with the correct subscription-specific manager, carrier configuration (where applicable), a writable content URI, and an explicit, immutable, uniquely keyed callback PendingIntent. API 31+ adds the optional message ID argument. **The exact writable URI contract must be prototyped against API 26+ devices and the system MMS provider before selecting storage.** Do not assume a `FileProvider` or a guessed provider URI works for system telephony writes.
5. On callback, correlate via durable operation ID; map `Activity.RESULT_OK` and each `MMS_ERROR_*` result distinctly. Retry only retryable results with bounded backoff and an idempotent work key. Never report “downloaded” before the full PDU parses and parts persist successfully. Let the user retry terminal data/APN/carrier failures.
6. Parse the retrieve-confirmation PDU and each MIME part with strict length/count bounds. Persist message metadata, addresses, text and media parts to Android's MMS provider. Update the row to its final inbox/retrieval/read state only after writes complete. Notify the user using a privacy-conscious channel; gracefully handle notification permission denial.

### Outgoing MMS sequence

1. Select recipients, optional subject, text and attachments through a themed composer. Use Android Photo Picker / Storage Access Framework document selection and `content://` streams; persist the URI grant when supported or immediately copy to bounded private staging when needed.
2. Enforce carrier configuration limits and a separate product safety cap; reject unsupported content types and excessive attachment count/decoded dimensions. Resize/compress images when the user confirms; do not silently discard or transcode content.
3. Build a standards-compliant send-request PDU, including recipients, headers and multipart MIME body, with the approved codec. Insert the pending MMS row and part/recipient rows in the system provider and app-owned transfer metadata before dispatch.
4. Call `SmsManager.sendMultimediaMessage` on the selected active subscription with a callback PendingIntent and current carrier config. Track submission, sent, failed and delivery/read reports separately; report delivery only when Android/carrier supplies it. Do not claim a report is guaranteed.
5. On callback/process restart, update the provider status and app metadata idempotently; keep provider content authoritative. Remove staging files after provider persistence/dispatch policy says safe, including failures and cancellation.

### MIME/media, URI and carrier behavior

- MMS is multipart MIME, not a single image blob. Support text and explicitly selected image/audio/video types only after codec/player testing. Preserve part order, content IDs, charset, filenames and MIME metadata; sanitize names and never use user filenames as paths.
- Use content URIs and `ContentResolver` streams. Keep temp PDU/attachment files under app-private, no-backup storage with random names, restrictive permissions, quotas, TTL cleanup and no path logging. Store finished attachments through Android's MMS provider. Do not expose raw file paths or use `file://` URIs.
- Verify declared MIME against a bounded signature/content sniff, decoder result and allowlist. Cap bytes while streaming even when size metadata is absent. Bound image pixels before decode to prevent decompression bombs; generate thumbnails with sampled decoding and correct orientation. Reject malformed, nested, executable, unknown or over-limit content with visible errors. Never trust WAP headers, filenames, MIME parameters or provider-returned metadata as filesystem paths.
- Use platform media decoders/AndroidX Media3 as appropriate after reviewing minimum API and supported formats. Keep viewing/playback in app-owned URI scope. Do not load arbitrary attachment HTML or remote content in a WebView.
- MMS depends on carrier provisioning, subscription/APN/MMSC configuration, mobile data state, roaming rules and carrier-specific headers/size limits. Use `SmsManager` carrier APIs rather than reading/editing APNs or implementing a generic HTTP MMS client. Wi-Fi-only operation, every carrier, every group-MMS mode and all media types cannot be promised.
- Dual SIM: use the incoming WAP push's subscription ID and the per-conversation selected active ID. Use the subscription-specific `SmsManager` API available for the API level; API 31+ deprecates the older factory in favor of `SmsManager.createForSubscriptionId`. Revalidate subscription immediately before send/download and surface removed/inactive SIM errors without silently switching carriers.

## 4. SMS/MMS provider and app metadata model

- Android's `Telephony.Sms`, `Telephony.Mms`, MMS part/address tables, thread APIs and combined SMS/MMS views remain authoritative for user-visible messages when PureSMS is default. Use documented `Telephony` contracts, not direct database access or assumptions about provider-private columns.
- Extend the repository behind common `SmsMessage`/`Conversation` models with SMS and MMS data sources. Query combined provider/thread data so conversations and unread/latest ordering include MMS and group recipients. Preserve provider thread IDs and participant associations; do not create an app-only competing message history.
- Write inbound message/provider rows only while the current role allows it. For MMS, preserve message box, date, subscription, sender/recipients, subject, MIME part ordering, provider message ID and provider status. Use provider message/part URIs rather than storing long-lived duplicate attachment copies.
- Model notification indication, retrieval pending/success/failure, sending, sent, delivery/read report separately. Provider `msg_box`/status fields and callback codes must be mapped conservatively; carrier delivery reports can be absent.
- Make processing idempotent: stable operation ID; lookup existing notification/provider row before insert; one process transaction/lock for local races; provider uniqueness where available; callback operations idempotent. Provider query+insert may not be a transaction across processes, so retain a duplicate key in the small app metadata DB when needed.
- A separate Room database is optional for operation/retry state only (provider message ID, subscription, state, retry count, redacted diagnostic code, timestamp). It must not duplicate SMS/MMS body or attachment content. Theme settings remain in their separate DataStore. Never put message payload into logs/analytics/backups.
- On role loss or provider permission failure, immediately gate reads/writes and mark work as blocked/recoverable; do not silently continue with stale permissions. On process death, resume from persisted provider/app operation state and unique WorkManager jobs. On role return, reconcile pending rows before retrying. Do not send a duplicate just because a callback was lost; expose “status unknown” where idempotency cannot be guaranteed.
- Provider insert/update failure must be visible in state/UI and logged only as a redacted operational code. A partial write needs cleanup/repair/reconciliation logic and tests.

## 5. SDK, role, permission and Play migration

### Observed versions and recommendation

- App: `minSdk 26`, `compileSdk 36`, `targetSdk 28`.
- Current project: AGP 8.13.2, Gradle 8.13, Kotlin/Compose compiler plugin 2.0.21, JDK 17.
- Installed: platform API 36 and Android 17/API 37.0 (revision 2); build-tools 34–36. The API 37 package being installed does not itself make the project compatible with it.
- Android 17/API 37 is the current released platform in the official documentation. Google Play's published floor for new apps/updates from August 31, 2026 is API 36; API 36 is the minimum submission target, not the newest SDK. Recommended end-state is `compileSdk 37` / `targetSdk 37` after compatibility work; an intermediate API 36 target is the Play-minimum compatibility milestone.
- AGP 8.13 supports up to API 36, with Gradle 8.13 and JDK 17. For API 37, Android Studio's compatibility table lists AGP 9.1.1 minimum. The currently documented AGP 9.5.0 supports API 37 and requires Gradle 9.6.0 and JDK 17. Recommended toolchain for the API 37 phase: Android Studio Rabbit 3 / 2026.2.3 (or a later stable compatible release), AGP 9.5.0, Gradle 9.6.0, JDK 17, API 37 platform/build tools.
- AGP 9 enables built-in Kotlin and requires a newer Kotlin Gradle plugin baseline (2.2.10 for AGP 9.0–9.5). The current `org.jetbrains.kotlin.android` 2.0.21 plugin cannot simply be carried forward. The Compose compiler plugin must align with the selected Kotlin version. Treat the AGP/Kotlin/Compose migration as a separate build spike; remove/adjust plugins per the official built-in Kotlin migration guide and verify all current dependencies before changing production build files.

### Staged migration

1. **Baseline:** Preserve commit `0f50e15`; create a migration branch and save current build/test output. Keep `minSdk 26` unless device data or a platform dependency requires a product decision.
2. **API 36 bridge:** First target API 36 with current AGP 8.13.2/Gradle 8.13/JDK17, which already supports that compile SDK. Test behavior changes, especially forced edge-to-edge (no opt-out on API 36 devices) and large-screen sizing/rotation/resizability. This meets the currently published Play floor for new apps/updates, subject to policy eligibility.
3. **API 37 build spike:** Upgrade Android Studio/AGP/Gradle/JDK as a compatible set (recommended AGP 9.5.0 + Gradle 9.6 + JDK17); migrate from the separate Kotlin Android plugin to AGP built-in Kotlin and align Kotlin/Compose compiler to supported releases. Do not combine unrelated dependency upgrades. Run clean builds/tests before touching SMS behavior.
4. **API 37 target:** Set compile/target 37 only after the spike, then test Android 17 target-only behavior: large-screen opt-outs no longer apply, MessageQueue implementation changes, and any reflection/internal API usage. Adapt Compose layouts to resizing/foldables/desktop windows.
5. **Permission/role gates:** Onboarding requests SMS role before SMS permission prompts; request only needed dangerous permissions in context. On API 33+, request `POST_NOTIFICATIONS` in context and make message delivery understandable when denied. Review API 31 PendingIntent mutability/exported rules; current callback PIs already set immutable and components have explicit exported values. Recheck Android 11 package visibility. Stop all SMS data use immediately on role loss.
6. **Background work:** SMS/MMS delivery broadcasts are system-controlled but receiver work must remain bounded. `goAsync()` is not durable or unbounded. Persist state first and schedule idempotent WorkManager work for retryable processing; test process kill/reboot and receiver timeout. Do not add a foreground service pre-emptively. If future long-running user-visible media work requires one, API 34+ needs a declared service type and matching permission; API 35+ adds data-sync/media-processing time limits and start restrictions. `POST_NOTIFICATIONS` is a runtime permission from API 33; FGS still requires its notification even if notification permission is denied.
7. **Play gate:** Decide distribution model. For Google Play, complete core SMS/MMS behavior, public privacy policy, listing disclosure, default role flow, permission use, and Permissions Declaration Form/review. The current app's SMS permission prompt order and incomplete feature set are not Play-ready. Do not add restricted SMS permissions to a build that cannot qualify.

API transition concerns: API 33 notification permission and media access; API 34 typed FGS requirements if any; API 35 enforced edge-to-edge for target 35 and foreground-service restrictions/timeouts; API 36 removes edge-to-edge opt-out and changes large-screen behavior; API 37 removes remaining large-screen opt-outs and changes target behavior. Test behavior on the OS/API as well as `targetSdk` because some changes apply to all apps and others are target-gated.

## 6. Theme-aware MMS UI plan

All new UI must follow root `AGENTS.md` and use `core/design/theme` tokens/components. Proposed reusable components (names are illustrative):

- `PureSmsAttachmentPicker` / `PureSmsAttachmentStrip`: user-selected URI handles, MIME/size labels, remove/reorder buttons, accessible descriptions.
- `PureSmsAttachmentPreview`: bounded sampled thumbnails for images and themed generic audio/video/document previews; never direct filesystem paths.
- `PureSmsInlineMedia`: theme-aware image/video/audio presentation with content descriptions and playback controls as supported.
- `PureSmsDownloadIndicator`: queued/downloading/paused/retrying states and user retry/cancel affordances.
- `PureSmsMmsFailureCard`: readable, non-color-only error state, carrier/permission/data guidance and retry action.
- `PureSmsMediaViewer`: full-screen, theme-aware viewer with close/share actions and safe content URI access.

Add semantic theme tokens only for actual new visual roles. Do not hardcode colors, typography, spacing, shape radii or contrast decisions in MMS screens. Test every component in light, dark and AMOLED themes, high text scale and accessibility navigation.

## 7. Testing matrix (planned, not run)

| Layer | Coverage |
|---|---|
| JVM unit | Role decision state machine and permission gate; provider-to-domain mapping; SMS/MMS thread grouping; duplicate/idempotency keys; send/download callback transitions and retries; PDU/WSP parse/generate vectors; malformed/truncated/oversized PDU fuzz/property tests; MIME allowlist and byte-stream cap; filename/URI/path validation; attachment decoding limits; thumbnail sizing; carrier-config limit mapping; SIM selection and removed subscriptions; redacted error mapping. |
| Instrumented emulator | Manifest filter/permission/export verification; resolve all four SENDTO schemes and respond service; RoleManager availability/acquire/revoke where emulator supports it; no-role permission gate; API26/28 legacy role behavior; API29+ role flow; SMS provider writes only as default; `Telephony.Mms`/part/address URI behavior; status PendingIntent after process recreation; Content URI read/write grants; notification permission allow/deny; API 31/33/34/35/36/37 behavior; Android 17 large-screen/foldable/resizing tests; permission revoke and role-loss reconciliation. Emulator MMS/APN does not substitute for carrier validation. |
| Physical device + carrier | At least one single-SIM and two dual-SIM/eSIM-capable models, multiple OEMs and at least two carriers if available. Receive/send single and multipart MMS; image/audio/video mixes; group MMS; carrier-size limits; APN/MMSC and mobile-data-disabled errors; roaming/Wi-Fi-only behavior; delivery/read reports; dual-SIM incoming/outgoing subscription; SIM removal/swap; background/doze/process kill/reboot recovery; denial of notifications; malformed/test-network PDU injection; large attachment and low-storage paths. Record carrier/device/OS/role/permission conditions; use controlled consented test accounts. |
| Play/release | Internal test track with complete default-role flow, privacy policy, accurate data safety and Play SMS permission declaration instructions. Approval is external and cannot be inferred from local tests. |

Never send test content to emergency services. Do not claim physical, carrier, MMS, or default-role validation until those tests actually pass on named devices/carriers.

## 8. Proposed implementation sequence after approval

0. Resolve the product/distribution, privacy, carrier/device and PDU-library questions below. Preserve baseline and create a feature branch.
1. Build/target compatibility spike separately; get API 36 and 37 builds/tests passing without SMS/MMS changes.
2. Implement role-first onboarding and repository-wide role/permission gates; add privacy policy draft and role/permission tests. Add required `SENDTO` and response service in a staged manifest change, while preserving SMS send/list behavior.
3. Unify SMS/MMS provider abstractions and thread/conversation models; add provider mapping/error tests without changing working SMS callbacks.
4. Complete and security-test PDU codec selection before network work. Add fixtures and fuzzing; block if license/maintenance/coverage is not acceptable.
5. Implement incoming MMS notification indication → durable pending provider state → carrier download → parsed parts/provider persistence → notification, including retry/recovery.
6. Implement outgoing attachment staging, MIME/PDU generation, subscription-aware `SmsManager` send, callback aggregation/provider updates, cleanup and cancellation.
7. Add theme-aware previews, download/failure states and media viewing. Preserve existing SMS composer, drafts, callbacks and design tokens.
8. Run JVM/instrumented test matrix, then physical carrier/device matrix and Play closed testing. Update release claims only to behavior that has actually been tested.

At each step retain the existing SMS send/receive regression suite and stop before release if provider state, role eligibility, carrier behavior, or PDU safety is uncertain.

## 9. Risks and questions requiring approval/decision

1. **Distribution:** Is Google Play the target, or is this sideload/F-Droid/internal distribution? Play's restricted permission and declaration gates materially affect onboarding and whether SMS permission declarations can ship.
2. **Role completeness:** Is the product committed to implementing and maintaining all required default SMS handler responsibilities (including message notifications, SENDTO and quick response) before requesting the role?
3. **PDU codec:** Approve a dependency/license/security review spike before selecting a library. No public Android SDK PDU codec was found; do not accept hidden APIs as a shortcut.
4. **Writable MMS URI:** Which provider URI can `SmsManager.downloadMultimediaMessage` safely write to across API 26–37 and OEMs? This needs an instrumented spike; documentation only establishes a writable content URI parameter, not this app's concrete storage scheme.
5. **Carrier matrix:** Which countries/carriers/devices can be tested, including carrier settings, dual-SIM/eSIM and roaming? Without these, complete MMS support cannot be claimed.
6. **Product limits:** Which attachment types, count, size, image-resize policy, retention period, and unsupported-content behavior should apply? Carrier limits vary; require a product cap and no silent data loss.
7. **Notification privacy:** What lock-screen preview default and notification actions are desired? How should the app behave when `POST_NOTIFICATIONS` is denied?
8. **Work recovery:** Approve a small Room metadata database and WorkManager dependency if durable retries are required. Define retention and ensure it contains no duplicate bodies/media.
9. **Compatibility:** Is API 37 the desired target (recommended after staged migration) or should the first milestone stop at API 36, the current Google Play submission floor?
10. **Release claims:** MMS, default-handler compliance and Play approval remain unclaimed until platform tests, carrier tests and policy review are complete.

## Official references

- [Creating an SMS app / Telephony provider](https://developer.android.com/reference/android/provider/Telephony)
- [SMS and WAP Push delivery intents](https://developer.android.com/reference/android/provider/Telephony.Sms.Intents)
- [SmsManager MMS send/download and carrier configuration](https://developer.android.com/reference/android/telephony/SmsManager)
- [Telephony.Mms provider](https://developer.android.com/reference/android/provider/Telephony.Mms)
- [Telephony.Mms.Part provider](https://developer.android.com/reference/android/provider/Telephony.Mms.Part)
- [RoleManager and SMS role](https://developer.android.com/reference/android/app/role/RoleManager)
- [Default-handler permissions](https://developer.android.com/guide/topics/permissions/default-handlers)
- [Google Play SMS/Call Log permission policy](https://support.google.com/googleplay/android-developer/answer/10208820)
- [Google Play target API requirements](https://developer.android.com/google/play/requirements/target-sdk)
- [AGP compatibility and release notes](https://developer.android.com/studio/releases/gradle-plugin)
- [Built-in Kotlin migration for AGP 9+](https://developer.android.com/build/migrate-to-built-in-kotlin)
- [Android 16 target behavior](https://developer.android.com/about/versions/16/behavior-changes-16)
- [Android 17 target behavior](https://developer.android.com/about/versions/17/behavior-changes-17)
- [Notification runtime permission](https://developer.android.com/develop/ui/views/notifications/notification-permission)
- [Foreground service changes](https://developer.android.com/develop/background-work/services/fgs/changes)
- [Background activity launch restrictions](https://developer.android.com/guide/components/activities/background-starts)
