#!/usr/bin/env python3
"""
Gate 0A: Fast Static Compose & Offline UI Safety Guardrail for 636mecheri.
Runs in < 2 seconds locally in Termux and in GitHub Actions BEFORE Gradle compile.
"""
import os
import re
import sys

ROOT = os.getcwd()
JAVA_ROOT = os.path.join(ROOT, "app", "src", "main", "java")
MANIFEST_PATH = os.path.join(ROOT, "app", "src", "main", "AndroidManifest.xml")
STRINGS_PATH = os.path.join(JAVA_ROOT, "com", "mecheri636", "offline", "ui", "catalog", "PanIndiaStrings.kt")

errors = []


def check_kotlin_braces(path, src):
    """Lex Kotlin comments & strings accurately so strings like '{' never cause false positives."""
    depth = 0
    i = 0
    n = len(src)
    line = 1
    while i < n:
        ch = src[i]
        nxt = src[i + 1] if i + 1 < n else ""
        if ch == "\n":
            line += 1
            i += 1
            continue
        if ch == "/" and nxt == "/":
            i += 2
            while i < n and src[i] != "\n":
                i += 1
            continue
        if ch == "/" and nxt == "*":
            i += 2
            nest = 1
            while i < n and nest > 0:
                if src[i] == "\n":
                    line += 1
                elif src[i] == "/" and i + 1 < n and src[i + 1] == "*":
                    nest += 1
                    i += 2
                    continue
                elif src[i] == "*" and i + 1 < n and src[i + 1] == "/":
                    nest -= 1
                    i += 2
                    continue
                i += 1
            continue
        if src[i:i + 3] == '"""':
            i += 3
            while i < n:
                if src[i] == "\n":
                    line += 1
                if src[i:i + 3] == '"""':
                    i += 3
                    break
                i += 1
            continue
        if ch == '"':
            i += 1
            while i < n:
                if src[i] == "\\":
                    i += 2
                    continue
                if src[i] == '"':
                    i += 1
                    break
                if src[i] == "\n":
                    line += 1
                    i += 1
                    break
                i += 1
            continue
        if ch == "'":
            i += 1
            while i < n:
                if src[i] == "\\":
                    i += 2
                    continue
                if src[i] == "'":
                    i += 1
                    break
                if src[i] == "\n":
                    line += 1
                    i += 1
                    break
                i += 1
            continue
        if ch == "{":
            depth += 1
        elif ch == "}":
            depth -= 1
            if depth < 0:
                errors.append(f"{path}:{line}: Unmatched closing brace '}}'")
                return
        i += 1
    if depth != 0:
        errors.append(f"{path}: Unbalanced curly braces (net open={depth})")


def check_kotlin_file(rel_path, src):
    check_kotlin_braces(rel_path, src)
    lines = src.splitlines()
    for idx, ln in enumerate(lines, 1):
        if "GridItemSpan(" in ln and ("if (" in ln or "expandedId" in ln or "selectedId" in ln):
            errors.append(f"{rel_path}:{idx}: Forbidden dynamic GridItemSpan() — causes Compose double-placement crash")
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

    if errors:
        print(f"[GATE 0A FAILED] {len(errors)} UI/safety issue(s) across {kt_count} Kotlin files:")
        for e in errors:
            print("  ERROR:", e)
        sys.exit(1)
    print(f"[GATE 0A PASSED] Checked {kt_count} Kotlin files + AndroidManifest + Pure Data Sharing rules (0 issues)")


if __name__ == "__main__":
    main()
