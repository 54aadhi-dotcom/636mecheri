#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

cd ~/636mecheri || { echo "ERROR: ~/636mecheri not found"; exit 1; }

if ! command -v gh >/dev/null 2>&1; then
  echo "ERROR: GitHub CLI (gh) is not installed. Run: pkg install gh && gh auth login"
  exit 1
fi

BRANCH=$(git branch --show-current)
RUN_ID="${1:-}"

if [ -z "$RUN_ID" ]; then
  RUN_ID=$(gh run list --branch "$BRANCH" --status failure --limit 1 --json databaseId --jq '.[0].databaseId' 2>/dev/null || true)
fi

if [ -z "$RUN_ID" ] || [ "$RUN_ID" = "null" ]; then
  echo "No failed GitHub Actions runs found on branch: $BRANCH"
  exit 0
fi

echo "========== EXTRACTING ERRORS FOR RUN #$RUN_ID ($BRANCH) =========="
RAW_LOG=$(gh run view "$RUN_ID" --log-failed 2>&1 || true)

CLEAN_LOG=$(printf "%s\n" "$RAW_LOG" | grep -nE -C 2 \
  '(^|[[:space:]])(e:|ERROR:|FAILURE:|FAIL:|GATE [0-9]+ FAILED|Execution failed|Exception|Unresolved reference|Type mismatch|Compilation error|> Task :.*FAILED|does not exist)' \
  | head -n 120 || true)

if [ -z "$CLEAN_LOG" ]; then
  CLEAN_LOG=$(printf "%s\n" "$RAW_LOG" | tail -n 80)
fi

printf "%s\n" "$CLEAN_LOG" | tee last_build_error.txt
echo ""
echo "========== SAVED TO ~/636mecheri/last_build_error.txt =========="
echo "Copy the lines above and paste them in chat for an immediate targeted fix."
