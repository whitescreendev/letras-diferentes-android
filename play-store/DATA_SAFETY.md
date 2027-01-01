# Data safety and Play preparation — draft, not a filed declaration
Based on audited V1 app architecture, final verification requires successful build, actual runtime test and Play Console owner approval.

| Data flow | Observed implementation | Review consequence |
|---|---|---|
| Entered text, local draft/history/settings | Bundled WebView JS, local storage | On-device processing; no own backend |
| Imported TXT/MD/DOCX/PDF | Android document picker, chosen content URI | User selects source; no broad storage permission |
| Text copy | Native Android ClipboardManager | Local system clipboard |
| Export, preview, share | Temporary app cache, Android document/share/view intents | Explicit user action; selected recipient app/provider controls further handling |
| Speech | Optional Android RecognizerIntent, returned recognized text | External service may process voice; review actual behavior and Data Safety rules, disclose in policy |
| Handwriting fonts | Nine licensed files bundled from pinned upstream sources | No runtime Google Fonts requests |
| External links | Explicit Android browser intent | Outside WebView; external site's policy and network handling apply |
| Ads, analytics, account backend | None in app | No ads/login/account deletion feature |
| Backup | allowBackup=false and explicit backup/device-transfer exclusions | Local data intended to remain on device; user can clear storage |

Do not check "no data collected or shared" blindly. Review the Play definitions and user-initiated/external service exceptions, including speech, with the owner. Generated privacy page must be published and verified. Owner confirmed support/privacy contact whitescreen.dev@gmail.com and permanent package ID co.letrasdiferentes.android; developer account identity verification is still pending.
Documentation: https://support.google.com/googleplay/android-developer/answer/10787469 ; https://support.google.com/googleplay/android-developer/answer/10144311 ; https://support.google.com/googleplay/android-developer/answer/9859455
