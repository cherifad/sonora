#!/usr/bin/env bash
# Taps a visible element by its text, through the UI hierarchy (no guessing coordinates).
#   tools/adb-tap.sh "Albums"            first node whose text contains the argument
#   tools/adb-tap.sh --index 2 "Queued"  the n-th match
# Works with the Windows adb (ADB=/mnt/c/platform-tools/adb.exe) or the WSL one.
set -euo pipefail
ADB=${ADB:-adb}
INDEX=1
if [ "${1:-}" = "--index" ]; then INDEX=$2; shift 2; fi
NEEDLE=$1

TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
"$ADB" shell uiautomator dump /sdcard/ui-dump.xml >/dev/null 2>&1
"$ADB" exec-out cat /sdcard/ui-dump.xml > "$TMP/ui.xml" 2>/dev/null

BOUNDS=$(python3 - "$TMP/ui.xml" "$NEEDLE" "$INDEX" <<'PY'
import re, sys, xml.etree.ElementTree as ET
path, needle, index = sys.argv[1], sys.argv[2].lower(), int(sys.argv[3])
tree = ET.parse(path)
matches = []
for node in tree.iter("node"):
    text = (node.get("text") or "") + " " + (node.get("content-desc") or "")
    if needle in text.lower():
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            matches.append(((x1 + x2) // 2, (y1 + y2) // 2))
if not matches:
    sys.exit("no element matching %r" % needle)
if index > len(matches):
    sys.exit("only %d match(es) for %r" % (len(matches), needle))
print(*matches[index - 1])
PY
)
read -r X Y <<< "$BOUNDS"
echo "tap $NEEDLE at $X,$Y"
"$ADB" shell input tap "$X" "$Y"
