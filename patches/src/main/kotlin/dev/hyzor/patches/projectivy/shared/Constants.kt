package dev.hyzor.patches.projectivy.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor

object Constants {
    // Projectivy publishes the launcher two ways: a universal APK on the GitHub releases
    // (spocky/miproja1) and an APKM bundle on APKMirror. 4.73 was supported as both, which
    // needed two `Compatibility` declarations because `ApkFileType` is part of compatibility.
    //
    // 4.74 has only been inspected as the GitHub universal APK
    // (ProjectivyLauncher-4.74-c101-xda-release.apk, versionCode 101, minSdk 23, all four
    // ABIs), so this bundle declares that build only. Declaring the APKM as well without the
    // artifact would advertise a target whose fingerprints have not been verified; add an
    // APKM `Compatibility` back when a 4.74 bundle is available to resolve them against.
    private val TARGET_4_74 = AppTarget(version = "4.74", versionCode = 101)

    val PROJECTIVY = Compatibility(
        name = "Projectivy Launcher",
        packageName = "com.spocky.projengmenu",
        apkFileType = ApkFileType.APK,
        formFactor = FormFactor.TV,
        appIconColor = 0xF08029,
        targets = listOf(TARGET_4_74),
    )
}
