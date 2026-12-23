# Quality gates

CI runs on every pull request and on pushes to `dev` and `main`
(`.github/workflows/ci.yml`). CodeQL runs on the same triggers and weekly
(`.github/workflows/codeql.yml`). Release runs execute the same Gradle checks before
semantic-release can publish.

## What runs where

| Gate | Where | What it catches |
|---|---|---|
| `:patches:buildAndroid :patches:check` | `ci.yml` → `gradle`, `release.yml` | Compile errors, Kotlin warnings-as-errors, `checkAndroidApi`, unit tests, ktlint, detekt, bundle smoke test |
| `:extensions:<app>:check` | `ci.yml` → `gradle`, `release.yml` | Extension unit tests and Android Lint (`NewApi` at minSdk 23, errors fail the build) |
| Python unit tests | `ci.yml` → `python` | DEX/archive helpers, mirror parsers, `Constants.kt` ↔ handbook ↔ `verify_fingerprints.py` drift, extension descriptor drift, `mutableClassDefBy` inside `classDefForEach` |
| `generate_patches_readme.py --check` | `ci.yml` → `python` | Hand edits to the generated README/PATCHES.md sections |
| ruff, typos | `ci.yml` → `python` | Python lint/bugs and spelling in source/docs |
| shellcheck, actionlint | `ci.yml` → `python` | Shell script bugs and GitHub Actions workflow syntax/expressions |
| zizmor | `ci.yml` → `python` | Unpinned actions, credential persistence, over-broad workflow permissions |
| gitleaks | `ci.yml` → `python` | Committed secrets and tokens |
| dependency-review | `ci.yml` → `dependency-review` | New high/critical vulnerable or disallowed dependencies on PRs |
| dependency-submission | `ci.yml` → `dependency-submission` | Keeps the GitHub dependency graph/Dependabot alerts current on `dev`/`main` |
| semantic-release dry run | `ci.yml` → `release-dry-run` | Broken `.releaserc` / npm / release config before merge |
| CodeQL | `codeql.yml` | Java/Kotlin static analysis on PRs, pushes and a weekly schedule |

## Local checks

Run the same fast gates locally:

```bash
./tools/check.sh
```

It runs the Gradle checks, Python tests, generated-doc check, and runs ruff, typos,
shellcheck, actionlint and zizmor when they are installed. It picks JDK 21 when
`JAVA_HOME` is unset and `/usr/lib/jvm/java-21-openjdk` exists.

The checks that need a stock APK cannot run in CI (stock APKs are not committed). Use
`tools/apply_check.sh`:

```bash
./gradlew :patches:buildAndroid
source ~/Projects/hyzor/.signing/env
./tools/apply_check.sh .tmp/<app>/<version>/in/<stock-file>
```

It runs `tools/verify_fingerprints.py`, applies the newest bundle with `--validate`,
fails on `ERROR` lines in the log, and fails when the apply log's
`Changed N of M classes to mutable` exceeds the memory gate (`MAX_MUTABLE_CLASSES`,
default 250, or `MAX_MUTABLE_PERCENT`, default 2%).

## Baselines and thresholds

- `config/ktlint/baseline.xml` holds the existing ktlint formatting debt. New code is
  checked from scratch; fix new violations rather than regenerating the baseline.
  Regenerate only when intentionally accepting existing debt:
  `./gradlew :patches:ktlintGenerateBaseline`.
- `config/detekt/baseline.xml` holds the existing detekt findings (currently two
  `SwallowedException`s in the Stockfish engine code). Regenerate with
  `./gradlew :patches:detektBaseline`.
- The bundle smoke test (`verifyBundle`) asserts the manifest `Version` matches
  `gradle.properties`, `Patcher-Version` matches the `morphe-patcher` pin in
  `gradle/libs.versions.toml`, `classes.dex` and `META-INF/morphe/patch-classes` exist,
  and every `EXTENSION_FILE` in `Constants.kt` is present in the `.mpp` and no other
  `.mpe` is.
- `PatchConventionsTest` checks user-facing patches (those with a name): unique names
  per app, description starts uppercase and ends with a period, and `compatibleWith`
  is declared. Unnamed patches are internal dependencies and are skipped.

## Keeping the gates green

- New public patches must have a name, a description ending in a period, and
  `compatibleWith(...)`.
- Renaming an extension class or method requires updating every `Ldev/hyzor/extension/...;`
  descriptor and `->method(...)` reference; the descriptor test fails when one is left behind.
- A version bump must update `Constants.kt`, the app page in `docs/apps/`, and
  `TARGETS` in `tools/verify_fingerprints.py` together; the consistency test fails on
  drift.
- Do not add `mutableClassDefBy` inside a `classDefForEach` lambda; collect the class
  first and make only that class mutable.
