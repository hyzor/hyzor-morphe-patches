# Release workflow: local changes from upstream

Our release CI comes from the [Morphe patches template](https://github.com/MorpheApp/morphe-patches-template).
The upstream workflow is a good default for a blank template repo, but this repository has
local recovery requirements and a history of release incidents, so `.github/workflows/release.yml`
and `.releaserc` intentionally diverge. This page is the merge map for syncing upstream tooling
without losing those local fixes.

Fetched upstream state: `release.yml` is 95 lines and `open_pull_request.yml` is unchanged
from ours. Our `release.yml` is 267 lines. Most of that difference predates the scope check:
it is the repair lane and patches-bundle hardening described below.

## Local deltas and why

| Area | Upstream template | Local | Why |
|---|---|---|---|
| Repair lane | None | `workflow_dispatch` inputs `attest_tag`/`branch`, `release` job skipped when `attest_tag` is set, and a `repair` job that downloads the existing release asset, attests it if needed, and publishes `patches-bundle.json` | The 2026-12-06 post-publication push failures left releases with missing attestations or bundle metadata; see [release incidents](archive/release-incidents.md). Repair cannot recreate a missing release/asset — that is the failed-before-publishing case, which is fixed by rerunning the failed job. |
| Bundle metadata | `.releaserc` success command commits and pushes `patches-bundle.json` directly | `publish_bundle_json.sh` + `git_push_retry.sh`, plus the workflow's `Verify patches-bundle.json` step | Retries the push, treats a landed ref as success, and keeps a metadata push failure from aborting semantic-release before attestation. The workflow step makes a genuinely missing bundle file red afterwards. |
| Bundle signing | Passes `MORPHE_SIGNING_KEY` to semantic-release; `.releaserc` has `publicKeyPath: morphe-signing.pub` | No signing key env; no `publicKeyPath`; empty `signatureUrlTemplate` | This repo has no Morphe signing secret configured; the bundle is unsigned. Do not copy upstream's signing lines unless a key is set up. |
| Attestation name | `Morphe Patches …` | `Hyzor Patches …` | Repository-specific artifact name. |
| Scope check + Gradle cache | Every push runs semantic-release and (unless it publishes) `Verify project compiles`; no Gradle cache | `Detect scope` step in the release job: docs-only pushes (`*.md`, `docs/**`) skip Gradle; `main`/`dev` pushes touching patch-relevant paths (`patches/**`, `extensions/**`, `gradle/**`, `buildSrc/**`, root `build.gradle.kts`/`settings.gradle.kts`/`gradle.properties`) run semantic-release; all other pushes run only `Verify project compiles`. `setup-java` caches Gradle. | Upstream's `semantic-release` runs `gradle-semantic-release-plugin`'s `verifyConditions` before analysing commits, so docs, `tools/` and feature-branch pushes were resolving Maven dependencies (and hit Maven Central 429s) for no release. The cache and scope gate keep the optimization without adding separate jobs or concurrency machinery. |
| Backmerge | Fast-forward or merge `main` into `dev` on every main push | Same job, with `!inputs.attest_tag` in the guard | Repair dispatches must not backmerge. The backmerge job itself came from upstream commit `9518741`. |

`open_pull_request.yml` matches upstream and needs no local mapping.

## Syncing upstream

1. Fetch the upstream `release.yml` and diff it against ours; do the same for `.releaserc`
   and `.github/workflows/open_pull_request.yml`.
2. Take upstream-managed changes (action versions, Java/Node versions, semantic-release
   action, shared job steps) while preserving the local deltas in the table above:
   - `Detect scope`, the step `if:` guards, and `cache: 'gradle'`
   - `Verify patches-bundle.json` and the `repair` job + its workflow inputs/guard
   - `!inputs.attest_tag` in the backmerge guard
   - the `Hyzor Patches` attestation name
   - `publish_bundle_json.sh` / `git_push_retry.sh` in `.releaserc`
3. Do not copy upstream's `MORPHE_SIGNING_KEY` / `publicKeyPath` lines unless this repo's
   signing secret and published key are actually configured.
4. Validate before committing:

   ```bash
   go run github.com/rhysd/actionlint/cmd/actionlint@latest .github/workflows/release.yml
   bash -n .github/scripts/git_push_retry.sh .github/scripts/publish_bundle_json.sh
   ```

5. Update this page if a delta is added, dropped, or adopted from upstream.

The release workflow is hand-maintained; the other shared files (`AGENTS.md` fragments,
`.coderabbit.yaml`, `.editorconfig`, `.gitattributes`) are rendered from DevNotes with
`python3 "$DEVNOTES_HOME/_shared/sync.py"` and checked with `--check`.
