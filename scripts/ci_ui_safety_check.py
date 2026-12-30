#!/usr/bin/env python3
"""
Gate 0A (v2): Fast Static Compose & Offline UI Safety Guardrail for 636mecheri.
Runs in < 2 seconds locally in Termux and in GitHub Actions BEFORE Gradle compile.
Checks:
  1. Balanced curly braces (comment- and string-aware Kotlin lexer).
  2. Forbidden dynamic GridItemSpan() or state-mutating contentType in LazyVerticalGrid.
  3. Unescaped Regex backslashes or broken quote-around-$var patcher typos.
  4. ModalBottomSheet combining .fillMaxHeight() with .imePadding().
  5. @Composable PanIndiaStrings helpers invoked inside non-Composable onClick = { ... } lambdas.
  6. 0%-Network AndroidManifest permission guard & Pure Data Sharing string guard.
"""
import os
import re
import sys

ROOT = os.getcwd()
JAVA_ROOT = os.path.join(ROOT, "app", "src", "main", "java")
MANIFEST_PATH = os.path.join(ROOT, "app", "src", "main", "AndroidManifest.xml")
STRINGS_PATH = os.path.join(JAVA_ROOT, "com", "mecheri636", "offline", "ui", "catalog", "PanIndiaStrings.kt")

COMPOSABLE_STR_CALLS = (
    "PanIndiaStrings.biText(",
    "PanIndiaStrings.current(",
    "PanIndiaStrings.categoryText(",
    "PanIndiaStrings.shopTypeText(",
)

errors = []


def strip_kotlin_comments_and_strings(src):
    """Returns a same-length string with comments/strings blanked (preserving newlines) for safe brace tracking."""
    out = []
    i = 0
    n = len(src)
    while i < n:
        ch = src[i]
        nxt = src[i + 1] if i + 1 < n else ""
        if ch == "/" and nxt == "/":
            out.append("  ")
            i += 2
            while i < n and src[i] != "\n":
                out.append(" ")
                i += 1
            continue
        if ch == "/" and nxt == "*":
            out.append("  ")
            i += 2
            nest = 1
            while i < n and nest > 0:
                if src[i] == "\n":
                    out.append("\n")
                elif src[i] == "/" and i + 1 < n and src[i + 1] == "*":
                    nest += 1
                    out.append("  ")
                    i += 2
                    continue
                elif src[i] == "*" and i + 1 < n and src[i + 1] == "/":
                    nest -= 1
                    out.append("  ")
                    i += 2
                    continue
                else:
                    out.append(" ")
                i += 1
            continue
        if src[i:i + 3] == '"""':
            out.append("   ")
            i += 3
            while i < n:
                if src[i:i + 3] == '"""':
                    out.append("   ")
                    i += 3
                    break
                out.append("\n" if src[i] == "\n" else " ")
                i += 1
            continue
        if ch == '"':
            out.append(" ")
            i += 1
            while i < n:
                if src[i] == "\\":
                    out.append("  ")
                    i += 2
                    continue
                if src[i] == '"':
                    out.append(" ")
                    i += 1
                    break
                if src[i] == "\n":
                    out.append("\n")
                    i += 1
                    break
                out.append(" ")
                i += 1
            continue
        if ch == "'":
            out.append(" ")
            i += 1
            while i < n:
                if src[i] == "\\":
                    out.append("  ")
                    i += 2
                    continue
                if src[i] == "'":
                    out.append(" ")
                    i += 1
                    break
                if src[i] == "\n":
                    out.append("\n")
                    i += 1
                    break
                out.append(" ")
                i += 1
            continue
        out.append(ch)
        i += 1
    return "".join(out)


def check_kotlin_braces(path, clean_src):
    depth = 0
    line = 1
    for ch in clean_src:
        if ch == "\n":
            line += 1
        elif ch == "{":
            depth += 1
        elif ch == "}":
            depth -= 1
            if depth < 0:
                errors.append(f"{path}:{line}: Unmatched closing brace '}}'")
                return
    if depth != 0:
        errors.append(f"{path}: Unbalanced curly braces (net open={depth})")


def check_composable_in_onclick(path, src, clean_src):
    for m in re.finditer(r"\bonClick\s*=\s*\{", clean_src):
        start_brace = m.end() - 1
        depth = 0
        end_idx = -1
        for i in range(start_brace, len(clean_src)):
            c = clean_src[i]
            if c == "{":
                depth += 1
            elif c == "}":
                depth -= 1
                if depth == 0:
                    end_idx = i
                    break
        if end_idx > start_brace:
            body_clean = clean_src[start_brace:end_idx + 1]
            for call in COMPOSABLE_STR_CALLS:
                pos = body_clean.find(call)
                if pos >= 0:
                    abs_pos = start_brace + pos
                    line_no = src.count("\n", 0, abs_pos) + 1
                    errors.append(
                        f"{path}:{line_no}: @Composable call '{call})' inside non-Composable onClick lambda (hoist to a val outside onClick)"
                    )


def check_kotlin_file(rel_path, src):
    clean_src = strip_kotlin_comments_and_strings(src)
    check_kotlin_braces(rel_path, clean_src)
    check_composable_in_onclick(rel_path, src, clean_src)
    lines = src.splitlines()
    for idx, ln in enumerate(lines, 1):
        if "GridItemSpan(" in ln and ("if (" in ln or "expandedId" in ln or "selectedId" in ln):
            errors.append(f"{rel_path}:{idx}: Forbidden dynamic GridItemSpan() — causes Compose double-placement crash")
        if "contentType" in ln and ("expandedId" in ln or "selectedId" in ln):
            errors.append(f"{rel_path}:{idx}: Forbidden state-mutating contentType — causes LazyVerticalGrid double-placement crash")
        if 'Regex("\\s' not in ln and ('Regex("' + chr(92) + 's') in ln:
            errors.append(f"{rel_path}:{idx}: Unescaped Regex backslash in Kotlin string literal")
        if '"""' not in ln and ln.count('"') >= 4 and re.search(r'"[^"\)]*"\$[A-Za-z_][A-Za-z0-9_]*""', ln):
            errors.append(f"{rel_path}:{idx}: Suspect unescaped double quote around $variable in string literal")
        if "ModalBottomSheet(" in ln:
            window = "\n".join(lines[idx - 1:min(len(lines), idx + 22)])
            if ".fillMaxHeight(" in window and ".imePadding()" in window:
                errors.append(f"{rel_path}:{idx}: ModalBottomSheet combines .fillMaxHeight() with .imePadding() (use fixed screenHeightDp)")


def check_manifest():
    if not os.path.exists(MANIFEST_PATH):
        errors.append("app/src/main/AndroidManifest.xml not found")
        return
    src = open(MANIFEST_PATH, "r", encoding="utf-8").read()
    for idx, ln in enumerate(src.splitlines(), 1):
        if "<uses-permission" in ln:
            for perm in ("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE", "android.permission.ACCESS_WIFI_STATE"):
                if perm in ln and 'tools:node="remove"' not in ln:
                    errors.append(f"AndroidManifest.xml:{idx}: Active forbidden permission {perm} without tools:node=\"remove\"")


def check_pure_data_sharing():
    if os.path.exists(STRINGS_PATH):
        src = open(STRINGS_PATH, "r", encoding="utf-8").read()
        for idx, ln in enumerate(src.splitlines(), 1):
            if "Pack & Pay" in ln:
                errors.append(f"PanIndiaStrings.kt:{idx}: Regression — 'Pack & Pay' found (must stay 'Pack List')")


def check_font_safety_gate0b():
    """Gate 0B: Automated Font-Scaling, Tablet & Overlay Safety Ratchet."""
    off_root = os.path.join(JAVA_ROOT, "com", "mecheri636", "offline")
    if not os.path.isdir(off_root):
        return (0, 0, 0)
    fixed_h_rx = re.compile(r"\.height\(\s*([0-9.]+)\.dp\s*\)|\.height\(\s*(RuralTouch\.[A-Za-z0-9_]+)\s*\)")
    ignore_h_rx = re.compile(r"\b(Spacer|HorizontalDivider|Divider|LinearProgressIndicator)\b")
    lh_rx = re.compile(r"lineHeight\s*=\s*(\d+(?:\.\d+)?)\.(sp|em)")
    fs_rx = re.compile(r"fontSize\s*=\s*(\d+(?:\.\d+)?)\.sp")

    uncapped_wide_dialogs = 0
    tight_lh_count = 0
    fixed_h_count = 0

    cleaned_no_fixed_h = {
        "legal/LegalShareDisclaimerHelper.kt",
        "ui/theme/RuralDesignTokens.kt",
    }
    cleaned_must_scroll = {
        "ui/screens/QuickCustomItemDialog.kt",
        "ui/screens/SimpleBackupVaultDialog.kt",
    }

    for dirpath, _, filenames in os.walk(off_root):
        for fn in sorted(filenames):
            if not fn.endswith(".kt"):
                continue
            full = os.path.join(dirpath, fn)
            rel_off = os.path.relpath(full, off_root).replace("\\", "/")
            if not (rel_off == "MainActivity.kt" or rel_off.startswith(("ui/", "qr/", "legal/"))):
                continue
            lns = open(full, "r", encoding="utf-8", errors="ignore").readlines()
            full_src = "".join(lns)

            if rel_off in cleaned_must_scroll and "verticalScroll(" not in full_src:
                errors.append(f"Gate 0B [{rel_off}]: Cleaned IME dialog lost verticalScroll()")

            for i, ln in enumerate(lns, 1):
                s = ln.strip()
                if s.startswith(("//", "*", "/*")):
                    continue
                if "usePlatformDefaultWidth = false" in s:
                    win = "".join(lns[max(0, i - 1):min(len(lns), i + 12)])
                    if not re.search(r"widthIn\([^)]*max\s*=", win):
                        uncapped_wide_dialogs += 1
                        errors.append(f"Gate 0B [{rel_off}:{i}]: Wide dialog missing tablet widthIn(max = 600.dp) cap")
                if fixed_h_rx.search(s) and not ignore_h_rx.search(s):
                    prev = lns[i - 2].strip() if i >= 2 else ""
                    if "Spacer(" not in prev and "HorizontalDivider" not in prev:
                        fixed_h_count += 1
                        if rel_off in cleaned_no_fixed_h:
                            errors.append(f"Gate 0B [{rel_off}:{i}]: Fixed .height() regression in cleaned file (use heightIn(min = ...))")
                m_lh = lh_rx.search(s)
                if m_lh:
                    lh_v, lh_u = float(m_lh.group(1)), m_lh.group(2)
                    win = " ".join(x.strip() for x in lns[max(0, i - 4):min(len(lns), i + 4)])
                    m_fs = fs_rx.search(win)
                    fs_v = float(m_fs.group(1)) if m_fs else None
                    ratio = lh_v if lh_u == "em" else ((lh_v / fs_v) if (fs_v and fs_v > 0) else None)
                    if ratio is not None and ratio < 1.35:
                        tight_lh_count += 1
                        if rel_off in cleaned_no_fixed_h:
                            errors.append(f"Gate 0B [{rel_off}:{i}]: Tight lineHeight ratio {ratio:.2f}x < 1.35x in cleaned file")

    if tight_lh_count > 12:
        errors.append(f"Gate 0B Ratchet: tight lineHeight (<1.35x) count rose to {tight_lh_count} (ceiling <= 12)")
    if fixed_h_count > 52:
        errors.append(f"Gate 0B Ratchet: fixed .height() UI count rose to {fixed_h_count} (ceiling <= 52)")
    return (uncapped_wide_dialogs, tight_lh_count, fixed_h_count)


def main():
    kt_count = 0
    if os.path.isdir(JAVA_ROOT):
        for dirpath, _, filenames in os.walk(JAVA_ROOT):
            for fn in sorted(filenames):
                if fn.endswith(".kt"):
                    full = os.path.join(dirpath, fn)
                    rel = os.path.relpath(full, ROOT)
                    src = open(full, "r", encoding="utf-8", errors="ignore").read()
                    check_kotlin_file(rel, src)
                    kt_count += 1
    check_manifest()
    check_pure_data_sharing()
    g0b_wide, g0b_lh, g0b_fh = check_font_safety_gate0b()
    print(f"[GATE 0B RATCHET] uncapped_wide_dialogs={g0b_wide}/0 | tight_lineHeight={g0b_lh}/12 | fixed_height_ui={g0b_fh}/52")

    if errors:
        print(f"[GATE 0A FAILED] {len(errors)} UI/safety issue(s) across {kt_count} Kotlin files:")
        for e in errors:
            print("  ERROR:", e)
        sys.exit(1)
    print(f"[GATE 0A PASSED] Checked {kt_count} Kotlin files + AndroidManifest + Pure Data Sharing rules (0 issues)")


if __name__ == "__main__":
    main()
