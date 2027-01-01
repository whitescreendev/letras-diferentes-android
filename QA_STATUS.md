# QA status (V1 initial candidate)

## Verified locally
- Website snapshot: 160/160 exact Git blobs; 90/90 original website tests.
- Android assets: all 15 reused file hashes verified after reversal of intentional HTML-only changes; original JS engines unmodified.
- 3,418 unique entries in generator and writer symbol tables, byte-identical arrays.
- Original market engine in Node VM: 316 quick, 316 bio, 316 writer, 300 game styles for PT-BR, EN-US, ES-MX.
- 15/15 targeted unit tests: source parity, catalogs, permissions, JavaScript clipboard/share/export/speech behavior with simulated native interface.
- Local browser launch unavailable because installed Chromium launcher lacks its binary; no local Android SDK/Gradle. Do not interpret local tests as Android runtime verification.

## Required before Play
- Successful Gradle build, inspect AAB/APK and Android lint output.
- Run real mobile Chromium regression and Android emulator/device startup.
- Install on a real Android phone and validate document picker (TXT/MD/DOCX/PDF), actual file export/share/voice, back/keyboard, offline, rotation, and performance.
- Review remote font use and license notices, final app-specific privacy URL, Data Safety and store assets.
- Confirm provisional package ID and configure owner-controlled Play signing. Never put signing material in this public repository.
