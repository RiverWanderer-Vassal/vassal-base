#!/bin/bash
# BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
# Copies vassal-base at a release tag into the repo it is run from (vassal-module-core; cc-ue-core does not use it).
#   tools/sync-base.sh v0.1.0 [source folder] [tools folder]
# source folder: where the vbase package goes (default java/src); tools folder: where the base's tools go
# (default tools). Writes <source folder>/vbase/BASE_VERSION with the tag. Files the base removed are deleted.
# Needs a vassal-base clone beside this repo (../vassal-base) or network access to GitHub.
set -euo pipefail
# all in one function, read whole before it runs: a new copy of this script landing mid-run can't cut it short
# (it did once, before BASE_VERSION was written; looking-for-a-game thread, 2026-12-22)
main() {
  TAG=${1:?usage: tools/sync-base.sh <tag> [source folder] [tools folder]}
  SRC=${2:-java/src}; TOOLS=${3:-tools}
  ROOT=$(git rev-parse --show-toplevel); cd "$ROOT"
  tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
  if [ -d ../vassal-base/.git ]; then
    git -C ../vassal-base fetch -q --tags origin 2>/dev/null || true
    git -C ../vassal-base archive "$TAG" | tar -x -C "$tmp"
  else
    git clone -q --depth 1 --branch "$TAG" https://github.com/RiverWanderer-Vassal/vassal-base.git "$tmp/c"
    mv "$tmp/c"/* "$tmp"/
  fi
  rm -rf "$SRC/vbase"; mkdir -p "$SRC"
  cp -R "$tmp/java/src/vbase" "$SRC/vbase"
  mkdir -p "$TOOLS"
  # each tool through a new file and a rename, so this script, which may be among them, is never written over while it runs
  for f in vassal-lib.sh jdk-check.sh deprecation-check.sh sync-base.sh base-drift-check.sh; do
    [ -f "$tmp/tools/$f" ] || continue  # a tag from before base-drift-check.sh (v0.22.2)
    cp "$tmp/tools/$f" "$TOOLS/$f.part" && mv -f "$TOOLS/$f.part" "$TOOLS/$f"
  done
  echo "$TAG" > "$SRC/vbase/BASE_VERSION"
  echo "vassal-base $TAG copied into $SRC/vbase and $TOOLS"
}
main "$@"
exit
