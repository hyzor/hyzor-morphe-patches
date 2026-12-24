#!/usr/bin/env bash
#
# Run a local PR-Agent review of the committed branch changes against a base branch.
#
# PR-Agent's local git provider compares committed HEAD with the merge base of the base
# branch, so the working tree must be clean. It writes the review to the path configured
# in .pr_agent.toml ([local] review_path = .tmp/pr-agent/review.md).
#
# Usage: tools/local_review.sh [base-branch]   (default: dev)
#
# Requires uv (uvx) and an OpenRouter key in OPENROUTER__KEY (or OPENROUTER_API_KEY).
# Pinned to pr-agent 0.51.0 to match the GitHub Action container digest.

set -euo pipefail

usage() {
    cat <<'EOF'
Usage: tools/local_review.sh [base-branch]

Review committed changes on the current branch against base-branch (default: dev)
with PR-Agent and write .tmp/pr-agent/review.md.

Requires a clean working tree (commit or stash first), uv, and OPENROUTER__KEY.
EOF
}

case "${1:-}" in
    -h | --help)
        usage
        exit 0
        ;;
esac

if [[ "$#" -gt 1 ]]; then
    usage >&2
    exit 2
fi

base="${1:-dev}"
repo_root="$(git rev-parse --show-toplevel)"
cd "$repo_root"

if [[ -n "$(git status --porcelain)" ]]; then
    echo "local_review: working tree is not clean; commit or stash changes first" >&2
    echo "local_review: PR-Agent compares committed HEAD with $base" >&2
    exit 2
fi
if ! git show-ref --verify --quiet "refs/heads/$base"; then
    echo "local_review: local branch '$base' not found" >&2
    exit 2
fi
if [[ -z "${OPENROUTER__KEY:-}" && -z "${OPENROUTER_API_KEY:-}" && -z "${OR_API_KEY:-}" ]]; then
    echo "local_review: set OPENROUTER__KEY (or OPENROUTER_API_KEY) first" >&2
    exit 2
fi
if ! command -v uvx >/dev/null 2>&1; then
    echo "local_review: uvx not found; install uv (https://docs.astral.sh/uv/)" >&2
    exit 2
fi

mkdir -p .tmp/pr-agent
CONFIG__GIT_PROVIDER=local uvx --quiet --from "pr-agent==0.51.0" pr-agent \
    --pr_url "$base" \
    --extra_config_url "$repo_root/.pr_agent.toml" \
    review

echo "PR-Agent review written to $repo_root/.tmp/pr-agent/review.md"
