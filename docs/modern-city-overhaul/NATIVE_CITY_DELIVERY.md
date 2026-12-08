# Optional native CityWorld parking delivery preparation

This adds source and integrity controls for a **separate optional profile**. It
does not activate that profile, change the legacy pack, publish assets, migrate
worlds, or qualify the packaged game. No installable native definition is
included until the real paired releases exist and have been independently
verified. Before a complete committed definition exists, the new workflow
reports published-byte Windows qualification as **unexecuted**.

## Shared installer owner

`tools/packlib.py`, `native_city_profile.py` and `city_provider_inspector.py` are
byte-for-byte copies of the tested Minecraft Test Studio 0.5.5 backend at
`f5ba0d115e5a9aa41b4c22b9b17ca6a988ce9eac`, tree
`b6c2c105357f7e550877133872b380f9225e34fc`. The unchanged Automobility patch helper
is also bound by `tools/studio-delivery-source.json`. The new definition helper
checks those exact SHA-256 and Git blob identities before staging or actual
delivery. The consumer accepts either the exact historical two-class contract or
the reviewed six-class contract through its independently pinned source/class
receipt; mixed or partial lineages are rejected. It adapts Studio's bounded Git tree/blob definition reader without
duplicating the install, ownership, backup, repair or recovery transaction code.

Legacy remains the default profile, with its original instance, cache and
20 MiB sole-addon gate. Existing food/currency policies are retained exactly;
they are not added to the native profile unless present in the qualified
ordinary source lock. The current accepted parking composition contains
neither. Original transport-only test fixtures explicitly select their two
transport projects so mirroring the shared Studio library does not broaden
those fixtures.

The optional profile has a closed identity:

| Boundary | Exact identity |
| --- | --- |
| Profile | `native-city-parking` |
| Definition subtree | `profiles/native-city-parking` |
| Studio transaction root | `modpacks/hunters-and-gates-native-city-parking` |
| Shared Prism instance | `MTS-Hunters-and-Gates-Native-City-Parking` |
| World preset | `huntersgates_city_provider:parking_pilot` |
| Initial addon/provider | `0.6.0-alpha.5` / `0.1.0-parking-pilot.1` |

The preset is for an explicitly selected **new world**. It contains the exact
accepted stock CityWorld settings, including 32 maximum building floors and
vanilla Nether/End. The terrain-patched preview is a different, excluded
composition. Tellus 0.8.4 remains required in this initial qualified
composition even though the provider's mod descriptor makes its linkage
optional. No Tellus-absence qualification is implied.

## Definition staging from actual publication

The generator downloads the fixed provider `release.json`, both original JARs
and both original `SHA256SUMS` files. It checks their bytes, sizes, canonical
receipt, complete provider inventory and original nested Wukong component.
The publisher's read-only verifier independently checks the released
prereleases, direct tag commits, source trees, uploaded asset inventories and
API digests. A version, filename or candidate JAR cannot authorize its own
source identity.

The generator then reads the original `manifest.json`, `pack.lock.json`,
`addon/dependencies.lock.json`, `addon/modern-city-dependencies.lock.json`,
provider source inputs and declared override bytes from Git at the published
pair's exact source commit/tree. It merges the original ordinary pack and
addon dependencies, rejecting conflicts and excluding only Lost Cities as in
the packaged native proof. The current union is 12 CurseForge ordinary mods,
the two separately reviewed external transport runtimes, the three exact
native dependencies, the addon and the provider: 19 installed artifacts.
Original config overrides are preserved byte for byte.

CityWorld and Roads retain their real CurseForge identities. Tellus retains
its Modrinth project `tTcL5uOD` and version `RW0TPkvS`; no CurseForge identifiers
are invented. All three belong to the separate `native_runtime` field. The
original `first_party` list still contains exactly one addon, and the provider
has its own independently source-bound `city_provider` field. No native
dependency is silently inserted into the legacy definition.

Once the real assets are published, an authorized maintainer can prepare a
reviewable candidate outside the checkout:

```sh
python tools/native_city_definition.py stage \
  --source-sha <exact-clean-helper-commit> \
  --output <new-directory-outside-the-checkout>
```

`GH_TOKEN` supplies the existing read-only GitHub API client. This command
cannot publish, install, overwrite a candidate, or write an active repository
definition. It retains the actual publication files and a staging receipt.
The staged `profiles/native-city-parking` files can subsequently be reviewed
and committed through the normal repository workflow. There are no placeholder
hashes or generated `.mts-definition.json` receipts for uncommitted candidates.

The paired provider release workflow also runs this exact staging command in a
separate read-only job after successful publication. Its retained candidate
includes the actual five published files and the original staging receipt.
It does not commit the definition or install it. A staging failure can be
investigated and retried without invoking the immutable publisher again.

Studio and the Windows checker fetch only the committed native manifest, lock
and declared overrides through immutable Git trees/blobs. Limits remain
2 MiB/file, 32 MiB total, 3,000 tree/file entries and 3 MiB/API response. The
whole source ZIP is never downloaded for installation. Duplicate paths,
symlinks, oversized entries, changed Git blob hashes and incomplete caches
remain errors. The fetched definition receipt binds the exact profile path,
definition commit and every selected file hash.

## Separate actual Windows delivery proof

`.github/workflows/native-city-delivery.yml` leaves the existing published
legacy delivery workflow unchanged. Source controls always run. A partial
committed native definition fails; an absent definition is explicitly
unexecuted. A complete committed definition enables the separate Windows job.

That job starts with a fresh native cache and downloads actual released and
upstream dependency bytes. It independently reacquires the published pair and
reconstructs the full expected definition from the original source before
calling the shared Studio transaction owner. It tests these distinct outcomes:

1. First installation verifies every installed/cached JAR, loader, immutable
   definition, source pair and separate root/instance.
2. First-install rollback retains the original **“No earlier installed pack
   version”** refusal and leaves all actual owner files unchanged.
3. Removing only the disposable installed provider blocks the original Studio
   launch guard. Synchronization repairs it from the verified native cache.
4. Rolling back that same-release repair restores the exact earlier missing
   provider checkpoint, including its original owner metadata; launch remains
   denied. A new repair restores the valid pair.
5. A distinct Python child performs another ordinary same-release repair. A
   test host wrapper calls the original atomic loader write exactly once, then
   records the real pending journal and exits with code 91 after that durable
   return and before ownership commit. The parent requires the actual exit,
   child/parent identity, unchanged source, original journal hashes and exact
   intermediate files. The unmodified shared recovery restores the actual
   earlier checkpoint; a final cached repair restores the valid installation.

Disposable physical world markers, personal options, runtime-owned settings,
legacy cache/backups/instance, two other project instances and launcher files
must remain byte-identical throughout. They demonstrate file preservation,
not Minecraft world execution or migration. The checker does not launch a
game or change the native journey acceptance bounds.

The report calls this **first install and same-release repair**. Genuine
later-version upgrade remains unexecuted until a distinct prior native release
exists. Synthetic unit fixtures cannot produce the actual Windows report: the
entry point requires Windows, a complete immutable committed definition, clean
source, actual fixed-URL downloads, independent publication verification and
the distinct child exit. The 20-minute delivery job has an internal 17-minute
budget and a bounded 90-second interruption child.

Retained evidence includes source and Studio identities, all publication
assets, exact network byte hashes, original definition blobs, every phase's
owner/preservation snapshot, the real child log and pending-cut receipt,
original transaction metadata, and final ownership/loader files. Failures are
retained as failures. Actual packaged four-process Minecraft qualification,
release publication, committed profile activation and this Windows
published-byte run are separate remaining gates; source tests do not satisfy
them.
