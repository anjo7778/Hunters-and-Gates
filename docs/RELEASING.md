# Publishing powers to Test Studio

Hunters & Gates uses two update paths. Studio's launcher updates the Windows
application from its published releases. Studio's **Get latest build** synchronizes
the public pack definition at one exact `main` commit. Ordinary addon releases do
not require a new Studio executable once the installed Studio understands the
pack's lock schema.

## Publish a verified addon version

1. Change `addon/gradle.properties` to a new addon version whenever production
   code changes. Never replace the bytes of an existing published version.
2. Run the pack tests, full addon build/GameTests and rendered-client check. Review the source change
   and merge it to `main` while the pack can still reference its previous release.
3. Create `release/huntersgates-v<mod_version>` from that reviewed source. The
   powers workflow validates the branch name, builds the addon, and requires
   successful unit, native, rendered-client, original-staff and city-regression jobs for the exact
   source commit. The city gate includes native tests with Lost Cities, rendered
   city save/rejoin, both independent generation-order seeds and the city-disabled
   diagnostic control. The modern gate independently requires the complete native
   transport suite and absence runs, rendered paid/private-aircraft journeys, a
   natural coastal ferry return, and both full-height modern generation-order
   comparisons. Retain the current tournament and monster-society evidence gates
   when integrating a new source; a Phase 4 release cannot omit concurrent main
   features. Food and currency are also required reusable gates: native food
   present/absent profiles, bank with/without Society, bank with real Phase 4
   transport/city services, the complete legacy wallet profile with Lightman
   installed, and rendered native currency selection/purchase/rejoin.
4. The publication job checks that its source tree matches current `main`, verifies
   the exact build artifact, and creates a draft prerelease on its source commit.
   It uploads only the addon JAR and `SHA256SUMS`, checks GitHub's uploaded asset
   hashes and sizes, then publishes. Its log prints the complete `first_party` pin.

Only the publication job receives repository write permission. Pull-request and
ordinary build jobs cannot publish. An existing published release or differently
targeted tag is never overwritten. A matching draft interrupted during upload can
resume after its existing assets are verified.

The workflow refuses to replace an existing version. This is a publication rule;
it does not depend on GitHub marking a prerelease as immutable. The pack verifies
the pinned download's exact bytes independently.

## Activate the tested pack

After the release download is available, update the pack definition:

- Set `pack.lock.json` to schema `2`, or schema `3` when including the reviewed
  external city/transport runtimes, and include a `first_party` list containing
  the published `huntersgates` pin. The repository, version, tag, filename, URL,
  SHA-256, size and side must agree.
- Keep CurseForge dependencies in `mods` and list the same project/file pairs in
  `manifest.json`. The first-party addon is not a CurseForge manifest entry.
- For schema 3, retain `runtimeGroup` on the city/transport dependencies and add
  the exact reviewed Automobility and Simple Planes pins to `external_runtime`.
  See [runtime delivery](PACK_RUNTIME_DELIVERY.md) for source/output hash checks.
  These externally delivered records have no invented CurseForge file IDs.
- Update the pack version in `manifest.json`. Keep configuration override hashes
  synchronized with their actual bytes.
- Run the dedicated-server compatibility workflow. It installs both the pinned
  third-party dependencies and the released addon, so it checks the distributable
  JAR. Its first JVM writes and queries a unique vanilla command-storage witness,
  ticks for fifteen seconds, saves and stops cleanly. A second JVM opens the same
  installed directory and world, queries the saved witness without rewriting it,
  then ticks, saves and stops again. Both passes retain the original per-process
  timeout (240 seconds by default). The gate requires matching saved `level.dat`
  and command-storage hashes immediately before reopening, actual native query
  and save-success replies, and zero exit codes. Its receipt retains both console
  log hashes, exact public pins, definition and tool hashes, installer, Java binary
  and launcher-argument hashes. These disposable files never use a player's world.
- Require the Windows delivery smoke to pass installation, update, rollback,
  resynchronization and repair while preserving saves and personal settings.
- Merge the passing pack definition to `main`. Studio captures that commit once
  and downloads its exact definition before synchronizing the profile.

Studio **0.5.1 or newer** is required for schema 2. Publish that Studio application
update before activating a schema-2 pack. Older Studio versions reject the new
schema without partially installing it.

Schema 3 requires **Studio 0.5.2 or newer**, including the updated delivery
library, schema-3 definition validation, and bundled `patch_automobility.py`.
[Studio 0.5.2](https://github.com/anjo7778/Minecraft-Test-Studio/releases/tag/v0.5.2)
is published from commit `597ce243ebad10f3e7d4a1bfc654cb1532f4e937`. Its
[exact publication workflow](https://github.com/anjo7778/Minecraft-Test-Studio/actions/runs/46810724607)
passed the Windows regressions, Tk smoke, and packaged application's self-test,
including helper availability. Studio 0.5.1 supports schemas 1 and 2; updating
this repository alone does not update an installed executable's bundled library.

The combined alpha.4 food/Credits pack requires **Studio 0.5.3 or newer** for its
reviewed food identities and native currency configuration handling. Its prepared
26-artifact definition remains inactive until public addon bytes are authenticated
and the server reopen and Windows delivery gates pass on that complete definition.

Studio installs `MTS-Hunters-and-Gates` under the
approved shared Prism instances folder, such as `E:\Minecraft`. Its project
cache and backups remain under `<Studio data>/modpacks/hunters-and-gates/`.
An older isolated profile is migrated only by an explicit synchronization after
Minecraft and Prism are closed. Pack releases do not require another Studio
executable when its delivery protocol remains compatible.

## Installation, updates and recovery

The first-party JAR comes from the fixed `anjo7778/Hunters-and-Gates` release path.
Studio checks its size, SHA-256 and sole NeoForge mod identity/version before
caching or installation. It performs those identity checks again on cache hits.
Release assets remain available independently of Actions artifact retention.

The publication JAR inspector accepts the exact reviewed NeoForge Mixin
declarations for the common and client adapters, conditional Society adapter
(`requiredMods = ["hunter_society"]`), Lost Cities adapter and optional client-only
SLS icons. The Lost Cities and SLS configurations must match their approved
definitions, owned classes and metadata. Unknown configurations, extra metadata
fields, duplicate declarations, changed dependency conditions and donor classes
remain rejected. Studio's separate archive validation checks the
sole mod identity and version; these declarations do not change its validator.
The installed pack continues to use the existing schema-2 JAR delivery.

The Sans release also carries the separately attributed native Wukong staff
component. Its exact runtime JAR is registered once through NeoForge Jar-in-Jar;
the complete corresponding-source JAR is stored separately under
`META-INF/sources` and is not loaded as a mod. The release inspector requires both
archives, the exact component coordinate and version, the original license and
notices, the closed staff-only class inventory and every pinned resource. The
release receipt binds both component hashes to the enclosing addon hash. An
unrelated nested JAR, extra class, changed asset or missing source companion
fails publication. This packaging retains one outer addon pin and needs no
Studio delivery-protocol change.

The provider has its own fixed dependency lock containing the two reviewed
Epic Fight and GeckoLib artifacts. Activating an addon release changes the pack
pin without changing that corresponding-source rebuild kit. The reusable
original-staff acceptance job runs its actual dedicated-server and graphical
tests and is a required publication dependency. Root addon tasks use explicit
paths such as `:runClientSmoke`; the provider's separate tests do not replace the
complete addon gameplay checks.

The addon and its dependencies share one ownership record and update transaction.
Downloads and validation finish before managed files change. Backups cover every
managed file changed or removed by the transaction. Rollback is journaled so an
interruption can restore a coherent installed pack before another launch.

World saves, launcher accounts and personal controls are outside the pack's
managed-file set. Manually changed managed files and unmanaged mod conflicts are
reported instead of being overwritten. A successful rollback pauses Studio's
automatic synchronization until it is re-enabled.

The four loader-owned settings (`fml.toml` and the three `neoforge-*.toml`
files in `config/`) are initial defaults. NeoForge's subsequent rewrites are
preserved during updates and rollback; other managed configurations stay strict.

The canonical pack implementation is `tools/packlib.py`; Studio ships the same
library as `packlib.py`, with `tools/patch_automobility.py` shipped alongside it
as `patch_automobility.py`. Changes to the delivery protocol require both copies,
the companion module, and their tests to agree. Adding a new compatible power release only changes the
published addon and the pack pin.

## Verification boundaries

The powers workflow tests rules, native Minecraft behavior and a disposable
rendered singleplayer client. The compatibility
workflow tests the actual distributed pack's two server boots, ticking, saving,
clean shutdown and native persistence in the same installed world.
Studio's Windows workflow tests its controls and builds/health-checks the packaged
application. Captured frames and synthetic native keybinding checks establish
specific rendering and networking behavior. Camera quality, physical combat input
and custom player appearance remain separate Minecraft playtests.
