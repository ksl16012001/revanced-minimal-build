package app.revanced.patches.youtube.misc.fix.savedstate

import app.revanced.patcher.extensions.addInstruction
import app.revanced.patcher.extensions.getInstruction
import app.revanced.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction

/**
 * YouTube serializes the whole "watch history list iterator" into the activity saved state.
 * On long videos this grows past the Binder limit (observed 564 KB and 1 042 KB), so when the
 * activity is stopped (app sent to background without PiP) the process crashes with
 * TransactionTooLargeException and playback has to be restarted from scratch.
 * The restore path already handles a missing/null value, so simply store null instead.
 */
@Suppress("unused")
val fixOversizedSavedStatePatch = bytecodePatch(
    name = "Fix oversized saved state",
    description = "Prevents a crash (TransactionTooLargeException) when the app is sent to the background " +
            "while watching very long videos, by not saving the watch history iterator state.",
) {
    compatibleWith(
        "com.google.android.youtube"(
            "20.14.43",
            "20.21.37",
            "20.26.46",
            "20.31.42",
            "20.37.48",
            "20.40.45",
        ),
    )

    apply {
        saveWatchPageStateMatch.let {
            val putParcelableIndex = it[1]
            it.method.apply {
                // invoke-virtual {bundle, key, value}: value is registerE.
                val valueRegister = getInstruction<FiveRegisterInstruction>(putParcelableIndex).registerE
                val const = if (valueRegister < 16) "const/4" else "const/16"
                addInstruction(putParcelableIndex, "$const v$valueRegister, 0x0")
            }
        }
    }
}
