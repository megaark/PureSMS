# PureSMS — ROLE_SMS with SMS-first / MMS-deferred scope

**Feasibility report and Milestone 4B implementation update — 2026-12-24**
**Baseline:** `0f50e15eec130965cc07933b8fca2b0a0e5dd32c`
The feasibility findings below were established during Milestone 4A. Milestone 4B implementation is summarized in the update section at the end. Neither the report nor implementation implies Google Play approval.

## Executive conclusion

There are three separate questions, with different answers:

1. **Android framework role eligibility:** An SMS/MMS-specific set of manifest components and intent filters is required. At the Milestone 4A baseline, the manifest was missing three of the four component declarations. AndroidX `RoleManagerCompat` documentation and Android 17 role configuration require a WAP-Push delivery receiver even if the app defers MMS.
2. **Actual runtime behavior:** Android sends `WAP_PUSH_DELIVER` to the default messaging app for MMS. The public Telephony contract says that app is responsible for writing the message and notifying the user. The system does not offer a documented “unsupported, hand this delivery to the previous default app” result. A placeholder receiver can make the manifest qualify, but is not working MMS support and risks losing the MMS.
3. **Google Play approval:** The published policy does **not explicitly say that every default SMS app must implement full MMS**; its example core use is receiving and sending SMS. It does require actual core functionality, appropriate permissions, the default role before SMS permission prompts, a privacy policy, accurate disclosure, and Play permission review. MMS permissions are in the eligible-permission list, subject to Play review. No documentation guarantees approval for an SMS-only app that declares/receives MMS pushes but cannot deliver their content.

**Feasibility:** An SMS-first app can plausibly satisfy the framework's *static* ROLE_SMS component checks without full MMS send/retrieve code. It cannot safely behave as a fully functional default messaging handler for MMS while that capability is deferred. Play acceptance is a separate, discretionary review and remains uncertain. Do not call the product “complete default SMS/MMS,” and do not silently consume WAP pushes.

## 1. Sources checked

### Official Android documentation

- [AndroidX `RoleManagerCompat`](https://developer.android.com/reference/androidx/core/role/RoleManagerCompat) — documents `ROLE_SMS`, role availability checks, and required components.
- [Android `Telephony`](https://developer.android.com/reference/android/provider/Telephony) — default SMS app responsibilities and the four messaging URI schemes.
- [Android `Telephony.Sms.Intents`](https://developer.android.com/reference/android/provider/Telephony.Sms.Intents) — SMS/WAP-Push actions, extra fields, required receiver permissions, result-code notes, and handling expectations.
- [Android default-handler permissions guide](https://developer.android.com/guide/topics/permissions/default-handlers) — core-functionality/privacy/listing requirements and role-before-permission-request ordering.
- [Google Play SMS/Call Log permission policy](https://support.google.com/googleplay/android-developer/answer/10208820?hl=en) — permitted uses, default-role requirement, eligible permissions, declaration/review and loss-of-role rules.

### Framework corroboration

- [Android 17 Role configuration (`roles.xml`)](https://android.googlesource.com/platform/packages/modules/Permission/+/refs/heads/main/PermissionController/res/xml/roles.xml) — the current framework's `ROLE_SMS` required-component list and its separate SMS/notification permission sets. This is framework source, not a Play policy promise; OEM/system updates can differ.
- [AOSP `WapPushOverSms`](https://android.googlesource.com/platform/frameworks/opt/telephony/+/refs/heads/main/src/java/com/android/internal/telephony/WapPushOverSms.java) and [AOSP `InboundSmsHandler`](https://android.googlesource.com/platform/frameworks/opt/telephony/+/refs/heads/main/src/java/com/android/internal/telephony/InboundSmsHandler.java) — corroborate routing of MMS WAP-Push to the default MMS application and ordered-broadcast cleanup behavior. Verify on release devices/OEMs; source behavior is not a substitute for device tests.

## 2. Framework ROLE_SMS qualification

### Components in the current RoleManagerCompat guidance

The public AndroidX role documentation lists four required manifest components:

1. **Activity:** `android.intent.action.SENDTO`, `android.intent.category.DEFAULT`, `smsto:` data scheme.
2. **Service:** `android.intent.action.RESPOND_VIA_MESSAGE`, `DEFAULT`, `smsto:`; the component must require `android.permission.SEND_RESPOND_VIA_MESSAGE`.
3. **Receiver:** `android.provider.Telephony.SMS_DELIVER`; the receiver must require `android.permission.BROADCAST_SMS`.
4. **Receiver:** `android.provider.Telephony.WAP_PUSH_DELIVER`, MIME type `application/vnd.wap.mms-message`; the receiver must require `android.permission.BROADCAST_WAP_PUSH`.

The current Android 17 role configuration has the same four required component families. Its role matcher shows `smsto` on the SENDTO activity and response service; it does not inspect application logic to prove SMS/MMS behavior. It separately declares role permission sets/app-ops. `RoleManagerCompat` documentation shows `DEFAULT` categories in its examples; include them for reliable intent resolution.

`Telephony`'s broader “creating an SMS app” integration instructions call for all four schemes—`sms:`, `smsto:`, `mms:`, `mmsto:`—on both `SENDTO` and `RESPOND_VIA_MESSAGE`. Thus the **narrow role-component matcher example is `smsto`**, while the **recommended/full messaging intent contract is all four schemes**. Do not rely on the narrow matcher as a reason to omit the other documented schemes. For MMS schemes in an MMS-deferred app, the component should show an explicit unsupported outcome and must not silently send or imply MMS support.

Components handling system-delivered intents need to be externally resolvable. Set `android:exported="true"` explicitly for these entry points, especially when targeting API 31+, and retain the component-level system permission on both receivers/service. The callback-only `SmsStatusReceiver` remains non-exported.

### Permission distinction

The component permission is **not** an app-requested permission:

- `BROADCAST_SMS` is placed on the SMS receiver.
- `BROADCAST_WAP_PUSH` is placed on the WAP receiver.
- `SEND_RESPOND_VIA_MESSAGE` is placed on the response service.

For runtime operation, Telephony documents `RECEIVE_SMS` for `SMS_DELIVER`, and `RECEIVE_MMS` **or** `RECEIVE_WAP_PUSH` depending on WAP-Push type. Actual SMS sending needs `SEND_SMS`; reading provider history needs `READ_SMS`. The Android role has an SMS permission set, but the app must declare and use only permissions appropriate to its implemented features. Google Play lists `READ_SMS`, `RECEIVE_MMS`, `RECEIVE_SMS`, `RECEIVE_WAP_PUSH`, `SEND_SMS`, and `WRITE_SMS` as eligible for a default SMS handler **subject to review**; that list does not mean every app must request every permission.

`READ_PHONE_STATE` for the current optional SIM chooser is not a ROLE_SMS eligibility component. `POST_NOTIFICATIONS` is not one of the four role component filters, but user-visible message notification behavior remains part of the Telephony delivery contract and Android 13+ notification behavior must be handled.

The role is user/system granted, not granted by declaring these components alone. Check `RoleManager.isRoleAvailable(ROLE_SMS)` before requesting on API 29+; role availability and configuration may vary by device/update. Keep the legacy flow only for supported pre-29 devices. `Telephony.Sms.getDefaultSmsPackage()` package visibility should be considered on Android 11+ if retained for role checks.

### Component shapes implemented in Milestone 4B

```xml
<activity android:name=".MainActivity" android:exported="true">
    <intent-filter>
        <action android:name="android.intent.action.SENDTO" />
        <category android:name="android.intent.category.DEFAULT" />
        <data android:scheme="sms" />
        <data android:scheme="smsto" />
        <data android:scheme="mms" />
        <data android:scheme="mmsto" />
    </intent-filter>
</activity>

<service
    android:name=".RespondViaMessageService"
    android:permission="android.permission.SEND_RESPOND_VIA_MESSAGE"
    android:exported="true">
    <intent-filter>
        <action android:name="android.intent.action.RESPOND_VIA_MESSAGE" />
        <category android:name="android.intent.category.DEFAULT" />
        <data android:scheme="sms" />
        <data android:scheme="smsto" />
        <data android:scheme="mms" />
        <data android:scheme="mmsto" />
    </intent-filter>
</service>

<receiver
    android:name=".SmsDeliverReceiver"
    android:permission="android.permission.BROADCAST_SMS"
    android:exported="true">
    <intent-filter>
        <action android:name="android.provider.Telephony.SMS_DELIVER" />
    </intent-filter>
</receiver>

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

The `uses-permission` declarations for SMS/WAP permissions are separate from the component `android:permission` attributes above. The exact WAP permission (`RECEIVE_MMS` or `RECEIVE_WAP_PUSH`) and Play declaration must match the intended, genuinely implemented behavior.

## 3. Is full user-facing MMS mandatory?

### Framework role predicate: no code-level proof of full MMS

The published role requirement and current role XML are manifest-component checks. They require a WAP-Push receiver filter, but do not call/test an MMS parser, downloader, provider writer, attachment viewer, or outgoing MMS sender. They also do not require a separate MMS-send manifest component; sending MMS is a runtime behavior. On that narrow definition, **full MMS send and receive are not a mechanical prerequisite for the ROLE_SMS component matcher**.

However, the WAP receiver is not optional for role eligibility. A no-op implementation may satisfy a static manifest test while failing the real messaging contract. Static eligibility is not runtime correctness, Play approval, or acceptable user experience.

### Runtime contract: an inert receiver is unsafe

Telephony says `WAP_PUSH_DELIVER` is delivered only to the default SMS app, which is responsible for writing the message and notifying the user. The intent carries WAP header/data, content type parameters, and subscription information. Unlike `SMS_RECEIVED`, it is the delivery path for the default app.

The AOSP path currently directs a WAP-Push MMS to the default MMS application. If a default component exists, the path does not hand that delivery to the previous/default competitor. In the current AOSP flow, completion of `WAP_PUSH_DELIVER` is followed by the notification-only `WAP_PUSH_RECEIVED` action; raw telephony PDU cleanup follows that flow (and a non-success result is logged, not treated as a request to redispatch to another app). Result codes are not a documented “try the other SMS app” mechanism. OEM builds can differ, so validate devices, but **do not design around an assumed fallback**.

`Telephony.Sms.Intents` defines `RESULT_SMS_HANDLED` as successfully handled and `RESULT_SMS_GENERIC_ERROR` as a generic processing error. It does not define a WAP/MMS `UNSUPPORTED_BUT_PRESERVE_AND_FALL_BACK` result. Reusing the handled result for an unprocessed MMS would falsely signal success; using generic error is not documented to preserve or forward the MMS. A receiver can recognize the MMS MIME and show a candid “MMS is not supported; content was not downloaded” notification, but that is only an explicit failure experience—not MMS delivery, durable preservation, or fallback. Do not fabricate an MMS provider message from the push metadata.

### Google Play policy: no explicit MMS feature checklist, but approval is not assured

The current Play policy identifies default SMS handling as a permitted use and gives the example of a user relying on the default app to receive and send SMS messages. The Android default-handler guide says the app must perform the functionality for which it is the handler (example: send text messages), provide a privacy policy, describe its core functionality, use appropriate permissions, and ask for the role before SMS permission prompts. The permission policy says stop using SMS permission/data immediately after role loss and lists MMS/WAP permissions as eligible **subject to Play review**.

Those sources do **not** explicitly state “every default SMS handler must ship full MMS sending and receiving.” They also do not promise that Google Play will approve an SMS-only product that advertises general messaging, declares MMS permissions, or drops MMS. Play review considers actual core functionality, disclosures, permission appropriateness and the submitted declaration. Therefore:

- It is reasonable to investigate an SMS-first, MMS-deferred app as a framework-role candidate.
- Do not declare/request MMS permissions merely to satisfy a policy checklist if the product does not genuinely implement that permission's purpose.
- The WAP receiver remains a framework-role component, and actual MMS pushes still arrive while PureSMS is default. An explicit unsupported notification is more honest than a no-op, but does not erase the runtime/Play risk.
- Treat Play outcome as **unknown until a complete artifact is submitted and reviewed**. No local manifest or test can guarantee approval.

## 4. Minimum honest SMS-first scope

If the product accepts the MMS limitation and seeks review, the minimum plan should be:

1. Implement full core SMS behavior: inbound SMS persistence, SMS send/reply, provider-backed history while default, callback truthfulness, accessible user notification, and accurate status/error UI.
2. Add the four role components and documented filters/permissions. Use all four URI schemes for interoperable SENDTO/respond entry points; handle unsupported MMS schemes with an explicit, non-sending result.
3. Request/obtain the default role before requesting SMS permissions. Gate every SMS read/write by current role and permission; stop at once on role loss. Add public privacy policy, Play listing disclosure, data safety and permission declaration workflow.
4. Make the WAP receiver narrowly accept only the protected system MMS MIME and avoid arbitrary content/network access. If MMS remains unsupported, provide an explicit, non-deceptive user notice and a documented role-switch/recovery instruction. Do not say that the MMS was delivered, stored, or available in another app.
5. Before shipping such a receiver, test actual result-code and raw-PDU behavior on API 26–37/OEMs. Since no documented result forwards or preserves the MMS, decide whether knowingly consuming unsupported MMS is acceptable. If not, defer requesting/holding ROLE_SMS until at least basic MMS receive (notification indication, durable state, download/error handling, provider row, notification) is implemented.

This is a feasibility boundary, not a claim that the minimum scope passes review. The safer product decision is to keep the current app from becoming default until the WAP behavior is either implemented or the Play review path is clarified.

## 5. Device and Play validation

### Device/framework checks

- API 26–28 legacy default-SMS selection; API 29+ `RoleManager` availability, role request and user grant/deny; Android 11+ package visibility if querying default package.
- Confirm the system's SMS role picker actually lists PureSMS after filters/components are installed. Resolve `SENDTO` and `RESPOND_VIA_MESSAGE` for `sms`, `smsto`, `mms`, `mmsto`; verify component permissions/export flags.
- Acquire and revoke role; verify permission grants/revocation and that app stops provider reads/writes. Test role change while foreground/background and after process recreation.
- Send/receive real SMS, multipart SMS, short replies, provider writes, duplicate SMS, notification permission allow/deny and redacted errors.
- Inject/test a WAP-Push MMS while PureSMS is default. Verify which receiver runs, result code, whether the framework deletes raw notification state, whether any other app receives it (expected not to when a default is selected), and whether the user gets a candid, actionable notice. Repeat on at least AOSP emulator plus multiple OEM/carrier devices; do not infer carrier behavior from a fake broadcast.
- Validate no unexpected MMS download, no hidden fabricated conversation item, no PDU/phone number in logs, and no claim that content is saved or retrievable.

### Google Play review checks

- Ensure app is genuinely a default SMS app and SMS is the prominent, complete core functionality; publish an accessible privacy policy and accurate store/data-safety disclosure.
- Ensure role is acquired before SMS permission requests; review and remove permissions not required by implemented core functionality; submit the Play Console Permissions Declaration Form with instructions explaining the SMS-first/MMS-deferred behavior.
- Do not submit a feature declaration saying MMS is supported. Ask Play policy/review to assess the declared default-SMS use case and unsupported WAP behavior. A closed/internal test is useful but is not final policy approval.
- Record Play's decision. If reviewer requires MMS behavior or rejects the WAP handling, the product must either implement the minimum viable MMS path or not ship/request sensitive SMS permissions as a Play default handler.

## 6. Findings against the current PureSMS baseline

At the Milestone 4A audit baseline, the manifest had only the SMS receiver and no SENDTO, response service or WAP receiver. Inbox requested `READ_SMS` before role acquisition; repository access was not comprehensively gated; no privacy-policy document existed.

## 7. Milestone 4B implementation state

- The manifest now declares launcher and SENDTO handling for `sms`, `smsto`, `mms`, and `mmsto`; a protected/exported `RESPOND_VIA_MESSAGE` service with those schemes; the protected/exported `SMS_DELIVER` receiver; and the protected/exported WAP-Push receiver for `application/vnd.wap.mms-message`. Android 11+ package visibility query is present for the SMS delivery action.
- Android 10+ uses `RoleManager.isRoleAvailable`/`isRoleHeld`; supported earlier versions retain the legacy default-SMS chooser. Role acquisition is never automatic: the user must press a role button, review an MMS-risk confirmation, then approve Android's system picker.
- SMS provider reads and writes and SMS send submission are gated by current role state and the relevant `READ_SMS`/`SEND_SMS` runtime grant. Inbox requests `READ_SMS` only after role acquisition. Contacts and phone-state requests remain separate, user-triggered flows. Role loss is rechecked on foreground return, provider calls are gated, and visible conversation state is cleared or hidden on access failure.
- `SENDTO` opens an SMS draft without sending; MMS URI schemes display an explicit unsupported message. The response service accepts SMS schemes only and delegates an SMS reply to the existing provider/callback path. Unsupported MMS response schemes fail visibly where notification access permits.
- The WAP receiver does not parse the PDU, download content or insert a message row. It records only a local count reminder, attempts a generic notification, and sets a generic processing-error result. A local Inbox warning is shown when the app next opens. Notification permission/device behavior may block the system notification. Neither the result code nor the marker guarantees telephony preservation, retry, or delivery to a previous/other app.
- Static manifest components may satisfy a framework matcher, but picker resolution, role grants, actual WAP delivery, notification behavior and OEM behavior have not been device-verified. Do not treat this implementation as proof of complete default-handler functionality or Play approval. The role confirmation explicitly advises not using PureSMS as default where MMS is required.
- A draft privacy policy is in [PRIVACY_POLICY.md](PRIVACY_POLICY.md). It identifies source-review observations and release verification gaps; it is not a final or legally reviewed policy.

Milestone 4B deliberately does not implement full MMS or claim complete default-handler compliance. Build/test results and the physical-device validation matrix are recorded in [DEVELOPMENT_STATUS.md](DEVELOPMENT_STATUS.md).
