package app.revanced.patches.youtube.misc.fix.savedstate

import app.revanced.patcher.composingFirstMethod
import app.revanced.patcher.instructions
import app.revanced.patcher.method
import app.revanced.patcher.parameterTypes
import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.patcher.returnType
import app.revanced.patcher.string

/**
 * Method that saves the watch page state into the activity saved-state Bundle:
 * putParcelable("watch_history_list_iterator", ...), putParcelable("playback_service_state", ...)
 */
internal val BytecodePatchContext.saveWatchPageStateMatch by composingFirstMethod {
    returnType("V")
    parameterTypes("Landroid/os/Bundle;")
    instructions(
        string { equals("watch_history_list_iterator") },
        method { toString() == "Landroid/os/Bundle;->putParcelable(Ljava/lang/String;Landroid/os/Parcelable;)V" },
        string { equals("playback_service_state") },
    )
}
