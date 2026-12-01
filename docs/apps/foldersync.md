# FolderSync

Package `dk.tacit.android.foldersync.lite`, supported target `4.17.0` (APKM, versionCode
`2020100219`, minSdk 29).
Source: [`patches/src/main/kotlin/dev/hyzor/patches/foldersync/`](../../patches/src/main/kotlin/dev/hyzor/patches/foldersync/).

| Patch | Default | What it does |
|---|---|---|
| Unlock Premium | on | Reports the lite build as the paid version and turns off its ads, unlocking the premium UI plus the webhook and automation options. The account and folder-pair limits were already unlimited in the lite build. |

## Port notes

This is a port of [arandomhooman/hoomans-morphe-patches](https://github.com/arandomhooman/hoomans-morphe-patches)'
4.9.3 / 4.12.0 patch. The 4.14.0 build kept the shape the patch depends on. Note the split
package: the two edited classes (`VersionFeaturesConfig`, `AppPreferenceManager`) are in
`dk.tacit.foldersync.services`, while the consumer that rebuilds the config,
`AppLiteVersionFeatures`, is in the Android subpackage
`dk.tacit.android.foldersync.services`.

4.17.0 changed three things the patch depends on:

- `VersionFeaturesConfig` lost its `maxAccounts` / `maxFolderPairs` `int` fields (the lite
  build's unlimited caps are now hard-coded `Int.MAX_VALUE` values in the list view models
  and the class's `hashCode`/`toString`) and gained two premium booleans. The constructor is
  now `(VersionIdentifier;ZZZ)V` and stores `b = isPaidVersion`, `c = webhooksAllowed`, and
  `d = automationAllowed`.
- `AppPreferenceManager.getPremiumVersionPurchased()Z` was obfuscated to `p()Z`. The real
  fingerprint therefore omits the method name and anchors on the class, the no-arg `Z`
  signature and the `"premium_version"` key. `tools/verify_fingerprints.py` pins `p` by exact
  name only as a fast pre-check; a future obfuscation change will show up there first.
- Both config construction sites are still in `AppLiteVersionFeatures`: the seed passes the
  preference getter three times, and the `PreferenceState` collector passes its premium
  boolean (`h` in this build) three times.

`Compatibility` now declares `minSdk = 29`. Morphe 2.5.0 prints an `ERROR` (without failing
the apply) when an `AppTarget` omits it and the APK declares a higher minimum.

The tested artifact is the APKMirror APKM (`base.apk` plus `arm64-v8a`, `480` and `640` dpi
splits, versionCode `2020100219`). Morphe merges the four modules into one APK, patches that,
and writes a single signed APK.

## How the app decides you are premium

FolderSync keeps the decision on the device in one data class,
`dk.tacit.foldersync.services.VersionFeaturesConfig`:

```text
a: VersionIdentifier   build flavour (GOOGLE_PLAY_FREE in this APK)
b: boolean             isPaidVersion     <- the main premium gate
c: boolean             webhooksAllowed   <- folder-pair webhooks
d: boolean             automationAllowed <- the Automation screen
```

`maxAccounts`, `maxFolderPairs` and `updateAnnouncement` appear in the class's `toString`
with literal values (`Int.MAX_VALUE`, `Int.MAX_VALUE`, `null`); they are not fields any more,
so there is nothing to unlock for the lite build's account/pair limits.

Field `b` is read by the dashboard, the account and folder-pair lists, both folder-pair
detail screens, `AppViewModel`, `AutomationViewModel` and the Settings screen's version row
(`LicenseKeyManagerKt`). The **About sheet header is the exception**: `AboutViewModel` builds
its app name from `AppPreferenceManager.p()` directly, not from the config, so it is the
preference hook's visible surface. Field `c` gates the folder-pair webhook option in the
v1/v2 `FolderPairDetailsViewModel`s; field `d` gates automation in `AutomationManagerImpl`
and `AutomationViewModel`. The ad manager also does not use the config: `AdManagerAdMob.c/e`
check `AppPreferenceManager.p()` directly. `MainViewModel$checkBillingState$1` reads
`config.b` only to decide whether to enqueue a `LoadInterstitial` event, so both hooks matter
for ads.

The live part is what makes a single preference hook insufficient. `AppLiteVersionFeatures`
seeds a `MutableStateFlow` with a config built from three `p()` calls, then collects
`AppPreferenceManager`'s `PreferenceState` flow and rebuilds the config with
`new VersionFeaturesConfig(old.a, h, h, h)`. The Play Billing coroutine reports a non-owner
as `setPremiumVersionPurchased(false)`, which pushes a fresh `PreferenceState` and rebuilds
the config with every flag false. Forcing only the preference getter would therefore be
undone a moment after startup.

The patch forces the constructor's boolean arguments (`p2`, `p3`, `p4`) instead, so every
config the app builds — the seed and each rebuild — has all three flags `true`. It also
forces the preference getter to `true` for the direct readers. Only the client-side decision
changes; anything FolderSync's backend verifies is untouched.

## What the patch changes

| Patch | Class | Method | Change |
|---|---|---|---|
| Unlock Premium | `VersionFeaturesConfig` | `<init>(VersionIdentifier;ZZZ)V` | prepend `const/4 p2, 0x1`, `const/4 p3, 0x1`, `const/4 p4, 0x1` |
| Unlock Premium | `AppPreferenceManager` | `p()Z` | prepend `const/4 v0, 0x1` / `return v0` |

The constructor fingerprint pins all three `iput-boolean` stores (`b`, `c`, `d`), so a field
reshuffle fails the patch instead of forcing the wrong boolean. The getter injection is
verifier-safe: `v0` is an existing local (`.locals 2`), and the original `SharedPreferences`
body is left behind as dead code after the injected `return`.

## Known issues and limits

- The patch is client-side only. A server-side entitlement check would still win; none is
  known to exist for these flags.
- The Play Billing client does not work on an emulator without Play (`BillingClient: In-app
  billing API version 3 is not supported on this device`). `AppLiteVersionFeatures` then takes
  its no-billing fallback and writes the current `p()` value back into the preference, which
  is exactly the path the constructor hook has to survive. A Pixel 9 on Android 17 with the
  Play Store reports the same error from the stock `BillingClient`, so the purchase callback is
  not reachable on current devices and the constructor-only check is the closest available
  substitute.
- Forcing `c` and `d` is correct for this build: the lite app constructs both from the same
  premium preference, so a paid install would also pass `true` for them.
- `p()` is obfuscated. The fingerprint survives the rename by matching the key string, but
  the offline pre-check in `tools/verify_fingerprints.py` has to keep the `p` name updated.

## Verification

Static checks on 4.17.0 (`2020100219`), 2026-12-01:

- `tools/verify_fingerprints.py` resolves both anchors against the stock APKM.
- Bundle `patches-1.12.1.mpp` built with JDK 21; Morphe Desktop 2.5.0 applies it to the stock
  APKM with `--validate`: both fingerprints match exactly once and the patch changes 2 of
  24,934 classes.
- The patched DEX was disassembled with apktool. `VersionFeaturesConfig.<init>` begins with
  `const/4 p2, 0x1`, `const/4 p3, 0x1`, `const/4 p4, 0x1` before the three `iput-boolean`
  stores, and `AppPreferenceManager.p()` is `const/4 v0, 0x1; return v0`.
- Both patched classes were stripped from their original DEX: each now exists only in
  the new DEX Morphe wrote (`classes5.dex` in this run), so there is no duplicate class
  definition.
- The output is signed by the project key
  (`07c15a6321fd80eafe963933d590453d83ef28f64a7cb9cde65c421831ecc21a`) and still declares
  `dk.tacit.android.foldersync.lite` `4.17.0` (`2020100219`, minSdk 29, targetSdk 37).

Device runs on 2026-12-01.

**Android 16 x86_64 API 36 emulator** (`sdk_gphone64_x86_64`):

- Fresh install of the patched APK (the emulator's old 4.14.0 build was signed with a
  different key, so it was uninstalled first). Onboarding completed; no fatal exception.
- **About sheet** (gear): header reads `FolderSync (Premium)`, version `4.17.0`
  (`screenshots/12-settings.png`). This is the forced `AppPreferenceManager.p()` read.
- **Dashboard**: no ad, no upgrade or purchase text. The app pid's `logcat` contains no
  AdMob/ad-request lines, only `BillingClient: In-app billing API version 3 is not supported
  on this device`.
- **Automation tab**: licensed content with **Add Event**, no `PremiumVersionWidget`
  (`screenshots/13-automation.png`), so `automationAllowed` is true.
- **Webhooks**: created a local folder pair and opened **Webhooks → Add webhook**; the full
  editor (name, URL, POST/GET, trigger event, **Webhook parameters**) is available instead of
  a paywall (`screenshots/25-pair-webhooks.png`, `26-add-webhook.png`), so
  `webhooksAllowed` is true.
- The no-billing fallback writes the forced getter value back into the preference, so this
  run does not isolate the constructor hook; the constructor-only check below does.

**Pixel 9, Android 17 (API 37)**, stock FolderSync not installed:

- Installed the patched 4.17.0 APK fresh; onboarding and the UMP consent dialog completed.
- About sheet: `FolderSync (Premium)` / `4.17.0`; dashboard: no ad or upgrade banner.
- Automation tab: licensed with **Add Event**.
- **Real sync**: created a local two-way folder pair (`Download` ↔ `Documents`), pushed a
  `fs-test.txt` into `Download`, and tapped **Sync**. The file appeared in `Documents` and
  `MediaScannerConnection` logged the scan, so the patched app's actual sync path works.
- **Play Billing**: the device has the Play Store, but FolderSync's `BillingClient` still logs
  `In-app billing API version 3 is not supported on this device` on Android 17, so the real
  purchase callback that writes `premium_version = false` could not be exercised here either.

**Constructor-only check (physical device).** To exercise the state that callback would
produce, a temporary build with the preference hook removed was installed after clearing app
data (the default preference is `false`):

| Build (fresh data) | About sheet header | Automation tab |
|---|---|---|
| constructor hook only | `FolderSync` (preference really false) | licensed, **Add Event**, no upgrade widget |
| full patch reapplied over that data | `FolderSync (Premium)` | licensed |

The first row is the important one: `AboutViewModel` reads the preference directly and saw
`false`, while the Automation tab read `VersionFeaturesConfig.b = true` through the
constructor injection. The temporary source change was reverted and the final APK rebuilt;
its SHA-256 is still `d0a843605a5c814e8d70ad9a25c777fafd3d489c02a877941c26cd01a7d453be`.

Not exercised: the purchase screen (there is no purchase row in the premium state), more
than two accounts or folder pairs (the limits are hard-coded `Int.MAX_VALUE` in the list view
models), and a cloud-provider sync (the sync above is local storage only). A Play-enabled
purchase callback remains untested on both devices.
