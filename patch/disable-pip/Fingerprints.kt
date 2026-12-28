package app.revanced.patches.youtube.misc.pip

import app.revanced.patcher.composingFirstMethod
import app.revanced.patcher.instructions
import app.revanced.patcher.method
import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.patcher.returnType
import app.revanced.patcher.string

/**
 * Method that asks AppOpsManager whether the app may use picture-in-picture:
 * checkOpNoThrow("android:picture_in_picture", uid, pkg) and compares the result to MODE_ERRORED (2).
 */
internal val BytecodePatchContext.pictureInPictureAppOpCheckMatch by composingFirstMethod {
    returnType("Lcom/google/common/util/concurrent/ListenableFuture;")
    instructions(
        string { equals("android:picture_in_picture") },
        method { toString() == "Landroid/app/AppOpsManager;->checkOpNoThrow(Ljava/lang/String;ILjava/lang/String;)I" },
    )
}
