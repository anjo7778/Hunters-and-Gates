# Publishing powers to Test Studio

Hunters & Gates uses two update paths. Studio's launcher updates the Windows
application from its private releases. Studio's **Get latest build** synchronizes
the public pack definition at one exact `main` commit. Ordinary addon releases do
not require a new Studio executable once the installed Studio understands the
pack's lock schema.

## Produce an immutable addon release

1. Change `addon/gradle.properties` to a new addon version whenever production
   code changes. Never replace the bytes of an existing published version.
2. Run the pack tests and the full addon build/GameTests. Review the source change
   and merge it to `main` while the pack can still reference its previous release.
3. Create `release/huntersgates-v<mod_version>` from that reviewed source. The
   powers workflow validates the branch name, builds the addon, and requires
   successful unit and native test evidence for the exact source commit.
4. The publication job checks that its source tree matches current `main`, verifies
   the exact build artifact, and creates a draft prerelease on its source commit.
   It uploads only the addon JAR and `SHA256SUMS`, checks GitHub's uploaded asset
   hashes and sizes, then publishes. Its log prints the complete `first_party` pin.

Only the publication job receives repository write permission. Pull-request and
ordinary build jobs cannot publish. An existing published release or differently
targeted tag is never overwritten. A matching draft interrupted during upload can
resume after its existing assets are verified.

## Activate the tested pack

After the release download is available, update the pack definition:

- Set `pack.lock.json` to schema `2` and include a `first_party` list containing
  the published `huntersgates` pin. The repository, version, tag, filename, URL,
  SHA-256, size and side must agree.
- Keep CurseForge dependencies in `mods` and list the same project/file pairs in
  `manifest.json`. The first-party addon is not a CurseForge manifest entry.
- Update the pack version in `manifest.json`. Keep configuration override hashes
  synchronized with their actual bytes.
- Run the dedicated-server compatibility workflow. It installs both the pinned
  third-party dependencies and the released addon, so it checks the distributable
  JAR rather than only the source development environment.
- Merge the passing pack definition to `main`. Studio captures that commit once
  and downloads its exact definition before synchronizing the profile.

Studio **0.5.1 or newer** is required for schema 2. Publish that Studio application
update before activating a schema-2 pack. Older Studio versions reject the new
schema without partially installing it.

## Installation, updates and recovery

The first-party JAR comes from the fixed `anjo7778/Hunters-and-Gates` release path.
Studio checks its size, SHA-256 and sole NeoForge mod identity/version before
caching or installation. It performs those identity checks again on cache hits.
Release assets remain available independently of Actions artifact retention.

The addon and its dependencies share one ownership record and update transaction.
Downloads and validation finish before managed files change. Backups cover every
managed file changed or removed by the transaction. Rollback is journaled so an
interruption can restore a coherent installed pack before another launch.

World saves, launcher accounts and personal controls are outside the pack's
managed-file set. Manually changed managed files and unmanaged mod conflicts are
reported instead of being overwritten. A successful rollback pauses Studio's
automatic synchronization until it is re-enabled.

The canonical pack implementation is `tools/packlib.py`; Studio ships the same
library as `packlib.py`. Changes to the delivery protocol require both copies and
their tests to agree. Adding a new compatible power release only changes the
published addon and the pack pin.

## Verification boundaries

The powers workflow tests rules and native Minecraft behavior. The compatibility
workflow tests the actual distributed pack's server boot, tick, save and shutdown.
Studio's Windows workflow tests its controls and builds/health-checks the packaged
application. Client graphics, camera, physical combat input and custom player
appearance remain separate Minecraft playtests; publication does not certify them.
