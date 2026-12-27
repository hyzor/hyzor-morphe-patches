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

        targets = listOf(
            AppTarget(version = "3.7.2b", versionCode = 307021, minSdk = 29),
        ),
    )
}
