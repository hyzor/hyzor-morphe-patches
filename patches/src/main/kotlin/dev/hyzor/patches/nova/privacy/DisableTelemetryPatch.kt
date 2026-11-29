/*
 * Copyright 2026 springfurst
 * https://github.com/springfurst/morphe-patches
 *
 * Ported from the Nova Launcher 8.9.7 privacy patches in springfurst/morphe-patches (GPLv3)
 * and re-resolved for 9.0.1.
 */

package dev.hyzor.patches.nova.privacy

import app.morphe.patcher.patch.bytecodePatch
import dev.hyzor.patches.nova.shared.Constants.NOVA_LAUNCHER
import dev.hyzor.patches.util.returnEarly
import dev.hyzor.patches.util.returnEarlyBoxedBoolean
import dev.hyzor.patches.util.returnEarlyNull
import dev.hyzor.patches.util.returnEarlyVoid

/**
 * Stops Nova's telemetry and ad-mediation traffic without touching the manifest, so it works on
 * its own or alongside [removeInternetPatch].
 *
 * Four hooks, in the order they matter:
 *
 * 1. **The consent gate** (`q0.d.h(Context)`) is forced to `false`. This is the single switch
 *    the app itself uses: it stops the Firebase Analytics/Crashlytics re-enable in
 *    `NovaApplication.onCreate`, makes `q0.d.j()` report "not consented" to Amplitude and
 *    Firebase, and short-circuits the session-replay/reporting paths. It does *not* rely on the
 *    network being blocked, which is why the two patches are independent.
 * 2. **Amplitude is never initialised** — the initialiser returns before it creates the
 *    instance, so no Session Replay plugin is loaded even if something else re-enables consent.
 * 3. **The Novalytics raw upload** returns `true` without a request. That value means "the
 *    batch was handled", which makes the worker delete the local file instead of retrying;
 *    returning `false` would schedule a WorkManager retry against a removed permission.
 * 4. **The ad-mediation fetch** returns `null`, so no ad-unit mapping is cached.
 *
 * The bundled Sentry SDK is left alone: the APK ships it but never calls `Sentry.init`.
 */
@Suppress("unused")
val disableTelemetryPatch = bytecodePatch(
    name = "Disable telemetry",
    description = "Stops Nova's telemetry and ad traffic at the source: the analytics consent " +
        "gate that re-enables Firebase Analytics and Crashlytics, Amplitude (including Session " +
        "Replay), the Novalytics raw-data upload, and the ad-mediation configuration fetch.",
    default = true,
) {
    compatibleWith(NOVA_LAUNCHER)

    execute {
        AnalyticsConsentFingerprint.method.returnEarly(false)

        AmplitudeInitFingerprint.method.returnEarlyVoid()

        NovalyticsRawUploadFingerprint.method.returnEarlyBoxedBoolean(true)

        MediationConfigFingerprint.method.returnEarlyNull()
    }
}
