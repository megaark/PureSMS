# PureSMS Privacy Policy — Draft for Review

**Draft status:** This document is a preparation draft, not an approved or published privacy policy. It describes the current source-level design as reviewed for Milestone 5. It has not been reviewed by legal counsel, verified against a release artifact or all dependencies, or validated through network/device testing. Update it before distribution and do not treat it as a final privacy representation.

## SMS access and processing

PureSMS is designed to read SMS rows from Android's system SMS provider after the user chooses the default SMS role and grants any permission Android requires. While it holds the role, the app reads message addresses, text, dates, status, read state and subscription identifiers to display the inbox and conversations. Incoming SMS delivery data is parsed and written to the system provider; duplicate checks compare sender address, timestamp, body and subscription when available. Outgoing SMS is submitted through Android `SmsManager`; provider history and send/delivery callback state may be updated when available.

Android's SMS provider is the message-history source. PureSMS does not create local message-history rows for MMS. The current MMS receiver records only a local count/time reminder and attempts a content-free notification; it does not parse, download, or save MMS content. Android does not guarantee that another messaging app will receive an unsupported MMS.

## Smart Inbox classification and on-device processing

Smart Inbox reads message text already available from the Android SMS provider and applies deterministic regular-expression/keyword rules in the app process on the device. It is a rule-based classifier, **not machine learning or an AI model**. The current build has no model files, tokenizer, inference runtime, cloud AI, remote classification endpoint, or third-party message-processing service. No SMS content is sent to an AI service. Automatic category assignment and OTP recognition work offline; user metadata is local.

The classifier returns a category, a fixed reason string, a heuristic score, and—in limited high-confidence OTP cases—a candidate code in memory. OTP extraction requires explicit OTP/verification wording and exactly one nearby 4–8 digit candidate. The code is shown in the app and copied only when the user taps Copy; this sends the selected code to Android's clipboard service, whose availability/visibility follows Android's platform behavior. PureSMS does not auto-forward, delete, or put extracted OTP values into notification previews. This pattern is not guaranteed to recognize every OTP and can produce false positives/negatives.

Categories include Personal, OTP, Banking, Promotions, Services, Spam/Suspicious, and Unknown. Automatic Banking recognition is off by default and can be disabled. It does not parse transaction amounts or balances, build spending profiles, aggregate activity, or generate financial summaries. An explicit user correction or sender rule can still assign Banking; the toggle controls automatic Banking detection. Classification labels are advisory, not verified sender identity or financial facts.

## Classification rules and local metadata

App-specific metadata is stored in a private SQLite database. It contains per-message provider IDs, normalized sender-address keys and user category choices; sender-address rules, category visibility/order, and the automatic Banking preference. It does not duplicate SMS bodies or extracted OTP codes. Per-message corrections are more specific than sender rules; sender rules take precedence over automatic local predictions. “Future only” rules use the provider message timestamp as a cutoff. Sender address matching does not authenticate the sender. The latest correction's Undo state is held in the current app process and is not guaranteed to survive process termination.

Deleting a message from Android's SMS provider does not happen through Smart Inbox. On the next successful full inbox refresh, stale per-message override metadata is pruned; sender rules remain until the user removes them. Clearing PureSMS app storage or uninstalling removes app-private classification metadata, but does not delete the system SMS provider's history.

## Contacts

Contact-name lookup is optional. If the user selects “Show names” and grants Contacts access, PureSMS queries Android Contacts using phone-address lookup and uses returned names to label conversations. The current implementation does not intentionally copy the contacts database into PureSMS storage. Contact names and addresses are not included in the documented UI error messages; logging and runtime behavior still require release verification.

## SIM subscription information

If the user chooses the SIM selector and grants phone-state access, PureSMS reads active subscription IDs, SIM slot indices, carrier names and subscription display names to label available SIMs. A per-conversation SIM choice is kept in app-private preferences; its key is derived from the normalized conversation address. SMS provider rows can contain the subscription ID used for a message. The app does not intentionally collect SIM information for an account or analytics service.

## Local storage and theme settings

SMS history remains in Android's SMS provider. App-private local state includes theme preferences, per-conversation SIM choices, bounded SMS callback aggregation metadata, a count-only reminder for unsupported MMS deliveries, and Smart Inbox category/rule metadata. Smart Inbox metadata includes sender-address keys and message provider IDs, but not full message text or extracted OTP values. The callback metadata does not intentionally include message text or phone numbers. Theme settings use Preferences DataStore and are separate from SMS-provider state. No separate database encryption layer was added in this milestone; storage relies on Android app-private storage protections and should receive a security review.

## Backup and restore

The current application manifest sets `android:allowBackup="false"`. PureSMS has no in-app message export, backup, or restore feature. SMS history is managed by Android's telephony provider and is not deleted by clearing PureSMS's app-private data. Behavior of device-to-device migration and OEM backup tools must be checked on supported devices; this draft does not promise that system-managed SMS or app preferences are included or excluded from every device migration path.

## External data transmission

The current source manifest does not declare Android's `INTERNET` permission, and the reviewed application source contains no account, analytics, advertising, message-upload client, external AI service, or remote model inference. Smart Inbox classification is local-only. This is a source-review observation, not a verified guarantee about every packaged dependency, merged manifest, platform service, carrier path, or future build. SMS transport necessarily uses Android telephony and the carrier/network selected by the device; carrier fees and processing may apply. Before release, inspect the final merged manifest and dependency behavior and test the release artifact.

## Diagnostics and logging

The reviewed SMS paths use generic operational log messages and are intended not to log message text or phone numbers. Smart Inbox classification does not log message text, sender addresses, or OTP values; its diagnostics are restricted to category/source/score fields and are not currently emitted. Exception details and third-party/platform diagnostics have not been comprehensively scrubbed or audited; logs may contain technical data. Do not send logs containing message content or identifiers to support without user review and redaction. A final release logging audit is still required.

## User choices and data deletion

Users can deny or revoke the SMS role and individual runtime permissions in Android settings. Without the role, PureSMS gates SMS-provider reads/writes and stops its SMS delivery processing. Users can turn off notifications through Android settings. App-private settings and local markers can be removed by clearing app storage or uninstalling PureSMS; this does not remove SMS-provider history. Message deletion is not currently an implemented PureSMS feature, so users should use the device's SMS-provider/default messaging controls for message-history deletion. Requests for access, correction, export, or deletion of data need a product-supported process and applicable jurisdiction review before release; this draft does not promise a response channel or legal outcome.

## Open review items before publication

- Confirm the effective permissions and behavior in signed release artifacts, including role acquisition/loss and Android/OEM variations.
- Audit every dependency, log path, crash-reporting path, backup/migration path and network capability.
- Decide how users can contact the operator for privacy requests; provide a durable public contact and policy URL.
- Review applicable privacy, consumer-protection, SMS/Call Log, and Google Play requirements with qualified counsel and policy reviewers.
- Replace this draft with an approved policy that matches verified production behavior and store disclosures.
