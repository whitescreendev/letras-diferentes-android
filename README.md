# Letras Diferentes — Android V1

Official Android application in development, isolated from the production website.

- Website: https://letrasdiferentes.co/
- Frozen web baseline: [6a79cdf48b20696e643145ddefebfd10b28360de](https://github.com/LetrasDiferentess/letrasdiferentess.github.io/commit/6a79cdf48b20696e643145ddefebfd10b28360de).
- Native Java Android shell loads bundled local web assets. Three existing locales, four original tabs, original Unicode engines.
- Target/compile API 36, minSdk 26, versionName 1.0.0. Provisional applicationId: co.letrasdiferentes.android. Confirm package identity with owner before Play submission.
- The same nine existing handwriting fonts are bundled with their licenses from a pinned Google Fonts revision. No direct internet permission; external voice and browser providers may independently use a network. No ads, analytics, account backend, or extra features.
- Research library remains on official site and is opened externally. Website deployment files are not included in Android project.

## Build and tests

Java 17, Gradle 8.13 and Android SDK Platform 36 / Build Tools 36.0.0.

```bash
python3 scripts/prepare-fonts.py
node --test qa/*.test.cjs
gradle :app:lintDebug :app:assembleDebug :app:bundleRelease
```

GitHub Actions bundles the pinned fonts, checks the build and runs desktop Chromium plus an Android 16 emulator instrumentation test. The release AAB is **unsigned**; it cannot be submitted to Google Play until the owner configures an upload key and completes review preparation.

The app reuses 15 original files from the frozen baseline, of which the five HTML pages have only the documented Android bridge insertion and privacy route adjustment. All eight original assets, including the engines and symbol tables, retain their Git blob identities. The 3,418 symbol entries are distinct and identical in both original tables; all three locales have 316 styles in quick/bio/writer and 300 in game after market enhancement.

See `QA_STATUS.md`, `qa/engine-audit.json`, `SOURCE_ORIGIN.json`, and `GIT_TREE_MANIFEST.json`. Node tests validate source integrity and the JS adapter, while the emulator instrumentation separately exercises real WebView, clipboard, file-provider and system UI boundaries. See the Actions run for actual results. Store listing and owner checklist are in `play-store/`. A draft public app-specific privacy page is under `docs/privacy/`; it must be hosted and verified before submission.
