/*
 * Copyright 2026 hxreborn
 * https://github.com/hxreborn/morphe-patches
 *
 * Ported from the 1Weather patches in hxreborn/morphe-patches (GPL-3.0-only),
 * re-resolved for 13.2.0.
 */

package dev.hyzor.patches.oneweather.tracking

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.AccessFlags
import dev.hyzor.patches.oneweather.shared.Constants.APPSFLYER_SDK
import dev.hyzor.patches.oneweather.shared.Constants.COMMON_PREF_MANAGER

/**
 * `AppsFlyerSdk.start(Context, CommonPrefManager, String, Z, AppsFlyerConversionListener,
 * FlavourManager)V` (13.2.0: the obfuscated `g`; the class is not obfuscated).
 *
 * The app's own wrapper method that initialises and starts the AppsFlyer SDK with the
 * conversion listener that fires the install/open attribution events. Making it a no-op
 * keeps every later `logEvent` call inert — AppsFlyer never registers a session to attach
 * them to.
 */
internal object AppsFlyerStartFingerprint : Fingerprint(
    definingClass = APPSFLYER_SDK,
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "V",
    parameters = listOf(
        "Landroid/content/Context;",
        COMMON_PREF_MANAGER,
        "Ljava/lang/String;",
        "Z",
        "Lcom/appsflyer/AppsFlyerConversionListener;",
        "Lcom/oneweather/flavour/FlavourManager;",
    ),
)
