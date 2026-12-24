# Dialer

A phone app for keypad phones (built for the Qin F21 Pro, Android 11+), in the same theme as the
Launcher: plain black screen, monospace text, D-pad driven.

- Dial by typing; the list filters contacts and call history live
- Green = call / answer, red = hang up / reject / missed
- Initial-letter profile icons in lists and on the call screen
- Incoming / in-call screen: answer, reject, silence, mute, speaker, hold, keypad, end

Keys: 0-9 type · Up/Down select · Left/Right day · OK/Call call · Back delete digit · `*` menu ·
`#` missed only. Ringing: Call/OK/1 answer, End/Back/2 reject, `#`/3/Volume silence.

Set it as the default phone app from the `*` menu or Settings.

## Build
GitHub Actions builds an APK on every push to main. Add repo secrets `KEYSTORE_BASE64`,
`KEYSTORE_PASSWORD`, `KEY_ALIAS` (same key as your other apps) for updatable signed releases.

## License
GPL-3.0-or-later. Derived from the Nine suite (Timo Furrer, https://git.sr.ht/~timofurrer/nine) via
the NineTailsFlip forks of P9 and nine-core; see LICENSE.
