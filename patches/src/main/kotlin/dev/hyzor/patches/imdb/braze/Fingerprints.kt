/*
 * Ported from JoFSlash/morphe-patches (https://github.com/JoFSlash/morphe-patches),
 * GPLv3, and re-resolved for IMDb 9.3.8.109380300.
 */

package dev.hyzor.patches.imdb.braze

import app.morphe.patcher.Fingerprint

private const val USER_PRIVACY = "Lcom/imdb/mobile/user/privacy/UserPrivacy;"

/**
 * `UserPrivacy.isBrazeAllowed()Z` — `BrazeCoordinator.applyBrazeEligibility()` starts Braze
 * when this is true, and otherwise runs the app's own `disableBraze()`: the SDK is turned off
 * and Braze is marked not eligible, so nothing waits for it.
 */
internal object BrazeAllowedFingerprint : Fingerprint(
    definingClass = USER_PRIVACY,
    name = "isBrazeAllowed",
    returnType = "Z",
    parameters = emptyList(),
)
