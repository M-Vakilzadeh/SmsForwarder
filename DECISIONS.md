# Decisions

Log of ambiguities/risks resolved conservatively on branch `feature/bilingual-fa-en`.

## Sync failure handling

- **Ambiguity:** A wrong/unreachable server URL still looked like a successful sync because `SyncWorker` ignored the heartbeat result.
- **Decision:** Treat only `HeartbeatOutcome.SUCCESS` as sync success. On a missing webhook channel, a wrong URL, timeout, HTTP error or exception, post `EVENT_SYNC_FINISHED(false)` and return `Result.failure()` instead of claiming success or re-queuing calls. This avoids retry storms against a wrong server. No request URL, header, body or HTTP method was changed.
- **Why:** The user must see a failure state for an unavailable/misconfigured server; the periodic heartbeat worker still covers later recovery.

## Language selection and runtime switching

- **Ambiguity:** The old app used the third-party `MultiLanguages` library and forced English globally, while the task asks for standard Per-App Language with system/English/Persian options.
- **Decision:** Removed the forced-English `MultiLanguages` hooks and implemented standard `AppCompatDelegate.setApplicationLocales` + `res/xml/locales_config.xml` (`en`, `fa`) + `android:localeConfig` + `AppLocalesMetadataHolderService` with `autoStoreLocales=true`. The selected tag is persisted in `SettingUtils.appLanguageTag`; default is empty string (follow system). System/English/Persian are offered both in the simple-mode settings dialog (gear icon) and expert Settings screen; switching recreates via AppCompat with no manual restart loop.
- **Why:** Standard platform/AppCompat behavior, safe persistence, and no new dependencies.

## Payload / network immutability

- **Constraint:** No server URL, endpoint, HTTP method, parameter name/value, body, header (Accept-Language/User-Agent), interceptor, DTO, enum serialization, date/number format or auth logic may change.
- **Decision:**
  - Keep `Locale.setDefault(Locale.ENGLISH)` (same as the previous English-only behavior) so existing `SimpleDateFormat`, `String.format`, parsing and `Locale.getDefault()` calls continue producing identical ASCII/English wire values even when the UI is Persian.
  - Data/payload builders that used localized `getString` are pinned to an English resource context (`AppLocale.englishContext`): `PhoneUtils` call message, `MsgInfo` template/tag replacement, `BatteryUtils`, `BatteryInfo`, `LocationInfo`, `ContactInfo`, `ImageInfo`, `CallLogWorker`/`DailyForwardWorker` unknown-number fallback, `NetworkWorker`/`SimWorker` payload text, and a separate English `PAYLOAD_CALL_TYPE_MAP` for call-type placeholders. UI code still uses localized resources/labels.
  - UI call-type map `CALL_TYPE_MAP` remains localized for display, while payload uses the new English map.
  - Technical/logic keys are `translatable="false"` and kept out of `values-fa`: `tag_*`, rule syntax tokens (`CONJUNCTION_*`, `FILED_*`, `SURE_*`, `CHECK_*`), regex patterns, URLs, HTTP methods/protocol names, `pushplus` website values (used in `==` and sent to server), `other_mail_type` (stored value), and `app_name`.
  - Network sender classes (`WebhookUtils`, `WebhookSyncUtils`, DTOs, interceptors, etc.) were not edited. `UrlSchemeUtils` only changed a user-visible success log message; it does not affect the request.
- **Why:** The strict requirement is that Persian UI must not alter any wire format or stored technical value.

## Localized-string conditions

- **Ambiguity:** Some logic compared `item.name`/title strings that were localized (`ClientFragment`, `ServiceProtocolFragment`).
- **Decision:** `ClientFragment` now branches on stable fragment class paths; `ServiceProtocolFragment` receives an explicit `isPrivacy` boolean. `EmailFragment` keeps `other_mail_type` as an untranslatable stored key. `PushplusUtils`/`PushplusFragment` keep the website domain values untranslatable.
- **Why:** Switching language must never break feature detection or stored configuration.

## Digits and dates

- **Decision:** Added `DigitsUtils` to normalize Persian/Arabic-Indic digits typed by users to ASCII before validation/parsing (ports, proxy ports, phone-input numeric fields, coordinates, sub-Ids, chat/message IDs, location interval/distance, common IP/port checks). It preserves the original format otherwise.
- **Decision:** Displayed dates/numbers remain ASCII/English digits (display-side Persian digits were optional in the request; keeping ASCII avoids changing any existing formatting/parsing behavior).
- **Why:** Conservative and consistent with the payload-immutability requirement.

## RTL and appearance

- **Decision:** `supportsRtl=true` was already present; replaced the four remaining `left|top` hardcoded gravities with `start|top`, added `autoMirrored="true"` to directional vector icons (back/reply/swap/logout/arrows), kept non-directional icons unmirrored. `right/left` fields in layouts were checked; existing layouts mostly already used `start/end`.
- **Decision:** Inherently LTR inputs (`textUri` fields that exist in layouts) get `textDirection="ltr"` + `textAlignment="viewStart"`; server URL display uses `BidiFormatter` with LTR heuristic. No new `left/right` literals were introduced.
- **Decision:** Bundled Vazirmatn Regular/Bold (OFL license included at `app/src/main/assets/licenses/Vazirmatn-OFL.txt`) in `res/font`, applied only via `values-fa/styles.xml` (`AppTheme`, `DialogTheme`), keeping the system/current font for English. `letterSpacing` was not set anywhere in layouts, so no extra override was needed.
- **Why:** RTL correctness without touching English appearance.

## Vibration setting (latest request)

- **Ambiguity:** The strong vibration every few minutes came from the always-on foreground notification channel (`IMPORTANCE_HIGH` with a 1s/0.5s/1s vibration pattern) used by `ForegroundService` and Cactus; existing Android channels retain old settings once created.
- **Decision:** Added a new default-off setting `enableNotificationVibration` (`DEFAULT_NOTIFICATION_VIBRATION = false`). Two channels are created: `cn.ppps.forwarder.silent` (`IMPORTANCE_LOW`, no vibration, no sound) and `cn.ppps.forwarder.vibrate` (`IMPORTANCE_HIGH`, vibration pattern). The silent channel is selected by default for both `ForegroundService` and Cactus. In the simple-mode settings dialog opened by the gear icon (`AccessSetupDialog`), a new "Notification vibration" row toggles the setting and shows Enabled/Disabled; the existing "restart needed" message is shown because the Cactus service/channel choice is applied at next start. `setOnlyAlertOnce(true)` was added to the service notification so updates do not re-alert.
- **Why:** Default silent behavior fixes the repeated strong vibration and the toggle is reachable from the same gear settings icon; separate channel IDs also fix already-created legacy vibration channels on existing installs.

## Bilingual scope

- **Decision:** All 1305 translatable string keys have Persian translations in `values-fa/strings.xml` with identical keys and placeholder sets (tested). Remaining Chinese text in code is limited to logs/comments, legacy wire templates (Feishu/Bark parsing rules), default database seed content and server component error strings, because changing them would alter server payloads/legacy behavior or is non-UI. User-visible Chinese errors in `ClientFragment`, `CronFragment`, `PgpUtils`, `OpenKeychainMailUtils`, `RuleLine`, `ActionWorker` and `UrlSchemeUtils` were moved to resources.
- **Why:** Preserve server protocol exactly while localizing the UI.

## Sale call log server check (3.5.17)

- **Decision:** The app now reads `sale_call_logs` through the new read-only n8n API `POST /webhook/v1/sale-call-logs` (`SaleCallLogsApi`, header `X-API-KEY`), with pagination by `next_cursor`. The simple screen has a "Check server" button; choosing a date filter, finishing a successful sync, or pressing the button fetches the selected Jalali range and marks each call as Synced / Not synced. The existing `datasender` ingest payload and `UsersCallLog` were not touched.
- **Decision:** Because the ingest format is unchanged, matching uses the fields that both sides can derive deterministically: normalized phone number (Iran prefixes/Persian digits) + Jalali `pdate` + local `HH:mm:ss` wall-clock time, with a multiset count for identical duplicates. `ReconcileWorker` now performs the same read-only check for the last 72 hours instead of posting to the removed/non-existent `/batch` route.
- **Decision:** The API key lives in `SettingUtils.saleCallLogsApiKey` with the server-issued default key; rotate it in n8n and override the preference if the credential changes.
- **Why:** Gives the user an authoritative server-side answer without changing ingest behavior or database schema.

## Device compatibility and sync fixes (3.5.24)

- **Crash on Android < 7.0 and < 5.0:** `AppLocale` accessed `Configuration.locales` directly (API 24+) and `Locale.forLanguageTag` (API 21+). It now uses `ConfigurationCompat.getLocales` and constructs the supported `en`/`fa` locales with the Locale constructor, so API 19+ starts and switches language safely.
- **Crash on Android 12+/13+ and stale Cactus jobs:** Removed the unmaintained Cactus dependency and its receiver/service setup. Older installs may still have Cactus WorkManager/JobScheduler work; `App` cancels them on startup. The app's own `ForegroundService` is the single keep-alive and is now started safely even when Android 12+ rejects a background start; `MainActivity` also ensures it is running while visible.
- **Startup/receiver robustness:** Dynamic receivers use `ContextCompat.registerReceiver(... RECEIVER_NOT_EXPORTED)`. ForegroundService start and optional service starts are isolated so one failure cannot abort worker scheduling or receiver registration. `PhoneStateReceiver` tolerates missing extras and catches broadcast errors instead of crashing the process.
- **Device call-log differences:** `PhoneUtils.getCallInfoList` now reads every OEM column defensively (`safeString`/`safeLong`/`safeInt`), skips a malformed row instead of aborting the whole query, and explicitly sorts by date descending. This prevents empty/partial call lists on devices whose SIM/account columns are null or text.
- **Sync matching and paging:** `SaleCallSync.normalizeTime` canonicalizes server time variants (leading zeros, single-digit parts, fractional seconds, ISO timestamps) to `HH:mm:ss`. `SaleCallLogsApi` sanitizes nullable JSON row fields, allows up to 1000 pages, and rejects repeated cursors instead of failing early or looping forever. Webhook settings for heartbeat/call sync now prefer the webhook sender referenced by the active rule rather than whichever webhook sender happens to be first.

## Principled full call-log batch sync (3.5.18)

- **Decision:** `SyncWorker` no longer queues every historical phone call as an individual `/webhook/datasender` request. `SaleCallBatchSync` groups all local ended calls (types 1..3) by Jalali month, queries `sale_call_logs` once for each changed/incomplete month, and skips months whose stored complete signature still matches the local calls. Missing calls are sent in batches of 200 through the new n8n endpoint `POST /webhook/v1/sale-call-logs/batch` (Directus bulk create with server-side dedup by normalized number + pdate + time).
- **Decision:** Per-month status (`complete`, `incomplete`, `failed`, missing count, local signature) is persisted in `SettingUtils.callSyncMonthStatus`; the simple screen shows scrollable month chips with synced/incomplete status and live progress text for month checks and 200-call batches. After each accepted batch, local `Msg` records are inserted and pending call logs are marked sent so the sweep/resend paths never re-send those calls one by one; `SweepWorker` and `SyncWorker.resendPendingLogs` skip `type == "call"` logs.
- **Decision:** `ReconcileWorker` only enqueues the unique `SyncWorker` request (WorkManager KEEP prevents overlap); complete months are also used by `CallHistory.merge` to show each call as synced without extra read requests.
- **Why:** Guarantees no phone call is missing on the server while avoiding per-call request storms, duplicate sends, and stale repeated month queries. `datasender` and the `UsersCallLog` mirror remain unchanged.

## Persian expert name and phone lookup (3.5.28)

- **Decision:** `ServerSetup.validName` now accepts only Persian/Arabic-script letters, spaces and ZWNJ (normalizing Arabic yeh/kaf and collapsing spaces); Latin names, digits, emoji and punctuation are rejected with `name_must_be_persian`. `ServerSetup.validPhone` normalizes Iranian mobiles (`+98`/`0098`/`98`/Persian digits/spaces) to `09xxxxxxxxx`.
- **Decision:** The simple header/settings dialog and first-run setup collect the phone number (`SettingUtils.expertPhone`, preference `expert_phone`) next to the Persian name. Saving validates both; a required non-cancelable dialog forces existing installs with a non-Persian name or missing phone to fix it before the simple screen can be used. Call-log sync also waits until both are valid.
- **Decision:** Realtime call content includes a `Phone number: <09...>` line before the `{{DEVICE_NAME}}` footer; batch requests include top-level `expert_phone`; heartbeat payloads include `expert_phone`. Payload field names/order for existing values are unchanged.
- **Decision:** n8n workflow `f9AZP9JDlz52Wym8` was extended (script `api connections/n8n/src/scripts/add-expert-name-lookup.ts`) with SQL nodes that normalize the phone and look up `full_name` from `DMPort.dbo.vw_hrp_user_phone` (preferring Personal, then lowest personnel code) for datasender, batch and logger-alert. The name/phone are written to `sale_call_logs.expert_name` / `expert_phone` (Directus fields added) while `user` stays the typed Persian name; `UsersLastOnline.username` stores the official name with typed fallback.
- **Decision:** `DMPort.dbo.sale_call_logs` view now exposes `COALESCE(expert_name, user) AS user` plus `expert_phone`; Metabase card 2104 selects `expert_phone`, shows the official name as «کارشناس» and phone as «شماره کارشناس», and uses `LEFT OUTER JOIN` instead of `LEFT HASH JOIN` so dashboard filters work.
- **Why:** The app still matches its own typed name for sync/dedup, while n8n and the dashboard resolve/display the canonical expert name from the phone directory.
