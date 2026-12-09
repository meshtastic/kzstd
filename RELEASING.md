# Releasing

kzstd publishes `org.meshtastic:kzstd` to Maven Central with the Kotlin Toolchain
(`./kotlin publish mavenCentral`), from `.github/workflows/release.yml`. JitPack is no longer
a channel: consumers take the artifacts from Central.

## Secrets

`SIGNING_KEY` (the ASCII-armored GPG key, passed as `KOTLIN_TOOLCHAIN_SIGNING_KEY`), and
`OSSRH_USERNAME` and `OSSRH_PASSWORD` (the Central Portal user token, passed as
`KOTLIN_TOOLCHAIN_MAVEN_CENTRAL_USERNAME` and `KOTLIN_TOOLCHAIN_MAVEN_CENTRAL_PASSWORD`).

## Cutting a release

1. `gh workflow run prepare-release.yml --repo meshtastic/kzstd` opens or updates the `chore(release): X.Y.Z` PR.
   It infers `X.Y.Z` from `changelog.d/`: Breaking or Removed entries bump for a break, Added or
   Deprecated for a feature, anything else a patch, and before 1.0 a break bumps the minor. The API
   dumps changed since the last tag are a floor, so a removed declaration always bumps for a break.
   `-f version=X.Y.Z` overrides it. It stamps `VERSION` and `settings.publishing.version` in `kzstd/module.yaml`, runs `scripts/changelog.sh cut X.Y.Z` and pushes
   branch `release/next`.
2. Review the PR: its changelog section is the GitHub Release body, verbatim.
3. Merge it. `release.yml` runs on the `CHANGELOG.md` change: it waits for green CI on the merge
   commit, runs every gate, publishes to Maven Central (`publishingMode: auto`), then tags and makes
   the GitHub Release.

Dispatching `release.yml` retries a release (`version` defaults to the newest in `CHANGELOG.md`);
`-f dry_run=true` runs every gate from any branch and tags, publishes and releases nothing. Pushing a
`vX.Y.Z` tag on `main` runs the same workflow. A PR opened without the release GitHub App starts no
checks: close and reopen it.

The daily Maven Central probe (`central-probe.yml`) fails while a GitHub Release from the last two weeks
is still not on repo1 six hours after it was made: check its deployment in the Central Portal, and
dispatch `release.yml` with `force_upload=true` if it failed or was dropped.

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
Release, which marks the upload for a re-run while repo1 catches up. If a step after
the upload fails, the job names the deployment: once repo1 serves the version, a
re-run skips the upload and finishes the tag and Release. If a deployment failed in
the Portal after the GitHub Release exists, re-run with `-f force_upload=true`.

A dry run signs with a throwaway key and runs the real `./kotlin publish mavenCentral`
against a local stand-in for the Portal, with credentials Central would refuse
(`rehearse`). It runs every gate, then fails listing each one a real release would
have stopped at.

## After releasing

`publishingMode` is `auto`: the upload waits until Central has validated and published
the deployment, and nothing can be taken back after that, which is why every gate runs first.

`repo1.maven.org` lags the Central Portal by 10 to 30 minutes. Downstream bumps wait
until `https://repo1.maven.org/maven2/org/meshtastic/kzstd-jvm/X.Y.Z/` resolves.
