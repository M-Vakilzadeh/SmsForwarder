# SmsForwarder – workflow rules

## After every code change

1. **TDD tests first**: write or update a failing unit test that describes the change, then make it pass
   (`./gradlew.bat testDebugUnitTest --console=plain`). Bug fixes get a regression test.
   Logic that is hard to unit-test (Android receivers/workers) should be pulled into small pure functions so it can be tested.
2. **Then build Release**: `./gradlew.bat assembleRelease --console=plain`.
   Do not report the change as done until the tests pass and the Release build is green.
   If either fails, report the exact error instead of claiming success.
3. **Publish on GitHub after every update**: bump `versions.gradle`, commit and push to `origin`,
   tag `v<version>.<YYMMDD>`, then create a GitHub release with the universal APK
   (`build/app/outputs/apk/release/SmsF_<version>*_universal_release.apk`) attached:
   `gh release create <tag> <apk> --repo M-Vakilzadeh/SmsForwarder --title ... --notes ...`.
4. **Version name carries the Jalali build date/time**: append it so users know when the build is
   from, e.g. `version_name = "3.5.9 (1405/09/23 14:30)"`; use the same suffix in the GitHub
   release title.

## Language

- Write everything in English, never Chinese: code comments, KDoc, commit messages, PR text, docs, changelogs, log messages and test names.
- Existing Chinese text may stay as it is. When you edit a line or block that has a Chinese comment, rewrite that comment in English.

## Build environment

```
export JAVA_HOME="C:/Users/M-Vakilzadeh/.jdks/jbr-17.0.14"   # Android Studio's bundled JBR 17
```

- Never run a CLI build while Android Studio is building (Windows locks `R.jar`); `gradlew --stop` releases it.
- Do not install a JDK; use the JBR above.
- Release signing needs `keystore/keystore.properties`; if it is missing, say so rather than changing the signing config.

---

<!-- BEGIN:ai-quick-start -->

# AI Quick Start

- What: SmsForwarder — Android app.
- Stack: Java/Kotlin + Gradle.
- Run: `./gradlew.bat assembleRelease --console=plain`.
- Verify: `./gradlew.bat testDebugUnitTest --console=plain` (tests first).
- Read first: `CLAUDE.md` (this file), `README.md`.

<!-- END:ai-quick-start -->

---

<!-- BEGIN:base-agent-rules -->

# Agent Instructions

Base rules for this project. Project-specific rules elsewhere in this file take precedence where they are stricter.

## Default mode

- Make the smallest change that satisfies the request. One logical change at a time.
- Stop as soon as the requested behavior works and is verified. Do not continue with extra
  refactors or cleanup.

## Exploration

- Locate code with search (grep/glob) first; open only the files needed for the change.
- Read the relevant function or region, not whole files, unless required.
- Do not re-read files that are already in context.

## Verification

- Run only targeted checks for the files you touched (a single test file, one lint/typecheck)
  when such a command exists.
- Do not run full test suites, full builds, or install dependencies unless explicitly asked.
- If a check cannot be run, say so and stop.

## Scope

- No new files, dependencies, config, or abstractions unless asked.
- No reformatting or comment-only edits to untouched code.
- Preserve existing style and public behavior.

## Documentation

- Docs are required, but keep them minimal and written for the next AI session: what the project
  is, how to run it, how to verify it, and what to read first.
- Update the existing `AGENTS.md`/`CLAUDE.md` (or the AI Quick Start above) instead of adding new
  documents unless asked.
- No long explanations or duplicated information.

## Reporting

- Final answer: what changed (`file:line`), how it was verified, and anything unresolved.
  Keep it short.

<!-- END:base-agent-rules -->
