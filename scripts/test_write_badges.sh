#!/usr/bin/env bash
# Tests for write_badges.py on fixture JUnit and JaCoCo files.
set -euo pipefail

script="$(dirname "$0")/write_badges.py"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

expect() { # file, expected JSON message
    local got
    got="$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["message"])' "$1")"
    if [[ "$got" != "$2" ]]; then
        echo "FAIL $1: expected '$2', got '$got'"
        exit 1
    fi
}

mkdir -p "$work/ok" "$work/red" "$work/out"
echo '<testsuite tests="3" failures="0" errors="0"/>' > "$work/ok/TEST-a.xml"
echo '<testsuite tests="2" failures="0" errors="0"/>' > "$work/ok/TEST-b.xml"
cat > "$work/report.xml" <<'EOF'
<report name="debug"><package name="p"><counter type="LINE" missed="99" covered="1"/></package>
<counter type="INSTRUCTION" missed="0" covered="10"/><counter type="LINE" missed="25" covered="75"/></report>
EOF

python3 "$script" "$work/ok" "$work/report.xml" "$work/out" > /dev/null
expect "$work/out/test-badge.json" "5 passed"
expect "$work/out/coverage-badge.json" "75.0%"

echo '<testsuite tests="4" failures="1" errors="1"/>' > "$work/red/TEST-a.xml"
python3 "$script" "$work/red" "$work/missing.xml" "$work/out" > /dev/null
expect "$work/out/test-badge.json" "2/4 passed"
expect "$work/out/coverage-badge.json" "N/A"

python3 "$script" "$work/none" "$work/missing.xml" "$work/out" > /dev/null
expect "$work/out/test-badge.json" "no results"

echo "write_badges: all checks passed"
