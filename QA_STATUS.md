# QA status — V1 build candidate (2027-01-01)

## Verified source baseline
- Website snapshot: 160/160 exact Git blobs; 90/90 original website tests.
- Android assets: all 15 reused file hashes verified after reversal of intentional HTML-only changes; original JS engines unmodified.
- 3,418 distinct symbol entries in the original tables, byte-identical arrays.
- Original market engine: 316 quick, 316 bio, 316 writer, 300 game styles for PT-BR, EN-US, ES-MX.
- Targeted unit tests: 15/15 passed.
- Mobile Chromium regression: PASS across three locales, four tools, quick/style, aesthetic, writer/import TXT/copy, bio and game, with network blocked and native interface mocked.

## Verified CI build
- Build commit: 52c1c5c7e09a80f47834c01a9d047721cf16d171
- Successful Actions run: https://github.com/whitescreendev/letras-diferentes-android/actions/runs/53108153332
- Android build: SUCCESS, lint: 0 errors, 7 warnings. Both APK and AAB ZIP integrity and SHA-256 independently checked.
- APK: app-debug.apk (2,801,690 bytes), SHA-256 b70c88c8f82ebf994e1ca2094523c7266597e8537915f206a83ac481b3892f60
- AAB: app-release.aab (2,176,888 bytes), SHA-256 33db8409694fc21dd92200a08e581c278143483adae38032f2bc4ad2a612a878
- AAB is unsigned; no upload signing key is included.
- Package co.letrasdiferentes.android (provisional), version 1.0.0/1, minSdk 26, targetSdk 36.
- Merged APK permissions: INTERNET and the AndroidX package-scoped DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION; no mic, location, media/storage or advertising ID permission.
- Initial CI issues fixed: missing SDK command-line tools on runner, legacy back navigation migration to AndroidX, and API 27 navigation-bar theme attribute in base API 26 styles.
- Remaining lint warnings: target version newer available, callback attribute only applies to API 33+, AndroidX version newer available, JavaScript enabled for local WebView, Android 12+ backup rules, resource folder qualifier, and adaptive icon monochrome variant. These are not build blockers; review before publishing.

## Required before Play
- Android emulator or real-device installation/startup; real document picker (TXT/MD/DOCX/PDF), file export/share/voice, back/keyboard, offline, rotation and performance. Mobile Chromium is not native runtime verification.
- Review remote fonts and license notices, app-specific privacy URL, Data Safety and store assets.
- Confirm package ID and configure owner-controlled upload signing key; never put signing material in this public repository.
- Google Play review is not guaranteed, and no submission has been made.

## V1 release-readiness changes (pending new CI)
- Offline packaging of the nine existing handwriting fonts and their exact license files, source commit and Git blob hashes locked. Direct INTERNET permission removed.
- Android backup/device transfer disabling rules; themed icon; native Back fix. Original site assets remain byte-identical.
- New native instrumentation job and screenshots; current result pending.
- New store listing drafts, contact and privacy publication gates in play-store/.
