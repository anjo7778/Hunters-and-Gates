# Optional MCA Crime downed-state read bridge

This first-party bridge corrects one read query between two exact reviewed
archives. It leaves PlayerRevive responsible for bleeding, rescue, revival and
death, and leaves MCA Crime responsible for restraint and custody decisions.
It does not change managed pack pins, donor archives or native configuration.

## Reviewed boundary

| Mod | Version | Archive | Bytes | SHA-256 |
| --- | --- | --- | ---: | --- |
| MCA Crime | 0.7.9 | `mcacrime-0.7.9.jar` | 3455953 | `a6f39f95c9c937ee880dbab47bf3553509872f2c57d1e5844f5fba63b47bc8f3` |
| PlayerRevive | 2.1.3 | `PlayerRevive_NEOFORGE_v2.1.3_mc1.21.1.jar` | 5307904 | `1699b7e1767b6b41a1e7a40241c67de0d82432d3052a70e8d8f3ee3d3f9568fa` |

The inspected MCA Crime `PlayerReviveAdapter.probe()` seeks
`de.maxhenkel.playerrevive.api.PlayerReviveHelper.isBleeding(Player)`, then
`de.maxhenkel.playerrevive.api.IRevival.isBleeding()`. Neither exists in the
pinned PlayerRevive archive. Its capability fallback also references the older
Forge capability namespace. The original probe reports `ClassNotFoundException`
and the original adapter returns false.

The actual native read is
`team.creative.playerrevive.server.PlayerReviveServer.isBleeding(Player):boolean`.
That method calls `getBleeding`, which creates an attachment when absent.
The bridge therefore first checks `ServerPlayer.hasData` with the actual
`PlayerRevive.BLEEDING` attachment type. An unattached player returns false
without invoking the native reader. Existing state is read only on the server
thread. Other entities and unavailable bindings retain upstream behavior.

The optional `@Pseudo` mixin targets only:

```text
dev.otectus.mcacrime.compat.revive.PlayerReviveAdapter
downed(Lnet/minecraft/world/entity/LivingEntity;)Z
```

The pure Java `McaCrimeRevivePins` helper verifies version, archive name, size
and SHA-256 before the mixin can transform the target. The runtime reader
rechecks the same pins. Absent or changed archives stay inactive, including a
different archive carrying the same version. The early plugin does not load
Minecraft or PlayerRevive classes. For reviewed bytes, `require=1` keeps a
missing injection point visible as a load failure.

Injecting inside the adapter preserves `ReviveCompat`'s ordinary initialization
and `optionalAdaptersEnabled` gate. The original probe/status is untouched;
the bridge emits its own readiness message. A successful read does not mean
the original upstream probe has been repaired.

The observed native consumer is
`RestraintService.vulnerability(LivingEntity, CrimeWorldData)`. It combines the
downed query with its existing low-health condition. The bridge supplies only
that boolean input; it does not call the restraint transaction or write
custody data. Other low-health conditions can already permit a restraint, so
the original defect does not imply every downed player was unrestrainable.

## Native test scope

`McaCrimeReviveBridgeGameTests` adds three component tests:

- Exact archive acceptance and rejection of changed bytes with the same
  filename, version and size. Mutated controls use temporary copies.
- Absent-provider fallback and repeated reads of an actual unregistered
  `ServerPlayer` without creating its native bleeding attachment.
- Actual provider state established only through native `getBleeding`,
  `startBleeding` and `revive`. Repeated native, bridge and MCA Crime wrapper
  reads must match false, true, false and preserve native state.

The final test also calls the real restraint query using
`CrimeWorldData.get(server)`. It checks false and true at health above MCA
Crime's configured threshold, so a low-health fallback cannot hide a broken
bridge. It compares native player/bleeding snapshots, actual crime-data
serialization and the crime dirty flag across the query. The snapshots include
bleeding timers, progress, helper list, combat tracker, effects, health,
inventory, persistent data and native SLR rank/level.

Run the tests in both the provider-absent baseline and the exact HunterLife
candidate. The optional-adapter config must be enabled by normal native
initialization; tests do not rewrite it. A direct Java compile checks types but
does not establish mixin application or a successful native test run.

These are API component tests. They do not establish lethal-damage handling,
rescuer gameplay, timers across ticks, save/rejoin behavior, HunterLife rescue
ownership or the full relationship/custody lifecycle. Those remain separate
qualification gates. The separate [HunterLife gameplay adapter and native
lifecycle cases](HUNTERLIFE_GAMEPLAY_BRIDGE.md) now cover bounded lethal-damage,
companion rescue and custody actions under disclosed fixtures; their results
do not broaden what these three component tests prove. The original raw
failing HunterLife trial and historical MCA policy trial remain separate
evidence. Current qualification is recorded in the
[source-bound status matrix](SLR_GAMEPLAY_COMPATIBILITY_STATUS.md).
