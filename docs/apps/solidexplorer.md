# Solid Explorer

Package `pl.solidexplorer2`, supported target `3.6.6` (versionCode `306061`, APKM).
Source: [`patches/src/main/kotlin/dev/hyzor/patches/solidexplorer/`](../../patches/src/main/kotlin/dev/hyzor/patches/solidexplorer/).

| Patch | Default | What it does |
|---|---|---|
| Enable Pro | on | Reports the free licence as Pro and makes the à-la-carte colour schemes owned, so the Pro features unlock and the ads are gone. |
| Disable telemetry | on | Forces the app's analytics switch off and pins the Firebase/Google Analytics collection flags in the manifest. |

## Port notes

"Enable Pro" is a port of the Solid Explorer 3.6.1 patch in
[hoo-dles/morphe-patches](https://github.com/hoo-dles/morphe-patches). The licence-state
condition, the à-la-carte product hook and "Disable telemetry" are adapted from
[BholeyKaBhakt/android-patches-xtra](https://github.com/BholeyKaBhakt/android-patches-xtra),
both GPLv3.

The licensing code did not change between 3.6.1 and 3.6.6: `LicenseDetails`, `LicenseState` and
`adsEnabled()` are the same classes with the same shapes, and all four anchors resolve unchanged
in 3.6.5 and 3.6.6. The tested artifact is the APKMirror 3.6.6 APKM (`base.apk` plus
`arm64-v8a`, `armeabi-v7a`, `x86` and `x86_64` splits, versionCode `306061`); 3.6.5 stays in
`.tmp/` as the rollback build. All of the patched code is in `base.apk`; the splits only carry native libraries and
are merged through unchanged.

## How the app decides you are Pro

Solid Explorer keeps the licence decision in one immutable record,
`pl.solidexplorer.licensing.LicenseDetails`:

```text
a: LicenseState   UNKNOWN / CHECKING / TRIAL / UNLICENSED / LEGACY_PREMIUM /
                  SUBSCRIBER / PREMIUM_PRO / ERROR
b: String         productId
c: Long           trialStartDate
d: Long           trialEndDate
e: String         revokedReason
```

Everything else reads that record:

- `FeatureGate.isAccessGranted()` is
  `LicenseState.getPRO().contains(LicensingManager.currentLicenseDetails.state)`, and
  `getPRO()` is `{SUBSCRIBER, PREMIUM_PRO}`. The Pro gates — folder encryption, storage
  analyser, backup sync, icon sets — are all built on it.
- `LicenseDetails.isPro()` is the same predicate compiled as a switch over the enum.
- `adsEnabled()` is `state == UNLICENSED` and drives the ads.
- `isLicensed()`, `isStateResolved()`, `isTrialStarted()` and the paywall screens read the same
  field directly or through `getState()`.

`LicensingManager` publishes the record through a `MutableStateFlow`, seeded with
`LicenseState.UNKNOWN`. It is rebuilt from the backend response, from the on-disk
`LicenseCache` and from Play Billing reconciliation, and every one of those paths funnels
through the single `LicenseDetails.<init>`.

The individual colour schemes are **not** part of the record. They are à-la-carte Play Billing
products: `SELicenseManager.Product.isPurchased()` returns the billing-derived `mIsPurchased`
field (`PurchaseResult.b`, "this SKU is in the cached purchase list"), and `ColorSchemesAdapter`
/ `ColorSchemeChooser` apply the scheme when it is true and open the purchase flow when it is
not.

## Enable Pro

Two hooks, both at the licensing layer.

**1. The licence record.** At the end of `LicenseDetails.<init>`, if `isPro()` is false the
state is rewritten to `PREMIUM_PRO`:

```smali
invoke-virtual {p0}, LicenseDetails;->isPro()Z
move-result v0
if-nez v0, :keep
sget-object v0, LicenseState;->PREMIUM_PRO:LicenseState;
iput-object v0, p0, LicenseDetails;->a:LicenseState;
:keep
return-void
```

Why `isPro()` rather than `adsEnabled()`, which the upstream 3.6.1 hook used: `adsEnabled()` is
only true for `UNLICENSED`, so a record in `TRIAL`, `ERROR`, `UNKNOWN` or `CHECKING` was left
locked. That matters on devices where the licence does not resolve — the app explicitly falls
back to `ERROR` ("State unresolved after initialize — falling back to ERROR", and
`LicenseManager` does the same when the billing client cannot be set up and the licence cache is
empty), and `isStateResolved()` reports those states as unresolved. `isPro()` is "not already
entitled", so it covers them, while `SUBSCRIBER` and `PREMIUM_PRO` are left alone and a real
subscriber keeps the subscriber UI instead of being relabelled.

Rewriting the field rather than the getters matters: `adsEnabled()` and `isPro()` compare the
field directly, so patching `getState()` alone would leave the ads on.

**2. The à-la-carte products.** `SELicenseManager.Product.isPurchased()` is forced to return
`true`, so tapping a colour scheme applies it instead of opening its purchase dialog. This is
independent of the licence record: without it, a "Pro" build still prompts to buy each scheme.

The `LicenseState` field of `LicenseDetails` has a single-letter name (`a` in 3.6.5) that R8 is
free to change, so the field is taken from the constructor's own `iput-object` rather than
hard-coded; the patch fails with an actionable message if there is not exactly one. The hook
also needs one free local register (it uses `v0`), so it checks the constructor's register
count before injecting — with no locals, `v0` would alias `p0` and the injected `move-result`
would corrupt `this`, which would only fail as a runtime `VerifyError`.

Only the state and the product ownership flag are forged. The product id, the trial dates and
the rest of the record are what the app received, and nothing server-side changes; a purchase or
a subscription the backend refuses is still refused.

## Disable telemetry

`SEApp.setAnalyticsEnabled(boolean)` is the app's single analytics/Crashlytics switch, called
from `SEApp.onCreate`, from its preference listener and from `OnboardingActivity`'s consent
screen. The patch overwrites the argument register at method entry:

```smali
const/4 p0, 0x0
```

That is deliberate rather than an early `return-void`: the original body then stores
`analyticsEnabled = false`, skips creating the analytics tracker and crash service, and tells
any instance that already exists to stop collecting. An early return would leave the field as
the caller set it.

A second, internal `resourcePatch` pins the Firebase and Google Analytics collection flags in
`AndroidManifest.xml`. The 3.6.5 manifest already ships
`firebase_analytics_collection_enabled=false` and `firebase_crashlytics_collection_enabled=false`
and the SDKs are initialised by Firebase's manifest registrars, so the runtime switch is the one
that matters; the patch adds the rest of the canonical "off" keys
(`firebase_analytics_collection_deactivated`, the performance and in-app-messaging flags and the
Google Analytics storage/ad-id flags) so a future build that starts reading them stays silent.

Firebase **Auth** is untouched: sign-in and the licence backend keep working, and the patch
only silences reporting.

## Verification

Static checks:

- `tools/verify_fingerprints.py` resolves all four anchors against the stock APKM:
  `LicenseDetails.<init>` (five-argument), `LicenseDetails.isPro()`, `Product.isPurchased()` and
  `SEApp.setAnalyticsEnabled(Z)`.
- Morphe Desktop 2.4.0 applies the bundle to the stock 3.6.6 APKM with `--validate --exclusive`:
  every fingerprint matches exactly once and only the three patched classes change (the record,
  the product and `SEApp`).
- The patched DEX was disassembled and the three injections checked: the `isPro()` guard in the
  constructor, `const/4 v0, 0x1; return v0` in `isPurchased()`, and `const/4 p0, 0x0` at the head
  of `setAnalyticsEnabled()`.
- The patched manifest was decoded with `aapt2 dump xmltree`: all twelve collection keys are
  present exactly once, with the "off" values (`_deactivated=true`, everything else `false`).

Device runs on an Android 16 x86_64 emulator (`sdk_gphone64_x86_64`, API 36). 3.6.5 was tested
first (fresh install, onboarded), and 3.6.6 was installed over it with the same signing key, so
the checks below were repeated with data intact:

| Check | Result |
|---|---|
| Drawer header | **Pro** badge next to the app name (3.6.5 and 3.6.6) |
| Settings → Icon set → **Paper** (a Pro set, 3.6.5) | applies (green check), no paywall |
| Cold start / file browsing | works on both, no `FATAL EXCEPTION` in logcat |
| Profile → Privacy options | the "Send usage statistics" switch is still shown (it is the preference), but the switch it drives is forced off |

Not exercised:

- **The Pro icon sets on 3.6.6.** 3.6.6 lists fewer icon sets than 3.6.5 and does not offer
  "Paper" in the list at all on this emulator, so the Pro-set check above is a 3.6.5 result; the
  3.6.6 evidence is the Pro badge (the same `isPro()` path) plus the disassembled hook. Whether
  3.6.6 hides those sets behind a billing query could not be established without working Play
  Billing.
- **The colour schemes.** `ColorSchemesAdapter` needs `SELicenseManager.queryProduct`, which
  needs Play Billing, and this emulator's Play Store rejects the app's billing client
  ("In-app billing API version 3 is not supported on this device"), so the list never renders —
  on the stock build as well. The hook is verified statically (above); the "Unable to restore
  purchase" snackbar that appears on that screen comes from the same billing failure and is
  present on stock too, not from this patch.
- **Analytics actually stopping.** The switch is forced and the SDK flags are pinned, but the
  emulator has no working Play services, so no upload could be observed either way.
- Folder encryption, backup sync and the paywall screens in general; the icon-set gate uses the
  same `FeatureGate`.
- A real purchase or `SUBSCRIBER` account — the subscriber branch is deliberately left alone.
