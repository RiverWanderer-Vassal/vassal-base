#!/bin/bash
# BASE FILE: from RiverWanderer-Vassal/vassal-base at a release tag. Change it there, not in a copy.
# Fails when this repo's copy of vassal-base differs from the release tag it says it came from (<source folder>/vbase/BASE_VERSION):
# an edit made in a copy instead of in vassal-base, which the next tools/sync-base.sh would silently undo.
#   tools/base-drift-check.sh [source folder] [tools folder]      (defaults java/src and tools, as tools/sync-base.sh)
# Run by the build of every repo that holds a copy (vassal-module-core and the modules made from it).
# Reads the tag from a vassal-base clone beside this repo (../vassal-base) or from GitHub. If neither can be reached
# it only warns, except under CI (CI set), where it fails: the check must not pass by not running.
set -euo pipefail
SRC=${1:-java/src}; TOOLS=${2:-tools}
ROOT=$(git rev-parse --show-toplevel 2>/dev/null || pwd); cd "$ROOT"
[ -f "$SRC/vbase/BASE_VERSION" ] || { echo "base-drift-check: no $SRC/vbase/BASE_VERSION: nothing copied from vassal-base"; exit 0; }
TAG=$(tr -d ' \r\n' < "$SRC/vbase/BASE_VERSION")
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
got=0
if [ -d ../vassal-base/.git ]; then
  git -C ../vassal-base fetch -q origin "refs/tags/$TAG:refs/tags/$TAG" 2>/dev/null || true
  git -C ../vassal-base archive "$TAG" java/src/vbase tools 2>/dev/null | tar -x -C "$tmp" 2>/dev/null && got=1
fi
if [ $got = 0 ]; then
  rm -rf "$tmp"/*
  git clone -q --depth 1 --branch "$TAG" https://github.com/RiverWanderer-Vassal/vassal-base.git "$tmp/c" 2>/dev/null \
    && mv "$tmp/c/java" "$tmp/c/tools" "$tmp"/ && got=1
fi
if [ $got = 0 ]; then
  msg="base-drift-check: couldn't read vassal-base $TAG (no ../vassal-base clone with that tag, no GitHub)"
  if [ -n "${CI:-}" ]; then echo "FAIL: $msg"; exit 1; fi
  echo "WARNING: $msg; not checked"; exit 0
fi
bad=0
# every file of the tag's vbase package, the same in the copy; no file in the copy that the tag lacks
while IFS= read -r f; do
  if [ ! -f "$SRC/vbase/$f" ]; then echo "DRIFT: $SRC/vbase/$f is missing (vassal-base $TAG has it)"; bad=1
  elif ! cmp -s "$tmp/java/src/vbase/$f" "$SRC/vbase/$f"; then echo "DRIFT: $SRC/vbase/$f differs from vassal-base $TAG"; bad=1; fi
done < <(cd "$tmp/java/src/vbase" && find . -type f | sed 's|^\./||' | sort)
while IFS= read -r f; do
  [ "$f" = BASE_VERSION ] && continue
  [ -f "$tmp/java/src/vbase/$f" ] || { echo "DRIFT: $SRC/vbase/$f is not in vassal-base $TAG"; bad=1; }
done < <(cd "$SRC/vbase" && find . -type f | sed 's|^\./||' | sort)
# the base's tools that tools/sync-base.sh copies, where the tag has them
for f in vassal-lib.sh jdk-check.sh deprecation-check.sh sync-base.sh base-drift-check.sh; do
  [ -f "$tmp/tools/$f" ] || continue
  cmp -s "$tmp/tools/$f" "$TOOLS/$f" 2>/dev/null || { echo "DRIFT: $TOOLS/$f differs from vassal-base $TAG"; bad=1; }
done
if [ $bad = 1 ]; then
  echo "FAIL: the copy of vassal-base differs from $TAG. Make the change in vassal-base, release it, then run tools/sync-base.sh <tag>."
  exit 1
fi
echo "BASE OK: copy matches vassal-base $TAG"
