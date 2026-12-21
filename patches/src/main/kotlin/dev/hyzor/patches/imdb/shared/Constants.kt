/*
 * Ported from JoFSlash/morphe-patches (https://github.com/JoFSlash/morphe-patches),
 * GPLv3, and re-resolved for IMDb 9.3.8.109380300.
 */

package dev.hyzor.patches.imdb.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

object Constants {
    const val PACKAGE_NAME = "com.imdb.mobile"

    /**
     * SHA-1 of IMDb's original signing certificate (APKMirror "a773", matching APKPure).
     * GmsCore support spoofs it to MicroG-RE so Google sign-in sees IMDb's real signature.
     */
    const val SIGNATURE = "a773ecf7e3304a9482d4c3df40b12a49b7b2a002"

    /** Package prefix of MicroG-RE, the GmsCore build Morphe and ReVanced use. */
    const val VENDOR = "app.revanced"

    /** The MicroG-RE package Google sign-in and push notifications are routed through. */
    const val GMS_CORE_PACKAGE = "$VENDOR.android.gms"

    /** The Java extension folded into the patched app by [EXTENSION_FILE]. */
    const val EXTENSION_FILE = "extensions/imdb.mpe"

    /** `GmsCoreCheck.check(Context)V`: warns once when MicroG-RE is missing. */
    const val GMS_CORE_CHECK = "Ldev/hyzor/extension/imdb/GmsCoreCheck;"

    /**
     * The tested artifact is the APKMirror APK for 9.3.8.109380300 (minSdk 30, arm64-v8a
     * and armeabi-v7a, nodpi). IMDb ships a single APK, not a split bundle.
     */
    val IMDB = Compatibility(
        name = "IMDb",
        packageName = PACKAGE_NAME,
        apkFileType = ApkFileType.APK,
        appIconColor = 0xF5C518,

        targets = listOf(
            // IMDb declares minSdkVersion 30 (Android 11); Morphe needs the target to match.
            AppTarget(version = "9.3.8.109380300", versionCode = 109380300, minSdk = 30),
        ),
    )
}
