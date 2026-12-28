package app.revanced.patches.youtube.misc.pip

import app.revanced.patcher.extensions.addInstruction
import app.revanced.patcher.extensions.getInstruction
import app.revanced.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction

/**
 * Makes the app behave as if the user denied the picture-in-picture app-op
 * (`cmd appops set <pkg> PICTURE_IN_PICTURE deny`), so leaving the app keeps
 * playing in the background without opening the floating PiP window.
 * The app-op state itself is lost on reinstall or ROM flash; this keeps it in the APK.
 */
@Suppress("unused")
val disablePictureInPicturePatch = bytecodePatch(
    name = "Disable picture-in-picture",
    description = "Never enters picture-in-picture when leaving the app. " +
            "Playback continues in the background if background playback is enabled.",
    use = false,
) {
    compatibleWith("com.google.android.youtube")

    apply {
        pictureInPictureAppOpCheckMatch.let {
            val moveResultIndex = it[1] + 1
            it.method.apply {
                val register = getInstruction<OneRegisterInstruction>(moveResultIndex).registerA
                // AppOpsManager.MODE_ERRORED, the value the app treats as "PiP not allowed".
                addInstruction(moveResultIndex + 1, "const/4 v$register, 0x2")
            }
        }
    }
}
