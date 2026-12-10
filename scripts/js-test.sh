#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Runs a module's tests on Kotlin/JS under Node. The Kotlin Toolchain links the js test
# executable but has no task that runs it.
#
#   scripts/js-test.sh <module>...
#
# kotlin-test reports through whatever `describe` and `it` it finds, so this hands it Node's
# built-in test runner: no npm install. Needs Node 20.6 or newer. A module that ran no test
# fails, so a link that silently drops the suite cannot pass.
set -euo pipefail

[ $# -gt 0 ] || { echo "usage: scripts/js-test.sh <module>..." >&2; exit 2; }
command -v node >/dev/null || { echo "$0 needs Node 20.6 or newer" >&2; exit 1; }

root=$(cd "$(dirname "$0")/.." && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

cat > "$work/adapter.mjs" <<'EOF'
import { describe, it } from 'node:test';

let tests = 0;
const counted = (fn) => (...args) => { tests++; return fn(...args); };
globalThis.describe = describe;
globalThis.xdescribe = describe.skip;
globalThis.it = counted(it);
globalThis.xit = counted(it.skip);
process.on('exit', (code) => {
  if (code === 0 && tests === 0) {
    console.error('js-test: no test ran');
    process.exitCode = 1;
  }
});
EOF

status=0
for module in "$@"; do
  (cd "$root" && ./kotlin task ":$module:linkJsTest")
  out=$root/build/artifacts/CompiledWebArtifact/${module}jsTestrelease/kotlin-output
  entry=$(find "$out" -maxdepth 1 -name '*_test.mjs' 2>/dev/null | head -n 1)
  [ -n "$entry" ] || { echo "js-test: no linked js test for $module under $out" >&2; exit 1; }
  echo "== $module (js, Node $(node --version))"
  node --import "$work/adapter.mjs" --test-reporter=spec "$entry" || status=1
done
exit "$status"
