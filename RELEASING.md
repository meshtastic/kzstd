# Releasing

kzstd publishes `org.meshtastic:kzstd` to Maven Central with the Kotlin Toolchain
(`./kotlin publish mavenCentral`), from `.github/workflows/release.yml`. JitPack is no longer
a channel: consumers take the artifacts from Central.

## Secrets

`SIGNING_KEY` (the ASCII-armored GPG key, passed as `KOTLIN_TOOLCHAIN_SIGNING_KEY`), and
`OSSRH_USERNAME` and `OSSRH_PASSWORD` (the Central Portal user token, passed as
`KOTLIN_TOOLCHAIN_MAVEN_CENTRAL_USERNAME` and `KOTLIN_TOOLCHAIN_MAVEN_CENTRAL_PASSWORD`).

## Cutting a release

1. Pick `X.Y.Z` (SemVer; before 1.0 a minor may break).
2. On a branch, set `VERSION` and `settings.publishing.version` in `kzstd/module.yaml` to
   `X.Y.Z`, and run `scripts/changelog.sh cut X.Y.Z`. That folds the `changelog.d/` fragments into `## [Unreleased]` and moves it under a dated
   `## [X.Y.Z]` heading and updates the compare links, touching nothing else. It refuses
   an empty Unreleased.
3. If the public API changed, `./kotlin do updateAbi -m kzstd` and commit `api/`.
4. Commit `chore(release): X.Y.Z` (signed off), open the PR and merge it.
5. `gh workflow run release.yml --repo meshtastic/kzstd -f version=X.Y.Z`. Add
   `-f dry_run=true` to run every gate without tagging or publishing; a dry run may
   start from any branch. Pushing a `vX.Y.Z` tag on `main` runs the same workflow.

## What the workflow checks, in order

Each gate is a command of `release-checks.sh` from the
[`kotlin-toolchain-release`](https://github.com/meshtastic/.github/tree/master/actions/kotlin-toolchain-release)
action, which a maintainer can also run from a shell.

1. The commit is on `main` (skipped for a dry run).
2. The version equals `VERSION` and `settings.publishing.version` in `kzstd/module.yaml`, and
   any existing `vX.Y.Z` tag points at this commit.
3. `scripts/changelog.sh notes X.Y.Z` finds a non-empty section. It becomes the GitHub
   Release body verbatim.
4. Every check the `main` ruleset requires passed on this commit
   (`green-ci`), including the macOS job's iOS simulator
   tests and ABI check.
5. On macOS, where the Toolchain builds the Apple targets: `./kotlin build`, the JVM,
   Wasm and macOS tests, then `./kotlin publish mavenLocal` into `$RUNNER_TEMP/m2`
   (unsigned; signing happens on the Central upload).
6. No staged POM or module depends on a `-SNAPSHOT` (`no-snapshots`). Central rejects
   that only after upload.
7. The wasm artifacts are staged as `kzstd-wasm-js` and `kzstd-wasm-wasi`, the ids
   consumers resolve (`wasm-ids`).
8. The Central bundle (`./kotlin task :kzstd:prepareMavenCentralBundle`) holds exactly
   the staged files, byte for byte apart from signatures and checksums (`bundle`), so
   the attested files are the uploaded ones.

Then it attests every staged artifact and, unless `X.Y.Z` is already on
`repo1.maven.org` or its GitHub Release exists (`uploaded`), runs
`./kotlin publish mavenCentral` and checks the uploaded bundle against the checked one.
Only after the upload does it push the annotated `vX.Y.Z` tag and create the GitHub
Release, which marks the upload for a re-run while it waits in the Portal. If a step
after the upload fails, the job names the deployment: drop it in the Portal before
re-running, or the re-run uploads a second one. If a deployment is dropped after the
GitHub Release exists, re-run with `-f force_upload=true`.

A dry run signs with a throwaway key and runs the real `./kotlin publish mavenCentral`
against a local stand-in for the Portal, with credentials Central would refuse
(`rehearse`). It runs every gate, then fails listing each one a real release would
have stopped at.

## After releasing

The first Toolchain release uses `publishingMode: manual`, so the upload waits on the
Central Portal. Release it there by hand, then check the artifacts appear.

`repo1.maven.org` lags the Central Portal by 10 to 30 minutes. Downstream bumps wait
until `https://repo1.maven.org/maven2/org/meshtastic/kzstd-jvm/X.Y.Z/` resolves.
