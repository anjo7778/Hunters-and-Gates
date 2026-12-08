# Optional stock CityWorld parking package

This prepares a separate optional artifact for the bounded parking pilot already
described in `NATIVE_PARKING_ACCEPTANCE.md`. It does not change the active managed
release, pack lock, CurseForge manifest, Studio profile, existing world or normal
addon JAR. Source integration and loose development source-set acceptance do not
qualify this packaged artifact. No release or activation is authorized here.

## Artifact contract

The explicit `cityProviderJar` task produces
`huntersgates-city-provider-0.1.0-parking-pilot.1.jar`. It contains the two existing
authored `CityWorldProvider` classes and its exact supporting inventory, the existing Roads asphalt palette, package
metadata/notices and the following inert new-world resources:

- Preset: `huntersgates_city_provider:parking_pilot`.
- Settings: the same identifier in CityWorld's world-settings registry.
- An additive vanilla world-preset selector tag and the English preset label.

There are no test fixtures, controllers, mixins, commands, test startup handlers,
native dependency JARs or copied dependency assets in the package. The provider's
existing registration remains the sole adapter implementation; packaging creates
no new admission, country, property, clock, ticket or transport owner.

The combined Citylife source requires six exact provider classes: `CityWorldProvider`, its `TellusOrigin`, `CreationAdapter` and `PlanningAdapter` nested classes, `CityWorldFacilityReservations`, and `CityArchitectureIdentity`. The two interfaces contain no civilization implementation. The reservation helper validates the original native reservation file; the architecture helper contributes only when that separately selected profile is present. Their three Java source files participate in package provenance. Civilization, construction and architecture runtime modules remain separate source sets, excluded from this stock package. The package still rejects every unknown class, resource and dependency binary.

The production descriptor is restricted to stock CityWorld **7.3.1**, Roads
**2.0.0**, Minecraft **1.21.1**, NeoForge **21.1.259** and addon
**0.6.0-alpha.5**. It retains the declared optional Tellus **0.8.4** compatibility;
the current build and original accepted profile still verify all three exact
native dependency binaries from `addon/modern-city-dependencies.lock.json`.
This is not a Tellus-absence qualification. The preview descriptor retains its
separate explicit terrain-candidate range.

The provider retains its existing All Rights Reserved declaration and the
notices record the dependencies' declared licenses and source identities.
Dependency code and artwork remain external. Packaging and development pins do
not themselves establish release/distribution approval.

## Exact new-world settings

The production preset uses the stock `cityworld:city` codec, `made_with: 73`,
modern style, `cityworld:climate`, and vanilla terrain. Its Nether and End are
the same vanilla dimensions as the original parking acceptance preset.

The settings preserve every accepted parking parameter: schematics enabled,
32 maximum building floors, vanilla wild decoration, native shops disabled,
native beings/baddies/vagrants set to zero, vanilla terrain enabled, city
spacing 2048, two districts with zero variance, level range 12, maximum water
0.25, minimum near 0.6, and rivers disabled. The package does not select the
ordinary CityWorld default settings or `cityworld:hg_terrain`.

Only the namespace of the settings reference changes from the disposable test
resource to the stable provider resource. Existing test resources remain in the
test source set, unchanged and excluded from the artifact. Seed 9 is the seed
used by the original parking acceptance; no package check claims equivalent
native travel on every other seed. The preset adds an explicit new-world choice;
it neither selects that choice automatically nor adopts/migrates an old save.
Endpoint commissioning and access remain the existing explicit owner actions.

## Reproducible preparation and inspection

Run from a clean committed checkout with the existing exact dependencies fetched:

```sh
cd addon
./gradlew verifyCityProviderJar
```

The task prepares the separate JAR and runs `tools/city_provider_package.py`.
`cityProviderJar` can also be requested separately for assembly, but its bytes
must pass `verifyCityProviderJar` before they are considered a checked package.
Neither task is attached to normal `assemble`, `check`, a runtime launch or a
publisher. The original addon retains its existing 20-MiB limit and contents.

The package's independent bound is 256 KiB compressed, 512 KiB expanded, 128 KiB
per entry and 64 total ZIP entries. Only the exact declared classes/resources
are permitted; duplicate/case-aliased paths, links, archive prefixes/suffixes,
unknown files, embedded JARs, test classes, mixins, preview bytecode and changed
loader/worldgen policy fail inspection. ZIP entry timestamps are fixed and
Gradle orders files reproducibly. No wall-clock time or host paths enter the JAR.

Provenance records the exact Git revision/tree, hashes of committed package
inputs, original dependency pins and actual compiled class hashes. Preparation
rejects dirty, missing or changed source, changed dependency bytes and unknown
compiled output. Literal source version properties and effective Gradle version
properties must match the declared addon/Minecraft/NeoForge pins; duplicate or
ambiguous property spellings and command-line overrides cannot relabel a build.
Inspection reconstructs the expected provenance from the clean
checkout and compiled output, rather than trusting a manifest inside the JAR.
The report includes the complete artifact SHA-256 and explicitly says
`native_qualified: false` and `release_authorized: false`.

## Remaining delivery gates

The assembled artifact still needs a repeat-build byte comparison and actual
packaged native new-world creation, owner commissioning, paid travel and process
reopen with its stable preset, plus applicable absent/mismatched-provider and
Tellus-absence checks. The current loose-source acceptance remains distinct.
The explicit optional task and evidence contract for the packaged four-process
proof is documented in `PACKAGED_PARKING_ACCEPTANCE.md`. Implementing that
contract does not constitute a successful execution or qualify Tellus absence.

A later reviewed delivery change must supply an immutable artifact/source pin,
published-byte verification, a separate explicit managed profile/installation
root and its original transaction/rollback tests. Existing sole-addon,
legacy-profile, release, whole-source definition and 20-MiB checks must remain
intact. Full final-source acceptance, publication and separate activation are
still required. This preparation performs none of those actions.
