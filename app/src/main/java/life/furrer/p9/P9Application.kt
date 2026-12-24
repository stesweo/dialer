package life.furrer.p9

import android.app.Application
import life.furrer.nine.core.KeyHelp
import life.furrer.nine.core.Nine
import life.furrer.nine.core.NineApp
import life.furrer.nine.core.NineSurface
import life.furrer.p9.settings.SettingsActivity

class P9Application : Application() {
    override fun onCreate() {
        super.onCreate()
        Nine.init(p9App)
    }
}

private val p9App = NineApp(
    id = "p9",
    name = "Dialer",
    tagline = "Phone, Qin style",
    settingsActivity = SettingsActivity::class.java,
    surfaces = listOf(
        NineSurface(
            id = "",
            name = "Dialer",
            introText = """
                Dialer ("Phone, Qin style") is a phone app for a keypad phone with no touchscreen: a
                dialer that doubles as call history, and a call screen driven entirely by the green
                key, the red key and the d-pad.

                Dial a number directly: as you type, the list shows the contacts and recent calls whose
                number contains those digits. With nothing typed, the list shows your call history
                instead, newest first and grouped by day.

                For Dialer to draw its own call screen and answer/end calls directly, it needs to be set
                as your phone's default app — the dialer's "*" menu offers this, and it also lives in
                Settings as "Default phone app". Until it's granted, dialing still works, it just hands
                the call off to whatever app already owns that role.
            """.trimIndent(),
            keyMap = listOf(
                KeyHelp("0–9", "Append to the dial string; the list filters live."),
                KeyHelp("Hold 0", "Insert \"+\"."),
                KeyHelp("Up / Down", "Move the selection."),
                KeyHelp("Left / Right", "Jump to the previous/next day or section."),
                KeyHelp("OK", "Open the selected contact, call, or dial the typed number."),
                KeyHelp("Call key", "Dial the selected row, or the typed digits."),
                KeyHelp("Back", "Delete the last digit."),
                KeyHelp("Hold Back", "Clear the whole dial string."),
                KeyHelp("Back, empty", "Close the dialer."),
                KeyHelp("#", "Toggle showing missed calls only; once something is typed, type \"#\"."),
                KeyHelp("*", "Open the menu: contacts, type \"*\", service code, new contact / add to existing contact, delete/clear history, settings."),
                KeyHelp("Service code", "From the menu: * and # type literally until cleared, for codes like *#06# or *100#; Call sends."),
                KeyHelp("Hold *", "Open Settings."),
                KeyHelp("— Ringing —", ""),
                KeyHelp("Call key / OK / 1", "Answer."),
                KeyHelp("End key / Back / 2", "Reject."),
                KeyHelp("# / 3 / Volume", "Silence the ringer."),
                KeyHelp("— During a call —", ""),
                KeyHelp("Up / Down", "Move the selection among Mute, Speaker, Hold, Keypad, End call."),
                KeyHelp("OK, or a row's own number", "Toggle or open the selected row."),
                KeyHelp("Keypad", "Enter DTMF mode — every digit plus \"*\"/\"#\" sends a tone."),
                KeyHelp("Back, in Keypad", "Return to the action list."),
                KeyHelp("Back, elsewhere", "Leave the call screen without ending the call."),
                KeyHelp("End key", "End the call."),
            ),
        ),
    ),
)
