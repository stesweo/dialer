# Dialer

A phone app for keypad phones (built for the Qin F21 Pro, Android 11+). Plain Java, no libraries,
the same teal-terminal look as the Calendar app.

Call handling follows the structure of the LineageOS Dialer (an `InCallService` that draws the
call screen, silence through `TelecomManager`, the default-phone-app role). The code is new and
much smaller: the original is ~900 files built on AOSP-only tooling.

## Keys
| Where | Keys |
|---|---|
| Everywhere | Left/Right: Favorites / Recents / Contacts / Dialpad - Up/Down: move - Call: call the selected row - Menu (or the three dots): options, or settings |
| Recents | OK: call - Menu: options for the number - # : missed calls only |
| Dialpad | 0-9 * #: type (hold 0: +) - names work too, on the letters of the keys - Back: delete |
| Contacts | Type a name or number in the search field (the phone's own keyboard) - OK on a contact: call, message, favorite, view, copy. Favorites are listed first |
| Ringing | OK or Call: answer - End: reject - **Back: silence the ringer, Back again: leave the screen** - Volume: silence |
| In a call | Up/Down + OK, or the row number - End: hang up - Back: leave the screen (the call goes on; use the notification or the RETURN TO CALL row to come back) |

Choose the app as the default phone app from the banner above any list or from settings.

## Settings
Modelled on the LineageOS Dialer's: sort order and name format, ringtone, ring vibration, dialpad
tones, do not disturb and vibrations during calls, and links to the system's quick response, calling
account, call, blocked number, voicemail and accessibility screens. Call recording and number lookup
are left out.

## Build
GitHub Actions builds an APK on every push to `main`. Add the repo secrets `KEYSTORE_BASE64`,
`KEYSTORE_PASSWORD`, `KEY_ALIAS` for signed, updatable releases.

## License
Icons are Material Icons (Apache-2.0).

Apache-2.0 (see LICENSE).
