# Reviewed runtime delivery

Pack lock schema 3 can deliver the optional Phase 4 runtimes through the same
managed profile, verified cache, install receipt, and rollback transaction as the
existing pack. Schema 1 and schema 2 definitions remain supported. Implementing
schema 3 does not activate a new pack version or change the release pins.

## Definition and provenance

`mods` still contains only real CurseForge project/file pairs. The Lost Cities
and Minecraft Transit Railway therefore belong in `mods` and the CurseForge
manifest. The existing `first_party` list continues to identify the released
Hunters & Gates addon.

Schema 3 adds an explicit `external_runtime` list. It accepts only the reviewed
Automobility and Simple Planes records in `tools/packlib.py`, matching their exact
entries in `addon/dependencies.lock.json`. This includes upstream URLs, original
and installed hashes, byte sizes, optional runtime groups, and transformation
provenance. These records retain their project identities for dependency
deduplication; they do not invent CurseForge file IDs and do not appear in the
CurseForge manifest. Unknown artifacts, transformations, duplicate projects,
duplicate filenames, and changed runtime groups are rejected before download.

The reviewed optional groups remain `cities` for The Lost Cities and `transport`
for Automobility, MTR, and Simple Planes. Development classpaths merge the same
activated pins with the dependency lock and reject conflicting bytes or groups.
The existing absence profiles continue to filter those groups.

## Automobility transformation

The download is the exact upstream Automobility release, authenticated by its
original size and SHA-256. `tools/patch_automobility.py` moves only `EntityMixin`
from the common mixin list to the client list. The implementation independently
checks the reviewed upstream hash and preserves every other archive entry.
Delivery then checks the resulting size, SHA-256, and ZIP format against the
installed pin before accepting it into the cache or profile.

Original and transformed archives occupy distinct content-addressed cache
entries. A valid transformed cache entry still requires the complete reviewed
pin. A damaged transformed entry is rebuilt from a separately verified original;
an invalid original or unexpected output cannot be installed. The development
dependency downloader uses this same path. Consumers shipping the delivery
library must include both `packlib.py` and its `patch_automobility.py` companion.

## Installation and recovery

`all_mods` includes the external runtimes. Client sync installs the exact
resulting files with the existing side filtering, records the full external
runtime pins in `.mts-pack.json`, and verifies that those pins agree with the
managed file hashes before launch. The receipt remains schema 1 so old
transaction and ownership records can still be restored.

All runtime files participate in the existing transaction and verified backup.
Failed upgrades restore the previous files and receipt; rollback removes newly
introduced runtimes and restores the previous addon, dependencies, and loader.
Worlds, controls, loader-written settings, and neighboring profiles retain their
existing protection. A CurseForge-only import still cannot represent the GitHub
addon or these externally delivered runtimes.

## Verification

`tests/test_pack_runtime.py` exercises real transformation code with synthetic
archives, source and output corruption, reviewed cache reuse, malformed pins,
dependency merging, receipt validation, failed upgrades, and rollback. It also
requires the actual dependency lock to match the reviewed production records.
Synthetic fixtures are delivery regression tests, not Minecraft runtime evidence.

For a release candidate, derive the optional records from the dependency lock,
retain their runtime groups, and verify the actual locally pinned archives.
Publish or activate a new first-party addon only after the separate native,
rendered, persistence, and optional-dependency acceptance gates succeed.
