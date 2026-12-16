#!/usr/bin/env bash
# Fails when a Kotlin file exceeds the size limit of code-standards (300 lines).
# Usage: scripts/check_limits.sh [root]
set -euo pipefail

ROOT="${1:-app/src}"
MAX_LINES=300
failed=0

while IFS= read -r -d '' file; do
  lines=$(wc -l < "$file")
  if (( lines > MAX_LINES )); then
    echo "limits: $file has $lines lines (max $MAX_LINES)" >&2
    failed=1
  fi
done < <(find "$ROOT" -name '*.kt' -print0)

exit "$failed"
