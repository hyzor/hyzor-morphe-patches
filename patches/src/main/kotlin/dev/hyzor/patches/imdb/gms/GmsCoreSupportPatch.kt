/*
 * Ported from JoFSlash/morphe-patches (https://github.com/JoFSlash/morphe-patches),
 * GPLv3, and re-resolved for IMDb 9.3.8.109380300.
 */

package dev.hyzor.patches.imdb.gms

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.document
import app.morphe.patcher.patch.patch
import dev.hyzor.patches.imdb.gms.GmsCoreLists.ACTIONS
import dev.hyzor.patches.imdb.gms.GmsCoreLists.AUTHORITIES
import dev.hyzor.patches.imdb.gms.GmsCoreLists.PERMISSIONS
import dev.hyzor.patches.imdb.misc.extension.imdbExtensionPatch
import dev.hyzor.patches.imdb.shared.Constants.GMS_CORE_CHECK
import dev.hyzor.patches.imdb.shared.Constants.GMS_CORE_PACKAGE
import dev.hyzor.patches.imdb.shared.Constants.IMDB
import dev.hyzor.patches.imdb.shared.Constants.PACKAGE_NAME
import dev.hyzor.patches.imdb.shared.Constants.SIGNATURE
import dev.hyzor.patches.imdb.shared.Constants.VENDOR
import dev.hyzor.patches.imdb.shared.replaceStrings
import dev.hyzor.patches.shared.signature.spoofCertificateHeaderPatch
import org.w3c.dom.Element
import java.util.logging.Logger

/** Maps a Google Play services string to its Morphe MicroG counterpart, or null to keep it. */
private fun gmsCoreString(value: String): String? {
    if (value == "com.google") return VENDOR
    if (value == "com.google.android.gms") return GMS_CORE_PACKAGE
    if (value in PERMISSIONS || value in ACTIONS || value in AUTHORITIES) {
        return value.replace("com.google", VENDOR)
    }
    if (value.startsWith("content://")) {
        AUTHORITIES.firstOrNull { value.startsWith("content://$it") }?.let {
            return value.replace("content://$it", "content://" + it.replace("com.google", VENDOR))
        }
    }
    return null
}

/**
 * Routes IMDb's Google Play services calls, Google sign-in and FCM push to Morphe MicroG
 * (`app.morphe.android.gms`). A Morphe-signed APK can't talk to real Play services because
 * the signature no longer matches Google's; Morphe MicroG answers Google with IMDb's original
 * package and certificate, which is what IMDb's Google sign-in client is registered for.
 *
 * The patch rewrites the manifest and the Play services strings in bytecode, tells
 * `GooglePlayServicesUtilLight` that services are available (return 0), and hooks
 * `IMDbApplication.onCreate` to warn once when Morphe MicroG is missing.
 */
@Suppress("unused")
val gmsCoreSupportPatch = patch(
    name = "GmsCore support",
    description = "Makes signing in with Google (and push notifications) work through Morphe MicroG instead of " +
        "Google Play services. A patched app can't use Play services, because it is no longer signed by " +
        "IMDb. Needs Morphe MicroG 8.0 or newer (app.morphe.android.gms) installed, with your Google account added to it; " +
        "without it the app says once that Morphe MicroG is missing.",
    default = true,
) {
    compatibleWith(IMDB)

    dependsOn(imdbExtensionPatch, spoofCertificateHeaderPatch)

    execute {
        document("AndroidManifest.xml").use { document ->
            // Push messages and permissions come from Morphe MicroG instead of Play services.
            val all = document.getElementsByTagName("*")
            for (i in 0 until all.length) {
                val element = all.item(i) as? Element ?: continue
                val attributes = element.attributes
                for (j in 0 until attributes.length) {
                    val attribute = attributes.item(j)
                    val value = attribute.nodeValue ?: continue
                    when {
                        value.contains("com.google.android.c2dm") ->
                            attribute.nodeValue = value.replace(
                                "com.google.android.c2dm",
                                "$VENDOR.android.c2dm",
                            )
                        value in PERMISSIONS ->
                            attribute.nodeValue = value.replace("com.google", VENDOR)
                    }
                }
            }

            val application = document.getElementsByTagName("application").item(0) as Element
            fun metaData(name: String, value: String) = application.appendChild(
                document.createElement("meta-data").apply {
                    setAttribute("android:name", name)
                    setAttribute("android:value", value)
                },
            )
            // Morphe MicroG answers Google with the original package and certificate, which is
            // what IMDb's Google sign-in client is registered for.
            metaData("$GMS_CORE_PACKAGE.SPOOFED_PACKAGE_NAME", PACKAGE_NAME)
            metaData("$GMS_CORE_PACKAGE.SPOOFED_PACKAGE_SIGNATURE", SIGNATURE)
            // The entry keeps its old name for every MicroG. MicroG 8 reads it to see whether an app
            // still needs MicroG 7, before it offers to uninstall that one.
            metaData("app.revanced.MICROG_PACKAGE_NAME", GMS_CORE_PACKAGE)

            // Android 11+ only lets the app see Morphe MicroG when it is listed in <queries>.
            val manifest = document.documentElement
            val queries = document.getElementsByTagName("queries").item(0) as Element?
                ?: document.createElement("queries").also { manifest.insertBefore(it, application) }
            queries.appendChild(
                document.createElement("package").apply {
                    setAttribute("android:name", GMS_CORE_PACKAGE)
                },
            )
        }

        val changed = replaceStrings(::gmsCoreString)
        Logger.getLogger("IMDb GmsCore support")
            .info("Moved $changed Play services strings to Morphe MicroG")

        // GooglePlayServicesUtilLight.isGooglePlayServicesAvailable(Context, int) would
        // otherwise report Play services missing; Morphe MicroG is present.
        GooglePlayServicesAvailableFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return v0
            """.trimIndent(),
        )

        // Tell the user when Morphe MicroG is missing.
        ApplicationOnCreateFingerprint.method.addInstructions(
            0,
            "invoke-static { p0 }, $GMS_CORE_CHECK->check(Landroid/content/Context;)V",
        )
    }
}
