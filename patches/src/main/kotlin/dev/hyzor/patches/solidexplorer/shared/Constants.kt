package dev.hyzor.patches.solidexplorer.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

object Constants {
    /** The licence state enum. R8 keeps the class name in every build, but not its field names. */
    const val LICENSE_STATE = "Lpl/solidexplorer/licensing/LicenseState;"

    /** Solid Explorer's `Application` subclass, which owns the analytics switch. */
    const val SE_APP = "Lpl/solidexplorer/SEApp;"

    val SOLID_EXPLORER = Compatibility(
        name = "Solid Explorer",
        packageName = "pl.solidexplorer2",
        apkFileType = ApkFileType.APKM,
        appIconColor = 0x039BE5,

        // The latest stable and the newer beta. They need different Android versions.
        // Morphe picks the download link, so the notes say which file has the FTP Server and cloud modules.
        targets = listOf(
            AppTarget(
                version = "3.7.3b",
                versionCode = 307031,
                minSdk = 29,
                description = "APKMirror's file lacks FTP Server, pCloud, S3 and WebFS",
            ),
            AppTarget(
                version = "3.6.9",
                versionCode = 306091,
                minSdk = 23,
                description = "Use Uptodown's file to include FTP Server, pCloud, S3 and WebFS",
            ),
        ),
    )
}
