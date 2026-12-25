package app.revanced.patches.youtube.misc.gms.bundle

import app.revanced.patcher.patch.resourcePatch
import app.revanced.patcher.patch.stringOption
import app.revanced.patches.youtube.misc.gms.gmsCoreSupportPatch
import app.revanced.util.asSequence
import org.w3c.dom.Element
import java.io.File

private const val ASSET_PATH = "assets/revanced_gmscore.apk"
private const val INSTALL_PERMISSION = "android.permission.REQUEST_INSTALL_PACKAGES"

/**
 * Stores a GmsCore APK inside the patched app so a single APK file is enough to distribute.
 * On first launch the shared extension (BundledGmsCoreInstaller) installs it after one confirmation.
 */
@Suppress("unused")
val bundleGmsCorePatch = resourcePatch(
    name = "Bundle GmsCore",
    description = "Stores a MicroG GmsCore APK inside the app and offers to install it " +
        "on first launch if GmsCore is missing.",
    use = false,
) {
    dependsOn(gmsCoreSupportPatch)

    compatibleWith("com.google.android.youtube")

    val gmsCoreApk by stringOption(
        name = "GmsCore APK",
        description = "Path to the MicroG GmsCore APK file to bundle.",
        required = true,
    )

    apply {
        val source = File(gmsCoreApk!!)
        require(source.isFile) { "GmsCore APK not found: $source" }

        val target = get(ASSET_PATH)
        target.parentFile?.mkdirs()
        source.copyTo(target, overwrite = true)

        document("AndroidManifest.xml").use { document ->
            val existing = document.getElementsByTagName("uses-permission").asSequence()
                .mapNotNull { (it as? Element)?.getAttribute("android:name") }.toSet()
            if (INSTALL_PERMISSION !in existing) {
                val element = document.createElement("uses-permission")
                element.setAttribute("android:name", INSTALL_PERMISSION)
                document.getElementsByTagName("manifest").item(0).appendChild(element)
            }
        }
    }
}
