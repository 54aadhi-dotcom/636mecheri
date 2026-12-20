#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

cd ~/636mecheri || { echo "ERROR: ~/636mecheri not found"; exit 1; }

if ! command -v gh >/dev/null 2>&1; then
  echo "ERROR: GitHub CLI (gh) is not installed. Run: pkg install gh && gh auth login"
  exit 1
fi

if ! gh auth status >/dev/null 2>&1; then
  echo "ERROR: GitHub CLI not logged in. Run: gh auth login"
  exit 1
fi

BRANCH=$(git branch --show-current)
MSG="${1:-Phase update $(date +%Y-%m-%d_%H:%M)}"

echo "========== 1. STAGING PROJECT FILES ($BRANCH) =========="
git add -u
for p in app tools .github docs ship.sh fix_log.sh build.gradle.kts settings.gradle.kts gradle.properties; do
  [ -e "$p" ] && git add "$p"
done

if ! git diff --cached --quiet; then
  git commit -m "$MSG"
else
  echo "No new changes to commit; pushing current HEAD..."
fi

echo "========== 2. PUSHING TO ORIGIN/$BRANCH =========="
git push -u origin "$BRANCH"
HEAD_SHA=$(git rev-parse HEAD)

echo "========== 3. WAITING FOR GITHUB ACTIONS RUN =========="
RUN_ID=""
for i in 1 2 3 4 5 6 7 8 9 10; do
  sleep 4
  RUN_ID=$(gh run list --branch "$BRANCH" --limit 5 --json databaseId,headSha \
    --jq ".[] | select(.headSha == \"$HEAD_SHA\") | .databaseId" | head -n 1 || true)
  if [ -n "$RUN_ID" ]; then
    break
  fi
  echo "Waiting for workflow to start ($i/10)..."
done

if [ -z "$RUN_ID" ]; then
  echo "ERROR: Could not find workflow run for commit $HEAD_SHA on branch $BRANCH."
  echo "Check: gh run list --branch $BRANCH --limit 5"
  exit 1
fi

echo "Watching GitHub Actions Run #$RUN_ID live..."
if ! gh run watch "$RUN_ID" --exit-status; then
  echo ""
  echo "BUILD FAILED! Running ./fix_log.sh $RUN_ID ..."
  ./fix_log.sh "$RUN_ID"
  exit 1
fi

echo ""
echo "========== 4. DOWNLOADING ARM64 APK =========="
rm -rf .tmp_apk
mkdir -p .tmp_apk
gh run download "$RUN_ID" -n 636mecheri-release-artifacts -D .tmp_apk

APK_FILE=$(find .tmp_apk -type f -name "*arm64-release-signed.apk" | head -n 1)
if [ -z "$APK_FILE" ]; then
  APK_FILE=$(find .tmp_apk -type f -name "*arm64-debug.apk" | head -n 1)
fi

if [ -z "$APK_FILE" ]; then
  echo "WARNING: Only unsigned APK found (add signing secrets or check dist-artifacts)."
  ls -lh .tmp_apk
  exit 0
fi

DEST_DIR="$HOME/storage/downloads"
if [ ! -d "$DEST_DIR" ]; then
  echo "NOTE: ~/storage/downloads not linked yet (run termux-setup-storage). Saving to ~/636mecheri/dist/"
  DEST_DIR="$HOME/636mecheri/dist"
  mkdir -p "$DEST_DIR"
fi

DEST_APK="$DEST_DIR/$(basename "$APK_FILE")"
cp "$APK_FILE" "$DEST_APK"
rm -rf .tmp_apk

echo "SUCCESS! APK saved to: $DEST_APK"
ls -lh "$DEST_APK"

if command -v termux-open >/dev/null 2>&1; then
  echo "Opening Android installer..."
  termux-open "$DEST_APK"
else
  echo "Open your Files app -> Downloads -> tap $(basename "$DEST_APK") to install."
fi
