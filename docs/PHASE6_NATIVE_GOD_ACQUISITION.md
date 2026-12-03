# Phase 6 authentic native God acquisition

The genuine acquisition proof is a separate required native run:

```sh
cd addon
./gradlew --no-daemon -PfullPackRuntime=true runGodAcquisitionGameTest
```

`NativeSocietyGodAcquisitionGameTests` generates exactly one required test,
`huntersgates:god_native_acquisition`, only when the named run supplies
`huntersgates.godAcquisition=true`. The run uses
`addon/build/gametest-god-acquisition`, deletes that disposable directory before
every launch, creates a new preparation UUID, and copies only hash-verified
pack overrides. It refuses optional candidate dependencies or an absent
Hunter Society runtime. Ordinary GameTest registration, full-suite execution
and diagnostic filter behavior remain unchanged.

The test-only registry filter requires that exact generated identity and one
required test. Missing discovery, zero selected tests, duplicate registration,
a different diagnostic filter, or a consumed ledger fails. The fixture never
resets an existing Aegis lineage. This separation is necessary because the
ordinary controlled Aegis custody test legitimately consumes the one-world
lineage in its own test world.

## What the positive path must prove

1. A real survival `ServerPlayer` is registered with a live native game-protocol
   connection. The native server loop drives its complete player ticks.
2. Expansion's public `GateOpener.openAt` opens
   `slrdungeons:the_absolute_being` at its real God threat. The normal Expansion
   rank policy and Hunter Society solo-power snapshot must accept the player.
   Opening the real confirmation must leave generation and raid entry pending;
   the actual Solo action then commits that original gate.
3. Native preparation and generation create the S-carrier dimension instance,
   participant binding, authored rooms, encounters and markers. The original
   upper-deposit observer must independently create the complete God receipt
   and physical-placement witness. The fixture never reserves a receipt.
4. The fixture moves its entrant into the actual generated lair and loads at
   most sixteen of that room's chunks. The pinned runtime uses player entry
   for encounters with explicit trigger bounds; the original God encounter
   has none and instead uses its loaded marker chunks. No trigger is added.
   Ordinary native runtime ticks
   must activate the original boss encounter and spawn the exact original
   `slrdungeons:that_which_made_them` body. Its real instance, encounter and
   marker metadata, tracked identity and full native health are checked before
   any attack. A passive join observer requires that exact object to originate
   from `DungeonMobLevelAdapter.spawnExact`. The native loaded-marker path may
   legitimately activate before the fixture first reads the encounter; it
   never calls an activation setter.
5. One actual netherite `Player.attack` must first demonstrate the donor's
   existing God-dominion protection: an uncanceled attack event, no incoming
   damage event, unchanged boss health and no discovery. The fixture then
   equips the original registered `slrdungeons:divine_blade`, a controlled
   entrant prerequisite recognized by the native `wieldsDivineBlade` check.
   If the native Divine Altar window is open, the fixture waits for the real
   protection predicate to report `REFUSED` before the negative attack; it does
   not alter any timer, window or boss flag.
   Actual `Player.attack` calls, with ordinary native reach and line of sight,
   must produce positive post-mitigation health damage. A passive stack-trace
   observer binds that damage to the native attack call. The unmodified boss
   must die through exactly one real player-attributed death event and one
   actual drops event. No fixture sets its health, disables its AI, adds boss
   tags, invokes a private discovery method, or requests a reward.
6. The original native core `ItemEntity` must enter the real level and pass
   through normal inventory pickup after its native delay. Its saved world
   identity, original finder, token, instance, encounter and marker must agree
   with the actual discovery ledger.
7. The independent crystal and treasure receipts must record their actual
   native outcomes exactly once. `NONE` is a valid observed outcome. RNG, the
   native instance seed and the roll input are never replaced to obtain a
   preferred rare drop.

## Controlled setup and limits

The disposable entrant uses the same explicit level-350/stat-3000 setup as the
accepted upper-gate entry probe. Expansion's public licence helper grants only
the native S licence ceiling; God is a gate threat, not a new human licence.
The entrant has the vanilla invulnerable ability. The initial fixture netherite
sword proves the real ordinary-melee refusal; the native Divine Blade is then
explicitly provisioned as the donor's existing combat prerequisite. The test
does not claim to earn that blade. It records the exact item ID and the native
solo-power value and requirement. The default `GOD_INVINCIBLE` rule remains
enabled throughout combat and discovery.
The boss retains its original health, armor, AI and reward data. This proves
the acquisition path, not combat balance, natural character progression or a
fair-difficulty God clear. Fixture navigation moves only the player and does
not alter generated dungeon blocks or encounter state.

As in the native gate journeys, GameTest's flat world lacks secondary dimension
stems, so the fixture decodes the shipped S-dimension JSON and uses Minecraft's
actual secondary-level constructor. Reflection is limited to the existing
Minecraft test-world and connection setup machinery. Public native gate APIs
and production observers own admission, generation, combat and discovery.

## Persistence and replay

The actually picked-up inventory is compressed to disk and reloaded through
the native inventory deserializer. Production `DimensionDataStorage.save`
writes the discovery, crystal, treasure and deposit ledgers. After the native
IO worker finishes, their original production files are read back, passed
through their real NBT loaders, and installed as the active authority. The
reloaded original inventory core must still authenticate against that restored
lineage, and both exceptional outcomes must be unavailable for another roll.

Only after this positive acquisition and disk reload does the fixture perform
a negative retry control: it re-delivers the captured original death/drop
events to the public discovery listeners, repeats delivery of the same drop
event, and attempts another real attack on the dead original boss. There is
no new body or forged provenance. The exact core count, discovery identity,
native event counts and both immutable exceptional receipts must remain
unchanged. This is explicit event-redelivery coverage, not a claim about an
abrupt process crash or a second complete God raid.

## Required evidence and source acceptance

After a completed run, from the repository root:

```sh
python tools/verify_god_acquisition.py --source "$(git rev-parse HEAD)" \
  --output test-results/powers/god-acquisition
```

The verifier requires exactly one successful XML case with the fixed native
identity and structure. Failed, skipped, duplicate, missing or extra tests
fail. It also requires all actual provenance, damage, pickup, persistence and
retry observations, the fresh-world UUID, and SHA-256 matches for the original
compressed inventory and four production SavedData files. It retains those
bounded original files alongside the XML and source-bound result; it does not
copy worlds or dependency JARs. Preparation runs after main classes,
`compileGameTestJava` and `processGameTestResources`; it binds the selected
main/test sources, resources and exact compiled class hashes to the fresh
world UUID. Final verification rehashes those current files and retains the
original manifest. A changed or missing source/class file fails.

The CLI additionally requires the requested exact Git commit and rejects
staged, unstaged or untracked source/acceptance changes. Its lower-level
`verify_run` function remains available for explicitly uncommitted local
diagnostics and does not claim a committed source identity.

Both ordinary `powers.yml` source acceptance and the Linux Phase 6 preflight
run this separate test and verifier as mandatory steps. The existing controlled
Curios activation/custody probe still reports `live_discovery=false`; it is
independent evidence and is not relabeled as this acquisition proof.

## Completed native acquisition checkpoint

The v11 fresh-world run completed with exactly one required successful test
and process exit 0. Its original boss began at 5,672.80 health. Forty-six
actual attack attempts included the mandatory ordinary-netherite refusal;
36 attempts produced positive native post-mitigation damage. The test observed
one real death event, one real drops event, an original core `ItemEntity`
joining the level, and actual pickup of that core. Both independent rare
outcomes were `NONE`; each was persisted once and remained unavailable after
the disk reload and negative retry controls. The sequence took 940 native
ticks and explicitly loaded nine original boss-room chunks.

Original XML, observation JSON, compressed inventory, four production
SavedData files, log, selected source/class manifest and native-launch class
manifest are retained under `docs/evidence/phase6-native-god-acquisition-v11/`.
All 2,456 selected source/resource hashes were checked against compiled
checkpoint `5dee938926b8cdad729f57f4684826698c27ea73`; all 2,273 selected
compiled-class hashes agree with the independent native-launch snapshot.
The result explicitly makes no claim that subsequent Phase 4 source edits
were part of this v11 run. Final combined-source acceptance uses the mandatory
fresh run and clean-source verifier in the normal workflows.
