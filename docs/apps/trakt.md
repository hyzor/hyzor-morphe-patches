# Trakt

Package `tv.trakt.trakt`, supported target `3.31.0` (versionCode `456`, APKM bundle, minSdk 32 /
Android 12L).
Source: [`patches/src/main/kotlin/dev/hyzor/patches/trakt/`](../../patches/src/main/kotlin/dev/hyzor/patches/trakt/).

| Patch | Default | What it does |
|---|---|---|
| Fix sign-in | on | Signs in through a regular browser tab so the OAuth callback can return to a re-signed build. If the browser offers to open Trakt, choose it. |
| Unlock VIP | on | Reports the signed-in account as VIP to the app's own checks, unlocking the local VIP gates (the recap screens, the VIP badge and the other surfaces gated on that flag). Client side only: limits and perks the Trakt API enforces server-side still follow the real account tier. |

## How the app decides you have VIP

VIP is one boolean on the Kotlinx-serialized account model
`tv.trakt.trakt.common.model.User`. The class name survives R8 because it is `@Serializable`;
the field letters do not. `User.toString()` still spells the field order out, and in 3.31.0 it is
the 3.26.1 layout with one model appended:

```text
a=Ids  b..f=Strings  g=isPrivate  h=isVip  i=isVipEp  j=isVipOg  k=isDirector
l=Images  m=Streamings  n=Settings  o=veteran(VipVeteran)
```

`o` is new in 3.31.0: the Pro/Veteran/Elite/Legend badge model with its `since`/`expires`
instants. It is display state, not a gate, so the patch leaves it alone exactly like
`isVipEp`, `isVipOg` and `isDirector`. It does move the constructors' argument lists (see
[Port notes](#port-notes)), not the field the patch rewrites.

`h` is read at 19 `iget-boolean` sites across 16 methods in 3.31.0 — the VIP upsell and badge
code (`User.d()` is `isVip || isVipEp || isVipOg`), the recap screen and the other UI surfaces
that consult the flag. `isVipEp`, `isVipOg` and `isDirector` are badge/staff flags rather than
feature gates, so the patch deliberately leaves them alone.

Two constructors write `h`:

| Constructor | Shape | Used by |
|---|---|---|
| primary | `(Ids, String×5, Z×5, Images, Streamings, Settings, VipVeteran)V` | `User.Companion.a(am6)`, which maps the API model to `User` |
| Kotlinx-serialization synthetic | `(I, Ids, String×5, Z×5, Images, Streamings, Settings, VipVeteran)V` | `User$$serializer`, when a `User` is decoded from JSON (cached sessions, list responses) |

Both are patched: the patch finds the `iput-boolean` into `User.h` in each constructor and
inserts `const/16 <value register>, 0x1` immediately before it. The value register is read from
the instruction, so the injection stays correct even if R8 renumbers the arguments.

## Sign-in on a re-signed build

Trakt signs in through AndroidX **AuthTab** with the HTTPS redirect
`https://app.trakt.tv/callback/app/trakt`. Chrome completes an AuthTab hand-off only after
Digital Asset Links verification against `app.trakt.tv`, which lists Trakt's certificate
`2A:FF:40:C6:A3:68:82:31:0C:6B:D1:B3:9F:F1:0D:A0:4A:DD:FB:D2:D1:00:1B:8C:29:3C:9B:CF:5C:40:F5:8B`.
Morphe re-signs the APK with its own key
(`36:C2:13:D4:EB:9E:30:8B:1E:09:19:5F:F2:3C:34:5A:2B:C8:45:7A:86:0A:74:C8:85:05:F6:D1:22:30:9C:8B`),
so verification fails (`Statement failure matching fingerprint`) and Chrome never delivers the
code. The app then falls back to the retired `trakt://auth` redirect, which `auth.trakt.tv`
answers with "This version of the Trakt app can no longer sign in". The official Play build of
the same 3.28.0 signs in normally, which isolates the cause to the signature.

The app has a second, AuthTab-free path: a regular Custom Tab using the *same* HTTPS redirect.
`MainActivity.x(Uri)` accepts that callback and starts the token exchange. `Fix sign-in` routes
the flow there with two hooks:

1. it forces the `mobile_https_auth_callback_enabled_2` Remote Config read to `true`, so the app
   builds the HTTPS redirect even when Firebase Remote Config cannot be fetched;
2. it makes `nak.e(MainActivity, String)` answer `false`, so the auth coroutine (`pa9.v`) takes
   its regular Custom Tab branch instead of AuthTab.

Chrome then treats the callback as an app link. If Trakt is already the approved handler for
`app.trakt.tv`, the app opens directly; otherwise the system shows an **"Open in Trakt"**
prompt (or a chooser) and the link must be opened once by hand. The HTTPS filter is part of the
stock manifest, so no manifest change is needed, and nothing about the Trakt account or the
server changes.

## Port notes

This is a port of the Trakt "Unlock VIP" patch in
[ineednotitle/Proteus-Patches](https://github.com/ineednotitle/Proteus-Patches), written against
3.26.1 (versionCode `449`). The model did not move for the first two builds:

| Role | 3.26.1 (upstream) | 3.28.0 | 3.31.0 |
|---|---|---|---|
| VIP flag | `User.h` | same field, same position in `User.toString()` | same field, same position |
| primary constructor | 14 args, `isVip` = `p8` | same signature; `isVip` still `p8` | 15 args (trailing `VipVeteran`); `isVip` still `p8` |
| serializer constructor | delegated to the primary constructor | stores the fields itself; `isVip` = `p9`, so it is patched separately | 16 args; stores the fields itself; `isVip` = `p9` |
| distributable | APK | APKM (base + ABI/locale/density splits; versionCode `452`) | APKM (universal base + 4 ABI, 6 dpi, 24 locale splits; versionCode `456`; minSdk `32`) |

The second constructor is the one real difference in the VIP hook. Upstream's comment says the
synthetic "default-args bridge" delegates to the primary constructor; that is no longer true in
the 3.28.0 R8 output. Patching only the primary constructor would have upgraded users built by
`User.Companion.a` while leaving users decoded by `User$$serializer` on the real account tier.
The port hooks both stores.

`Fix sign-in` is new here and has no upstream counterpart: 3.26.1 still used the `trakt://auth`
redirect that `auth.trakt.tv` accepted, so re-signed builds could sign in without it.

### 3.28.0 → 3.31.0

Every obfuscated anchor moved; the shapes did not.

| Role | 3.28.0 | 3.31.0 | Anchor that survives |
|---|---|---|---|
| VIP store | `User.h` | `User.h` | field position in `User.toString()` (`h` follows `g`, `isPrivate`) |
| auth coroutine | `jr8.v(Object)` | `pa9.v(Object)` | `mobile_https_auth_callback_enabled_2` + `Object` return |
| Remote Config getter | `cp4.b(String)Z` | `tt4.a(String)Z` | call shape `(String)Z` inside the coroutine |
| AuthTab capability check | `s2j.b(MainActivity, String)Z` | `nak.e(MainActivity, String)Z` | `androidx.browser.auth.category.AuthTab` query + `(MainActivity, String)Z` |
| OAuth callback | `MainActivity.w(Uri)` | `MainActivity.x(Uri)` | manifest app-link filter `https://app.trakt.tv/callback/app/trakt` |

The constructors also grew a trailing `Ltv/trakt/trakt/common/model/VipVeteran;` parameter, so
both fingerprint parameter lists (and `REQUIRED_PARAMS` in `tools/verify_fingerprints.py`) carry
that argument. `VipVeteran` is the new Pro/Veteran/Elite/Legend badge model; it is display state,
and nothing gates a feature on it. The store the patch rewrites did not move, so the patch code
itself is unchanged — `forceVipStore` still reads the value register out of the `iput-boolean`
and injects `const/16 <reg>, 0x1` in front of it.

The AuthTab capability check now also carries the `androidx.browser.auth.category.AuthTab`
literal as a second anchor. The literal is the filter `nak.e` queries, so a future build that
moves the check to a different method fails the fingerprint instead of silently patching a
same-named method that no longer decides the flow.

`nak.e` is called twice in the coroutine: once as the real AuthTab decision (0x0337 in 3.31.0)
and once later with the result discarded. Forcing the method to `false` covers both.

The tested artifact is the APKMirror bundle for 3.31.0
(`tv.trakt.trakt_3.31.0-456_4arch_6dpi_24lang_…_apkmirror.com.apkm`, universal base with
arm64-v8a/armeabi-v7a/x86/x86_64 splits). Trakt is distributed as a bundle, so the compatibility
target is `APKM`; there is no plain-APK target.

## Verification

- `python3 tools/verify_fingerprints.py <apkm>` — both `User.<init>` argument lists (with the
  trailing `VipVeteran`), `nak.e(MainActivity, String)`, and the
  `mobile_https_auth_callback_enabled_2` / `androidx.browser.auth.category.AuthTab` literals
  all resolve in the 3.31.0 stock APK (`all required fingerprints resolved`).
- `dexdump` on the stock `classes2.dex` — the public constructor stores `v8` into `User.h`, the
  synthetic constructor stores `v11` into it; no other instruction writes `User.h`.
- The 19 `iget-boolean User.h` sites were enumerated with `dexdump` before writing the
  fingerprint.
- Morphe 2.5.0 apply `--validate` with both patches — 3 of 21,340 classes change (`User`,
  `pa9`, `nak`). The patched `classes3.dex` contains `const/16 v11, #int 1` before the
  serializer constructor's `User.h` store, `const/16 v8, #int 1` before the primary
  constructor's, `const/16 v1, #int 1` between `tt4.a(String)`'s `move-result` and the
  `if-eqz` that picks the HTTPS redirect, and `nak.e` starts with
  `const/4 v0, #int 0; return v0`. The output carries the project signer
  `07:C1:5A:63:21:FD:80:…:C2:1A`.
- ART runtime check — a small verifier DEX was run with `app_process` against the app's DEX on
  an Android 16 emulator, constructing `User` with `isVip = false` through both constructors:

  ```text
  stock:    primary isVip=false   serializer isVip=false
  patched:  primary isVip=true    serializer isVip=true
  ```

  (Recorded against 3.28.0. 3.31.0 was verified from the emitted DEX, not re-run through
  `app_process`; the injected instructions are identical.)

### 3.31.0 device check

Physical **Pixel 9** (`tokay`), Android 17 / API 37, arm64-v8a, 2026-12-01, signed in with a
**free** account (confirmed by the user — the badge therefore proves the patch, not a real
membership):

- the fixed flow completed end-to-end: email sign-in in a regular Chrome **Custom Tab** at
  `auth.trakt.tv`, which only happens when the app builds the HTTPS redirect and takes the
  non-AuthTab branch. The callback arrived as an app link and the system showed the
  **"Open in Trakt"** prompt; choosing Trakt returned to `MainActivity` and the token exchange
  succeeded. That prompt is the expected outcome on a re-signed build, because
  `autoVerify`'s Digital Asset Links check still fails against Trakt's certificate;
- the profile shows the **VIP** badge on the avatar and next to the username;
- Discover → Filters opens the VIP-only advanced panel (Genre, Availability, Decade, Runtime,
  Certification, Region, Status, Trakt-rating range, Hide Watched/Watchlisted);
- a cold start (`am force-stop` + relaunch) restored the session, with no fatal exception in
  `logcat`.

The earlier 3.28.0 device check was made on the Android 16 x86_64 emulator, where
`app.trakt.tv` had been approved for the app with
`pm set-app-links --package tv.trakt.trakt 2 app.trakt.tv` first, so there Chrome opened the
callback directly. This 3.31.0 run deliberately used the unapproved default state to exercise
the prompt path a real install sees.

Not exercised: the AuthTab failure itself (bypassed, not reproduced), a real VIP account
upgrade/downgrade transition, and any server-enforced VIP-only call.

### Limits

- The patch only changes the client's `User.isVip`. Server-enforced limits (personal-list count,
  collection size, API-side VIP checks) still apply, even when the local UI looks unlocked.
- A server-enforced VIP-only endpoint (for example adding more lists than the free tier allows)
  was not exercised; the device check covers the local UI gates.
