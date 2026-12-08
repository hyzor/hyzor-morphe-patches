/*
 * Copyright 2026 hxreborn
 * https://github.com/hxreborn/morphe-patches
 *
 * Ported from the 1Weather patches in hxreborn/morphe-patches (GPL-3.0-only),
 * re-resolved for 13.2.0.
 */

package dev.hyzor.patches.oneweather.tracking

import app.morphe.patcher.patch.patch
import dev.hyzor.patches.oneweather.shared.Constants.ONE_WEATHER
import dev.hyzor.patches.util.returnEarlyVoid

@Suppress("unused")
val disableTrackingPatch = patch(
    name = "Disable tracking",
    description = "Stops installs, sessions and in-app events from reaching AppsFlyer.",
) {
    compatibleWith(ONE_WEATHER)

    execute {
        AppsFlyerStartFingerprint.method.returnEarlyVoid()
    }
}
