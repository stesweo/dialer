# Dialer

A phone app for keypad phones (built for the Qin F21 Pro, Android 11+). Plain Java, no libraries,
the same teal-terminal look as the Calendar app.

Call handling follows the structure of the LineageOS Dialer (an `InCallService` that draws the
call screen, silence through `TelecomManager`, the default-phone-app role). The code is new and
much smaller: the original is ~900 files built on AOSP-only tooling.

## Keys
| Where | Keys |
|---|---|
| Everywhere | OK: menu for the selected contact, call or number - Call: call it - Left/Right: Favorites / Recents / Contacts - Up/Down: move - Menu (or the three dots): options, or settings |
| Lists | 0-9 * #: start dialling (hold 0: +) - contacts matching the digits, by number or by name on the keys, are listed - Back: delete |
| Search | Up from the top of a list selects the search field; type a name or number with the phone's own keyboard. Favorites are listed first. Right goes on to the settings three-dots (in typed text, once the cursor is at the end) |
| Ringing | OK or Call: answer - End: reject - **Back: silence the ringer, Back again: leave the screen** - Volume: silence |
| In a call | Up/Down + OK, or the row number - End: hang up - Back: leave the screen (the call goes on; use the notification or the RETURN TO CALL row to come back) |

Choose the app as the default phone app from the banner above any list or from settings.

## Spam
OK on a caller offers **Report spam** and **Block**. Reported numbers, and unsaved numbers in
India's 140 telemarketing series, get a red SPAM label on the call screen, the notification and
the lists. The label never silences or rejects a call; only Block does. Reports stay on the phone.

## Settings
Modelled on the LineageOS Dialer's: sort order and name format, ringtone, ring vibration, dialpad
tones, do not disturb and vibrations during calls, and a switch to hide the hint box. Calling SIM,
quick responses and blocked numbers are in the app's own style; "Network settings" opens
Android's screen (forwarding, call waiting and so on), which an app cannot restyle. Call recording
and number lookup are left out.

## Build
GitHub Actions builds an APK on every push to `main`. Add the repo secrets `KEYSTORE_BASE64`,
`KEYSTORE_PASSWORD`, `KEY_ALIAS` for signed, updatable releases.

## License
Icons are Material Icons (Apache-2.0). The font is Cascadia Mono by Microsoft (SIL Open Font
License, `app/src/main/assets/OFL.txt`).

Apache-2.0 (see LICENSE).
