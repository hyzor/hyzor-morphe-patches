/*
 * Original patch for this bundle, 2026.
 *
 * The Firebase/Google Analytics manifest flags and the "disable the initialising providers"
 * approach are adapted from the FolderSync, NYT Games and Trakt "Disable tracking" patches in
 * this repository, whose manifest helpers come from BholeyKaBhakt/android-patches-xtra and
 * springfurst/morphe-patches (both GPLv3).
 */

package dev.hyzor.patches.snorelab.tracking

import app.morphe.patcher.Fingerprint

/**
 * AppsFlyer's SDK implementation: the only class extending `AppsFlyerLib`.
 *
 * The implementation class is R8-renamed on every release (`AFa1tSDK` in 2.34.0.8791), so all
 * AppsFlyer fingerprints anchor on the abstract SDK base class instead of the name.
 */
private const val APPSFLYER_SDK = "Lcom/appsflyer/AppsFlyerLib;"

/**
 * `init(String, AppsFlyerConversionListener, Context)` (the listener type lives in
 * `com.appsflyer.share`, the Kotlin typealias resolves to it in DEX) — the SDK entry point, called from
 * `GoogleSnoreLabApp.onCreate`. It starts the SDK, registers the activity lifecycle collector
 * and (on a first launch) posts the session/install event, so it has to be the hook that stops
 * the SDK from ever starting.
 */
object AppsFlyerInitFingerprint : Fingerprint(
    superclass = APPSFLYER_SDK,
    name = "init",
    parameters = listOf(
        "Ljava/lang/String;",
        "Lcom/appsflyer/share/AppsFlyerConversionListener;",
        "Landroid/content/Context;",
    ),
)

/**
 * `start()` and `start(AppsFlyerRequestListener)` — the session start that sends the
 * install/open attribution event. 2.34.0.8791 does not call either explicitly, but the SDK
 * starts a session itself once initialised, so both overloads are neutralised.
 */
object AppsFlyerStartFingerprint : Fingerprint(
    superclass = APPSFLYER_SDK,
    name = "start",
    parameters = emptyList(),
)

object AppsFlyerStartWithListenerFingerprint : Fingerprint(
    superclass = APPSFLYER_SDK,
    name = "start",
    parameters = listOf("Lcom/appsflyer/share/attribution/AppsFlyerRequestListener;"),
)

/**
 * `logEvent(Context, String, Map[, AppsFlyerRequestListener])` — the app's own event sink
 * (`nid.c`) forwards every analytics event to AppsFlyer through these two overloads.
 */
object AppsFlyerLogEventFingerprint : Fingerprint(
    superclass = APPSFLYER_SDK,
    name = "logEvent",
    parameters = listOf(
        "Landroid/content/Context;",
        "Ljava/lang/String;",
        "Ljava/util/Map;",
    ),
)

object AppsFlyerLogEventListenerFingerprint : Fingerprint(
    superclass = APPSFLYER_SDK,
    name = "logEvent",
    parameters = listOf(
        "Landroid/content/Context;",
        "Ljava/lang/String;",
        "Ljava/util/Map;",
        "Lcom/appsflyer/share/attribution/AppsFlyerRequestListener;",
    ),
)

/**
 * `getAppsFlyerUID(Context)` — the AppsFlyer ID that `eq2` reads and the app forwards to its
 * own analytics. With the SDK never initialised there is no real ID to return.
 */
object AppsFlyerUidFingerprint : Fingerprint(
    superclass = APPSFLYER_SDK,
    name = "getAppsFlyerUID",
    parameters = listOf("Landroid/content/Context;"),
)

/**
 * Customer.io's `DataPipelinesModuleConfig` constructor.
 *
 * Customer.io is the app's push/in-app-messaging provider *and* its analytics pipeline (the
 * bundled Segment client). The SDK has no single "analytics off" switch, but this config holds
 * the three collection toggles and the push module reads its own config separately, so
 * clearing them here stops the data pipeline while push and in-app messages keep working.
 *
 * The class is located through its `toString()` literal, which lists the field names and is
 * unique in the APK; `toString` cannot be renamed. Parameters are
 * `(apiKey, host, flushAt, flushInterval, flushPolicies, autoAddCustomerIODestination,
 * trackApplicationLifecycleEvents, autoTrackDeviceAttributes, screenViewUse)`.
 */
object CustomerIoDataPipelinesConfigFingerprint : Fingerprint(
    classFingerprint = Fingerprint(
        name = "toString",
        strings = listOf("DataPipelinesModuleConfig(cdpApiKey='[Redacted]', flushAt="),
    ),
    name = "<init>",
    parameters = listOf("L", "L", "I", "I", "Ljava/util/List;", "Z", "Z", "Z", "L"),
)
