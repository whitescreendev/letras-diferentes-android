# QA status — V1 release candidate (2027-01-01)

## Source freeze
- Website snapshot: 160/160 exact Git blobs; 90/90 original website tests.
- Original JS engines unmodified. The 3,418 distinct symbol entries and market engines are retained: 316 quick/bio/writer styles each, 300 game styles, PT-BR/EN-US/ES-MX.
- Nine original handwriting fonts are bundled from pinned upstream sources; hash checks and license documents included.
- No changes to the live website repository; Android has a separate repository.

## Verified latest build
- Build and test commit: 7430d68338b7d9efab99594d400dd226c410b7c4.
- Actions: https://github.com/whitescreendev/letras-diferentes-android/actions/runs/53110186168
- Android compilation, 16/16 targeted tests and browser regression: PASS. Lint: 0 errors, 7 warnings (dependency/target updates, JavaScript for local content, API-specific/theme items).
- APK (3,976,214 bytes): SHA-256 91c23fe77fefa1f02f7b8054005f8d525b7fae875b748657b62b892809e725aa
- Unsigned AAB (3,271,855 bytes): SHA-256 8a25d50244de2cc2661797f7862e248efcee2c125fbd92bee8fa2e12584b85b3
- ZIP integrity verified. No signing material included.
- Package co.letrasdiferentes.android (owner-confirmed), version 1.0.0/1, minSdk 26, targetSdk 36.
- Merged APK permission audit: only package-scoped AndroidX DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION; no INTERNET, microphone, location, broad storage or ad ID permission.
- Local backup and transfer exclusions. No own backend/ads/analytics/login.

## Native verification
- Earlier Android API 36 emulator run confirmed actual WebView startup offline, all three locales, four tools, nine local fonts, text generator, aesthetic output, actual Android clipboard, bio/game, TXT parser and JS-to-native staging plus content provider bytes.
- Two earlier test attempts stopped before verifying opening the file picker; the test omitted opening the hidden in-app More menu. The latest commit corrects this UI test, not the functional tool.
- Latest emulator run (API 36, Android 16): SUCCESS. Instrumentation: OK (1 test), 75.906 seconds; all required native smoke checks passed.
- Confirmed real Android open-document picker, create-document picker and share chooser opened and returned; Android Back closed an in-app modal. This is not a complete real-file selection/save/share round-trip.
- Screenshot inspection revealed missing-glyph boxes in some randomized Unicode combinations and a few mixed-language labels carried from the existing web engine. Android glyph compatibility still needs real-device verification and bounded fallback work before public release; do not claim universal rendering. Some QA captures also show system copy feedback/temporary toasts. These are QA evidence, not final store screenshots.

## Remaining release gates
- Real-device install, actual DOCX/PDF/TXT/MD selection, saving and sharing actual files, optional recognition service, keyboard/rotation/performance. Recheck Unicode glyph coverage and PT-BR localization; capture clean store screenshots after fixes/checks. Automated smoke checks are not substitutes for real-phone testing.
- Publish and verify the app-specific public HTTPS privacy page. The policy content and contact are ready; its public URL is not yet confirmed live.
- Owner-confirmed support email: whitescreen.dev@gmail.com.
- Owner has no Google Play Console account yet. Register and complete actual legal identity/device checks; sign AAB with an owner-controlled upload key and complete applicable testing/Play listing/review. Draft Data Safety is not a submitted declaration.
- Google Play approval is not guaranteed. No app has been submitted.
