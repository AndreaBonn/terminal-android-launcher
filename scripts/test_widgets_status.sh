#!/usr/bin/env bash
set -euo pipefail
repo=$(cd "$(dirname "$0")/.." && pwd)
status="$repo/scripts/widgets_status.sh"
scratch=$(mktemp -d)
trap 'rm -r "$scratch"' EXIT

expect() {
  local want=$1 file=$2 got
  got=$(bash "$status" "$file")
  if [ "$got" != "$want" ]; then
    printf 'widgets_status: expected "%s", got "%s" for %s\n' "$want" "$got" "$file" >&2
    exit 1
  fi
}

expect '3 widget, 1 pagine, formato 1' "$repo/app/src/test/resources/widgets-1.0.0.json"

printf '%s' '{"version":2,"widgets":[{"id":1,"provider":"secret.one/.W","w":2,"h":2,"page":0,"heightDp":110},{"id":2,"provider":"secret.two/.W","w":2,"h":2,"page":0,"heightDp":110}]}' > "$scratch/two.json"
expect '2 widget, 1 pagine, formato 2' "$scratch/two.json"

printf '%s' '{"version":2,"widgets":[{"id":1,"provider":"a/.W","w":4,"h":5,"page":0,"heightDp":320},{"id":2,"provider":"a/.W","w":4,"h":5,"page":1,"heightDp":320},{"id":3,"provider":"a/.W","w":1,"h":1,"page":1,"heightDp":40}]}' > "$scratch/pages.json"
expect '3 widget, 2 pagine, formato 2' "$scratch/pages.json"

printf '%s' '{"version":2,"widgets":[]}' > "$scratch/empty.json"
expect '0 widget, 0 pagine, formato 2' "$scratch/empty.json"

expect 'nessun widget salvato' "$scratch/missing.json"

if bash "$status" "$scratch/two.json" | grep -q 'secret'; then
  echo 'widgets_status: provider name leaked in the output' >&2
  exit 1
fi
echo 'widgets_status: ok'
