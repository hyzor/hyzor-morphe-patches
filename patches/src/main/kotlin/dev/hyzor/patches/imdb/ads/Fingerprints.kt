/*
 * Ported from JoFSlash/morphe-patches (https://github.com/JoFSlash/morphe-patches),
 * GPLv3, and re-resolved for IMDb 9.3.8.109380300.
 */

package dev.hyzor.patches.imdb.ads

import app.morphe.patcher.Fingerprint

// IMDb keeps its own class and method names (com.imdb.*), so these anchors name them
// directly and fail the patch loudly if a future build renames one.
private const val AMAZON_AD_INITTER = "Lcom/imdb/advertising/AmazonAdInitter;"
private const val APS_COORDINATOR =
    "Lcom/imdb/advertising/amazonpublisherservice/AmazonPublisherServiceCoordinator;"
private const val CONSUMER_ADS_SERVICE =
    "Lcom/imdb/advertising/network/ConsumerIMDbAdsZukoDataService;"
private const val IMDB_ADS_DATA_SERVICE = "Lcom/imdb/advertising/network/IMDbAdsDataService;"

/**
 * `AmazonAdInitter.init()V` — the single ad-network init entry, called from
 * `ConsumerSpecificApplicationInitializer`. It starts Amazon Publisher Services
 * (`AdRegistration.getInstance`) and, through it, Google Mobile Ads (`MobileAds.initialize`).
 */
internal object AmazonAdInitterInitFingerprint : Fingerprint(
    definingClass = AMAZON_AD_INITTER,
    name = "init",
    returnType = "V",
    parameters = emptyList(),
)

/**
 * `AmazonPublisherServiceCoordinator.updateThirdPartyAdsEligibility(Boolean)V` —
 * the only writer of the `thirdPartyAdsEligible` field that gates the whole render path,
 * fed by the server's GraphQL `ThirdPartyAdsEligibilityQuery`. No-opping it pins the field
 * at its default `false`, so `getGoogleAdFlow` takes the app's own "ads not active" branch.
 */
internal object ThirdPartyAdsEligibilityFingerprint : Fingerprint(
    definingClass = APS_COORDINATOR,
    name = "updateThirdPartyAdsEligibility",
    returnType = "V",
    parameters = listOf("Ljava/lang/Boolean;"),
)

/**
 * `ConsumerIMDbAdsZukoDataService.displayAdsForApp(InlineAdLayout, String, String,
 * String, Identifier, List, String)Flow` — IMDb's own "Sponsored" banners come from the
 * GraphQL `DisplayAdsForApp` query. The IMDbPro service answers an empty flow, which every
 * page already handles as "no ads".
 */
internal object DisplayAdsForAppFingerprint : Fingerprint(
    definingClass = CONSUMER_ADS_SERVICE,
    name = "displayAdsForApp",
    returnType = "Lkotlinx/coroutines/flow/Flow;",
    parameters = listOf(
        "Lcom/imdb/advertising/InlineAdLayout;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Lcom/imdb/mobile/consts/Identifier;",
        "Ljava/util/List;",
        "Ljava/lang/String;",
    ),
)

/**
 * `IMDbAdsDataService.videoPlayback(String, AdParametersApp, Z, Z, Z)Flow` — the video ad
 * request before a trailer. Its third argument, the first boolean, is `showPreroll`.
 */
internal object VideoPlaybackFingerprint : Fingerprint(
    definingClass = IMDB_ADS_DATA_SERVICE,
    name = "videoPlayback",
    returnType = "Lkotlinx/coroutines/flow/Flow;",
    parameters = listOf(
        "Ljava/lang/String;",
        "Ltype/AdParametersApp;",
        "Z",
        "Z",
        "Z",
    ),
)
