# PR review with PR-Agent

This repository uses [PR-Agent](https://github.com/The-PR-Agent/pr-agent) with
[OpenRouter](https://openrouter.ai/) and `DeepSeek: DeepSeek V4.1 Flash 1214`
(`openrouter/deepseek/deepseek-v4.1-flash-1214`) for pull-request review. It replaced
CodeRabbit (`.coderabbit.yaml` and the local `coderabbit` CLI), whose free-plan review
allowances were the bottleneck.

## Model and limits

Observed from `https://openrouter.ai/api/v1/models/deepseek/deepseek-v4.1-flash-1214` on
2026-12-24:

| Property | Value |
|---|---|
| OpenRouter model ID | `deepseek/deepseek-v4.1-flash-1214` (canonical slug `deepseek/deepseek-v4.1-flash-20261214`) |
| PR-Agent model string | `openrouter/deepseek/deepseek-v4.1-flash-1214` |
| Context / max completion | 1,048,576 / 262,144 tokens |
| Price | $0.012/M prompt, $0.12/M completion (input cache read $0.01/M) |
| Reasoning efforts | `none`, `low`, `high`, `max` (model default `high`); `.pr_agent.toml` pins `low` to bound reasoning and latency |
| Structured output / tools | `response_format`, `structured_outputs`, `tools`, `tool_choice` supported |

`openrouter/deepseek/deepseek-v4.1-flash` is the configured fallback model (a different
OpenRouter slug, so a failed primary call retries elsewhere instead of repeating the same
model). The primary is configured in `.pr_agent.toml` (`[config] model`,
`fallback_models`) and mirrored in `.github/workflows/pr-agent.yml` env vars because env
overrides the repo config and keeps the setup PR working before `.pr_agent.toml` lands on
`dev`.

`.pr_agent.toml` sets `custom_model_max_tokens = 1048576` (LiteLLM 1.110.1 has no context
metadata for this model yet), `max_output_tokens = 65536`, and lists both DeepSeek slugs in
`no_temperature_models` because not every OpenRouter upstream provider accepts `temperature`.
`repo_context_max_lines = 1500` lets the full `AGENTS.md` through (default is 500). The
workflow mirrors `model`, `fallback_models`, `max_output_tokens` and `openrouter.reasoning_effort`
as env vars because env overrides the repo file and the first PR runs before `.pr_agent.toml`
lands on `dev`.

`max_output_tokens` must stay explicit: with no limit, a live run on PR #198 hit
`EmptyTruncatedResponseError: Empty content in model response (finish_reason: length)` on
both the primary and fallback models because reasoning consumed the provider's service-side
cap (~2 min on the primary, ~7 min on the fallback). Keeping `reasoning_effort = "low"` avoids
long reasoning loops as well.

## GitHub Action

`.github/workflows/pr-agent.yml` runs the pinned PR-Agent 0.51.0 container by digest:

```text
docker://pragent/pr-agent@sha256:94c7134dc1d6addde4e3d62738d6076996e3cf0ef561fc5e15eb72d46667e2dd
```

That is Docker Hub tag `0.51.0-github_action` (immutable release tag; digest read from
Docker Hub on 2026-12-24). It does not check out the repository: PR-Agent reads the PR and
repository files through the GitHub API.

Triggers and controls:

- `pull_request` (`opened`, `reopened`, `ready_for_review`, `synchronize`) runs `/review`
  automatically for PRs into `dev` whose head is in this repository (the `dev` → `main`
  release PR is not reviewed again). Fork PRs are skipped because they do not receive
  repository secrets; a maintainer can comment `/review` on a fork PR and the
  `issue_comment` event runs from the base repository.
- `issue_comment` (`created`) accepts `/review`, `/describe`, `/improve`, `/ask` only when
  the commenter is `OWNER`, `MEMBER` or `COLLABORATOR` and the comment starts with `/`.
  Bot comments are ignored to prevent loops. Zizmor flags `issue_comment` as a dangerous
  trigger by default; the workflow carries an inline ignore because the job gates the
  commenter, never checks out PR code, and holds only comment write scopes.
- Actions permissions are read-only by default; the job widens `issues: write` and
  `pull-requests: write` only. It never pushes code, commits or labels (review labels and
  auto-describe/auto-improve are disabled).

Required repository secret:

```bash
gh secret set OPENROUTER__KEY < /path/to/openrouter-api-key
```

The workflow reads `secrets.OPENROUTER__KEY` into the `OPENROUTER__KEY` env var, which
PR-Agent maps to `[openrouter] key` (`OPENROUTER__KEY` and `OPENROUTER.KEY` both work; the
OpenAI-style `OPENAI_KEY` does not configure OpenRouter). The key is never committed or
placed in `gradle.properties`/`.tmp`. Without the secret, same-repo PR runs fail at the
provider-key gate with the workflow log naming the missing key.

PR-Agent reads `.pr_agent.toml` from the branch named in `PR_AGENT_CONFIG_BRANCH: dev`
(fixed, not derived from PR input). Keep config edits on `dev`; the `dev` → `main` release
PR and every feature PR into `dev` both read it. `.pr_agent.toml` is a root repository
config, so it is loaded from the default branch by default; the workflow pins `dev` because
this repository develops against `dev` before releasing to `main`.

Review output: one persistent issue comment headed `## PR Reviewer Guide` from
`github-actions[bot]`, plus inline review comments for findings (committable GitHub
suggestions when `pr_code_suggestions.committable_code_suggestions = true`). Effort scores,
ticket analysis, test-presence sections, risk assessment and review labels are turned off;
security review, deterministic risk checks and the repo-specific instructions in
`.pr_agent.toml` stay on. The `AGENTS.md` rules are sent as repository context (read from
the target branch).

## Local review

`tools/local_review.sh` runs the same model through PR-Agent's local git provider:

```bash
export OPENROUTER__KEY=...            # or OPENROUTER_API_KEY / OR_API_KEY
git commit -am "..."                  # local provider compares committed HEAD, tree must be clean
tools/local_review.sh                 # default base: dev; output: .tmp/pr-agent/review.md
```

Requirements and behavior:

- `uvx` (`uv` from https://docs.astral.sh/uv/) is used to run the pinned `pr-agent==0.51.0`
  CLI; no global install is needed. The local provider needs no GitHub token.
- The working tree must be clean (`git status --porcelain` empty); the provider diffs
  committed `HEAD` against the merge base with the target branch (`dev` by default). Use
  `tools/local_review.sh <branch>` for another locally existing base branch.
- The local provider does not load `.pr_agent.toml` automatically, so the script passes
  `--extra_config_url "$repo_root/.pr_agent.toml"`. That also loads `[local]
  review_path = .tmp/pr-agent/review.md`; the directory is created by the script and
  `.tmp/` is gitignored.
- Local review reads `AGENTS.md` repository context from the target branch, not from
  uncommitted changes. Commit new files before running; untracked files are not reviewed.

## Changing the model or PR-Agent version

1. Verify the OpenRouter slug and limits against
   `https://openrouter.ai/api/v1/models/<slug>` (or `/endpoints`) before editing — a model
   released after the pinned LiteLLM needs `custom_model_max_tokens` (and possibly
   `additional_reasoning_effort_models` if LiteLLM does not report reasoning support).
2. Update `[config] model` and `fallback_models` in `.pr_agent.toml`, the matching
   `CONFIG__MODEL`/`CONFIG__FALLBACK_MODELS`/`CONFIG__MAX_OUTPUT_TOKENS`/`OPENROUTER__REASONING_EFFORT`
   env values in `.github/workflows/pr-agent.yml`, and `no_temperature_models` if the new
   model rejects `temperature`. Check the effort levels OpenRouter advertises and keep
   `[openrouter] reasoning_effort` within them.
3. To bump PR-Agent, resolve the immutable tag's digest and update both the workflow pin and
   the `uvx --from pr-agent==<version>` pin in `tools/local_review.sh`:

   ```bash
   python3 - <<'EOF'
   import json, urllib.request
   tag = "0.51.0-github_action"   # replace with the release tag
   data = json.load(urllib.request.urlopen(
       f"https://hub.docker.com/v2/repositories/pragent/pr-agent/tags/{tag}"))
   print(data["digest"])
   EOF
   ```

   (Or `docker buildx imagetools inspect pragent/pr-agent:<tag> --format '{{.Manifest.Digest}}'`.)
   Keep the Docker tag immutable (`<version>-github_action`), not `latest` or `github_action`,
   and optionally verify the attestation with
   `gh attestation verify "oci://index.docker.io/pragent/pr-agent@sha256:<digest>" --repo The-PR-Agent/pr-agent`.
4. Re-render/check shared AGENTS fragments if the review workflow text changed:
   `python3 "$DEVNOTES_HOME/_shared/sync.py" --check`.
5. Run the checks below before merging.

## Verification

- 2026-12-24: OpenRouter model info and endpoints fetched live; LiteLLM 1.110.1 in
  `pr-agent==0.51.0` reports `supports_reasoning: True` and supports `reasoning_effort`
  for `openrouter/deepseek/deepseek-v4.1-flash-1214`.
- 2026-12-24: `pr-agent==0.51.0` config loaded `.pr_agent.toml` via `--extra_config_url`;
  a full local-provider review ran against a mock OpenAI-compatible endpoint: request used
  `deepseek/deepseek-v4.1-flash-1214`, `reasoning: {effort: low}`, `max_tokens: 65536`,
  no `temperature`, the `extra_instructions` and `AGENTS.md` context, and wrote
  `.tmp/pr-agent/review.md`.
- 2026-12-24: PR #198 live GitHub Action runs (with the repository `OPENROUTER__KEY`
  secret): the first `opened` run succeeded in 1m29s and posted a summary comment, one
  review with four inline findings and a review-effort label (defaults, because
  `.pr_agent.toml` was not yet on `dev`). The first `synchronize` run failed after 9m44s
  with `EmptyTruncatedResponseError` (`finish_reason: length`) on both the primary and
  fallback models when no `max_tokens` was sent; the explicit `max_output_tokens` and
  `reasoning_effort = "low"` fix was then added to `.pr_agent.toml` and the workflow env.
- 2026-12-24: `actionlint` (all workflows), `zizmor` (0 findings, 1 inline-ignored
  `dangerous-triggers`), `shellcheck tools/local_review.sh`, `ruff check tools .github/scripts`,
  `typos .`, Python tests (22 passed), and DevNotes `sync.py --check` for this repo and taw
  all passed locally.
