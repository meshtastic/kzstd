# AGENTS.md

Canonical guidance for AI coding agents and maintainers working in this repo.
(`CLAUDE.md` imports this file and `GEMINI.md` points to it.)

## First read

1. `README.md` — what kzstd is and how to use it.
2. `CONTRIBUTING.md` — environment, build/test commands, DCO sign-off, PR flow.
3. `CHANGELOG.md` — release history.
4. The design invariants below — do not violate them.

## What this is

kzstd is a pure-Kotlin, multiplatform Zstandard (zstd) codec with dictionary
support and **zero runtime dependencies**. It produces and reads standard zstd
frames that interoperate with libzstd in both directions. It was extracted from
[TAKPacket-SDK](https://github.com/meshtastic/TAKPacket-SDK).

## Layout

- `kzstd/src/org/meshtastic/kzstd/` — the public API: `Zstd` (the
  compress/decompress facade), `ZstdDictionary` (a digested dictionary), and
  `ZstdException`.
- `kzstd/src/org/meshtastic/kzstd/internal/` — the RFC 8878 engine
  (encoder, decoder, FSE/Huffman, bit readers/writers, dictionary parser, match
  index). All `internal`; not part of the public API.
- `kzstd/test`, `kzstd/test@jvm`, `kzstd/test@native`, `kzstd/test@wasmWasi` — tests.
- `kzstd/module.yaml` and `project.yaml` — the Kotlin Toolchain build; `./kotlin` is the wrapper.
- `plugins/` — Toolchain plugins vendored from [meshtastic/kmp-toolchain](https://github.com/meshtastic/kmp-toolchain):
  abi (API dumps and check), detekt, lint (ktlint, license headers and Native-safe test names), kover (JVM coverage)
  and dokka (API docs). Change them there and re-run `scripts/sync-toolchain-plugins.sh <ref> abi detekt dokka kover lint`;
  CI's `--verify` fails on a local edit.
- `scripts/train_test_dict.py` — regenerates the committed trained test dictionary.

The library is one module, `kzstd`; `plugins/*` are build tools, not
published. The `bom` scaffolding used by larger meshtastic KMP SDKs would be
over-engineering here.

## Design invariants (do not violate)

- **One-shot only (no incremental streaming API yet).** Every frame is independently
  decodable; there is no cross-call state.
- **Blocks are independent, and per-frame state is threaded through them.** The
  encoder cuts input into 128 KiB (`Block_Maximum_Size`) chunks and emits a
  multi-block frame; a chunk is matched only against itself and the dictionary,
  never against an earlier block's output. The three repeat offsets and the tables
  the "Repeat" / "Treeless" modes name are FRAME state — `PureZstdEncoder`'s
  `FrameEntropy` must keep mirroring `PureZstdDecoder`'s `DecodeState` exactly, or
  a mode names one table on each side and the frame decodes to garbage that only
  a real-libzstd oracle catches.
- **Total history (dictionary content + input) is capped at 128 MiB.** The
  frame header always declares a window covering the full history; beyond
  128 MiB that window exceeds libzstd's default decompression limit
  (`ZSTD_WINDOWLOG_LIMIT_DEFAULT` = windowLog 27), so `encode()` rejects it
  with a `ZstdException` up front rather than emit a frame most real-world
  libzstd consumers refuse. Keep this guard — it's what "frames stay
  libzstd-interoperable in both directions" requires, because multi-block
  encoding has no other size limit.
- **No shared mutable state, no lock.** A `ZstdDictionary` digests its dictionary
  once in its constructor and is immutable thereafter; the engine objects keep all
  per-call state in locals. Do not reintroduce global caches. The encoder's
  predefined FSE tables must stay `by lazy` (safe cross-thread publication) — this
  is what lets the codec carry no `atomicfu`/lock.
- **`maxSize` is a required decompression-bomb guard** on every decode.
- **The public API throws only `ZstdException`** (annotated `@Throws` so it bridges
  to Swift / Kotlin-Native callers instead of aborting the process).
- **`explicitApi()` + the ABI check with the klib dump:** run
  `./kotlin do updateAbi -m kzstd` on macOS after any public-API change
  and commit both `api/kzstd.api` and `api/kzstd.klib.api`. CI runs `./kotlin check abi`, which fails on
  drift.
- **Frames stay libzstd-interoperable in both directions** — guarded by the
  JVM-test zstd-jni oracle and the pinned cross-target dict-entropy fixture.

## Commands

```bash
./kotlin build                                        # compile all 13 targets
./kotlin test -m kzstd -p jvm                         # JVM tests (incl. the zstd-jni interop oracle)
scripts/js-test.sh kzstd                              # Kotlin/JS tests under Node
./kotlin do updateAbi -m kzstd                           # refresh the API baseline after public-API changes
python3 scripts/train_test_dict.py                    # regenerate the trained test dictionary
```

The interop oracle (zstd-jni) and the native concurrency test run on macOS; the
iOS/tvOS *simulator* tests need their SDKs installed (CI runs the full matrix on
`macos-latest`). Linux/Windows native test binaries are cross-compiled but run only
on their own host.

CI's macOS job always runs in the merge queue. A pull request skips it when every
changed file is docs, a changelog fragment or under `.github/` other than `ci.yml`
and `.github/actions/`. `main` reruns it for a commit the merge queue did not
test, and for one that changes the Toolchain cache key or `ci.yml`;
meshtastic/kmp-toolchain's `actions/ci-scope` has the rules. The job compiles each
target's klib for the ABI check and links only the test binaries it runs, so run
`./kotlin build` locally before `./kotlin check abi`.

## Publishing

Maven Central via the Kotlin Toolchain (`./kotlin publish mavenCentral`, `org.meshtastic:kzstd`);
`release.yml` publishes the validated upload itself once it matches the checked bundle. Merging the release PR runs `release.yml`; a dispatch only retries. See `RELEASING.md`.
Record a changelog entry as a `changelog.d/<name>.<section>.md` fragment (format in `changelog.d/README.md`); never edit `CHANGELOG.md` in a PR. Cut sections with `scripts/changelog.sh`, never by re-rendering the file.

## Conventions

- Commits are **signed off** (DCO): `git commit -s`. The repo owner prefers to be
  the commit author — do **not** add `Co-Authored-By` trailers.
- Source files carry an `SPDX-License-Identifier: GPL-3.0-or-later` header.
- Commit messages: imperative mood, with a body explaining what + why.
- Do not auto-commit; stage changes and describe what you did.
