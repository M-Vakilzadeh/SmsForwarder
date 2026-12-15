# Follow-up items (not blocking completion)

These items need a real device/emulator or a product decision; all were kept conservative on branch `feature/bilingual-fa-en`.

1. **Visual device testing was not possible in this environment.**
   - No emulator/device was available for screenshots/Preview run. Lint, resource parsing, unit tests, debug and release builds were used instead.
   - Manual smoke test on a device is recommended for: Persian RTL drawer/toolbars, long Persian button labels at large system font size, dark/light theme, `server_setup_detail`, sender bottom sheets, and the task/alarm forms.
   - Pseudolocale/preview could not be rendered because Android Studio UI/emulator is unavailable; Lint and XML checks cover hardcoded/translation/RTL rule checks.

2. **Notification vibration toggle takes effect after app/service restart.**
   - The setting is persisted immediately and channel-selection is applied on next app start (Cactus config is built at `Application.onCreate`), so the UI shows the existing "restart required" toast. If immediate switching without restart is desired, add an explicit service restart action for Cactus/ForegroundService.

3. **Legacy expert-mode `@Page(name = "...")` annotations still contain upstream Chinese strings internally.**
   - Every fragment overrides `initTitle()` with a localized string resource, so these internal XPage route names are not displayed to users. They were left untouched to avoid unnecessary churn; they can be renamed to English identifiers in a cleanup PR.

4. **Some non-UI Chinese remains in upstream code on purpose.**
   - Logs/comments, database seed configs, Feishu default card templates, Bark regex heuristics and server component error strings are unchanged because they are non-UI or are part of existing wire behavior. They should only be changed if a product decision explicitly allows changing those payloads/seed data.

5. **Display digits remain ASCII in Persian.**
   - The task allowed optional Persian digits for display; ASCII digits were kept so all existing date/number display and parsing stay unchanged. If Persian digits are desired later, format only UI labels with a locale-aware formatter and never use them for input/wire values.

6. **Existing test `EnglishOnlyTest` was updated** to allow `values-fa` while still rejecting Chinese/English localized value folders and preserving default-English assertions. It now also checks new `AppLocale` normalization behavior.

7. **Vibration request also needs manual confirmation** that the repeated vibration the user observed was the foreground/Cactus notification channel and not an alarm task on their device. No alarm task was present in the bundled default config; the silent channel removes notification vibration by default. If a device has a user-created alarm task or another vibration source, that task/condition remains user-configurable and was not deleted.

8. **Lint invocation workaround:** `./gradlew lintDebug` fails before linting at the pre-existing `processDebugAndroidTestManifest` task because `androidTestImplementation 'androidx.test.ext:junit:1.3.0'` declares minSdk 21 while the app minSdk is 19. Lint itself was run with `-x processDebugAndroidTestManifest`; the six required checks (MissingTranslation, ExtraTranslation, HardcodedText, RtlHardcoded, RtlSymmetry, RtlEnabled) are all 0. Aligning the androidTest dependency or minSdk needs a separate build-config decision.
