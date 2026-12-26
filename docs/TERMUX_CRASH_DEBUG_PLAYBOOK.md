# 636mecheri — Smartphone-Only Termux Crash Diagnosis & Rollback Playbook

**Device:** Poco M4 Pro 4G (Termux + GitHub CLI, 0% PC required)
**Golden Rule:** Never use `exit 1` directly inside an interactive Termux session (it closes Termux). Always use safe `if / else` blocks.

---

## 1. Fastest Way to Get an Exact Crash Log (Zero Screenshots Needed)

**English:** `OfflineCrashGuard.kt` automatically saves the last uncaught crash to app-private storage (`filesDir/last_crash.txt`, 0% internet).
1. Reopen `636mecheri` → open **Admin Control Panel** → expand **`D • Crash Diagnostics (Offline)`**.
2. Tap **`Copy Crash Log`** (`பதிவு நகலெடு`) and paste it directly into chat.

**தமிழ்:** செயலி எப்போதாவது மூடினால் `OfflineCrashGuard.kt` முழுப் பிழை விவரத்தை ஆஃப்லைனில் சேமிக்கும். செயலியை மீண்டும் திறந்து **Admin → `D • Crash Diagnostics (Offline)`** பகுதியில் **`பதிவு நகலெடு`** தட்டி அப்படியே அனுப்பலாம்.

---

## 2. Check What Changed Since the Last Known GREEN Commit

**English:** Run this read-only command in Termux to compare your latest commits against the last known stable commit (`4890913` or any earlier SHA).

**தமிழ்:** கடைசியாக நன்றாக வேலை செய்த பதிப்புக்கும் தற்போதைய பதிப்புக்கும் இடையில் என்ன கோடுகள் மாறின என்பதைப் பார்க்க இதை இயக்கவும்.

```bash
cd ~/636mecheri
git log -n 6 --oneline
git show --stat HEAD
```

---

## 3. Run Local Static Safety Guardrail BEFORE `git push`

**English:** Always run Gate 0A locally on your phone before pushing — it catches unbalanced braces, dynamic `GridItemSpan` crashes, unsafe `ModalBottomSheet` padding, and broken string quotes in 1 second.

**தமிழ்:** GitHub-க்குப் பதிவேற்றுவதற்கு முன்பு போனிலேயே 1 விநாடியில் அனைத்து Compose மற்றும் எழுத்துப் பிழைகளையும் சரிபார்க்க இதை இயக்கவும்.

```bash
cd ~/636mecheri
python3 scripts/ci_ui_safety_check.py
```

---

## 4. Deobfuscate Release Stack Traces Using R8 `mapping.txt`

**English:** Every GitHub Actions release artifact now includes `636mecheri-v*-r8-mapping.txt`. Download the artifacts from the crashing run ID and search the obfuscated class/method (for example `v0.G` or `w0`) in Termux:

**தமிழ்:** ஒவ்வொரு GitHub Actions release தொகுப்பிலும் `r8-mapping.txt` சேமிக்கப்படுகிறது. அதில் உள்ள சுருக்கப்பட்ட பெயர்களின் (`v0.G`) உண்மையான Kotlin கோப்பைப் பார்க்க கீழே உள்ள கட்டளையை இயக்கவும்.

```bash
cd ~/636mecheri
RUN_ID=$(gh run list --workflow="build-apk.yml" --branch clean-lite-ui --limit 1 --json databaseId --jq '.[0].databaseId // empty')
if [ -n "$RUN_ID" ]; then
  rm -rf "/sdcard/Download/apk_$RUN_ID"
  mkdir -p "/sdcard/Download/apk_$RUN_ID"
  gh run download "$RUN_ID" --dir "/sdcard/Download/apk_$RUN_ID"
  MAP_FILE=$(find "/sdcard/Download/apk_$RUN_ID" -name "*r8-mapping.txt" | head -n 1)
  echo "Mapping file: $MAP_FILE"
  if [ -n "$MAP_FILE" ]; then
    grep -n " -> v0.G:" "$MAP_FILE" | head -n 20
  fi
fi
```

---

## 5. Capture Live Android Crash Logs Without a PC (Wireless Debugging)

**English:** If a crash happens on app launch before Admin Panel can open, enable Android **Wireless Debugging**, pair once with `pkg install android-tools`, and dump the last error lines directly in Termux:

**தமிழ்:** செயலி திறக்கும்போதே மூடிவிட்டால், Android **Wireless Debugging** மூலம் PC இல்லாமலேயே Termux-இல் நேரடி crash பதிவை எடுக்கலாம்:

```bash
adb logcat -d *:E | grep -E "AndroidRuntime|com.mecheri636.offline|IllegalStateException|IllegalArgumentException" | tail -n 60
```

---

## 6. Emergency 1-Command Rollback to an Earlier GREEN APK (Zero Git Loss)

**English:** If you need a working shop APK immediately without touching your Git branch, download any previous `success` run from GitHub Actions directly into `/sdcard/Download/`:

**தமிழ்:** உங்கள் Git கோடுகளை மாற்றாமலேயே உடனடியாக முந்தைய GREEN APK வேண்டுமானால், கீழே உள்ள கட்டளையில் அதன் `RUN_ID`-ஐக் கொடுத்துப் பதிவிறக்கலாம்:

```bash
cd ~/636mecheri
gh run list --workflow="build-apk.yml" --branch clean-lite-ui --limit 6 --json databaseId,headSha,conclusion
```
