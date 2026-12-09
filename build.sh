#!/bin/bash
# Compiles vassal-base against the oldest supported Vassal (3.8.0) and runs its tests on 3.8.0 and the current
# Vassal (tools/vassal-lib.sh). Ends "BUILD OK". Linux without a display: the tests run under xvfb-run if present.
set -euo pipefail
cd "$(dirname "$0")"
MIN=3.8.0
LIBMIN=$(tools/vassal-lib.sh $MIN)
LIB=$(tools/vassal-lib.sh)
tools/jdk-check.sh java
rm -rf out; mkdir -p out/classes out/test
javac -Xlint:-options -encoding UTF-8 --release 11 -cp "$LIBMIN/*" -d out/classes $(find java/src -name '*.java')
tools/deprecation-check.sh "$LIB" out/classes
javac -Xlint:-options -encoding UTF-8 --release 11 -cp "out/classes:$LIBMIN/*" -d out/test $(find java/test -name '*.java')
RUN="java"; [ "$(uname)" = Linux ] && command -v xvfb-run >/dev/null && RUN="xvfb-run -a java"
for L in "$LIBMIN" "$LIB"; do
  echo "--- tests on Vassal $(basename "$(dirname "$L")" | sed 's/^VASSAL-//')"
  $RUN -Dvbase.test=true -cp "out/classes:out/test:$L/*" vbase.vassalfix.VassalFixTest out | tee out/test.log
  # a test process that stopped early (e.g. halted) can exit 0: success is the "ALL OK" line, nothing less
  grep -qx "ALL OK" out/test.log || { echo "TESTS FAILED: no ALL OK"; exit 1; }
  # the pending-moves helper uses no Vassal: its tests run once, on the classes alone
  if [ "$L" = "$LIBMIN" ]; then
    $RUN -Dvbase.test=true -Djava.awt.headless=true -cp "out/classes:out/test" vbase.pending.PendingTest out/classes | tee out/test.log
    grep -qx "ALL OK" out/test.log || { echo "TESTS FAILED: no ALL OK"; exit 1; }
  fi
  [ "$L" = "$LIB" ] && break
done
echo "BUILD OK"
