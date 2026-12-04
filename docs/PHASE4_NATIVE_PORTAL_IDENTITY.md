# Phase 4 native portal identity boundary

Source correction: `a760528088c0f1a054db5c3661fc0b33b276f093`.

The pinned native initial escape selector accepted any living, non-Hunter,
non-responder Solo Leveling Mob up to ten entity ticks old within its 18-block
area. Native entrances and return portals are Mob entities too. The original
native deadline fixture measured nine selected bodies when a fresh Portal1
stood beside the eight monsters actually produced by the native expiry owner.
That original counterexample remains in
[`phase4-native-gate-lifecycle-young-gate-collision.log.gz`](evidence/phase4-native-gate-lifecycle-young-gate-collision.log.gz).

## Correction

The compatibility boundary now uses the public native
`GuildGateHelper.PORTAL_TAG` (`minecraft:portals`). The pinned tag includes
`portal_1`, `datapack_gate`, `portal_12` and the other native entrance, job-change
and spawner portals. `isDeployableGate` is deliberately narrower and excludes
return portals, so it is not used as the monster identity predicate.

[`MonsterGateBreakMixin`](../addon/src/main/java/com/huntersandgates/society/mixin/MonsterGateBreakMixin.java)
excludes only native portal-tagged entities from the existing candidate and
loaded-descendant result. Its native `isEscapedTagged` guard also prevents an
already-tagged portal from being rediscovered as an incident or retained as a
combat target. The same identity check in
[`NativeMonsterGateBridge`](../addon/src/main/java/com/huntersandgates/monster/NativeMonsterGateBridge.java)
keeps old tagged portals out of addon observation, adoption and stale-body
rejection. Native portal data remains intact. The change does not delete or
resolve ambiguous historical ledger members.

Native lifetime, chance, monster production, incident identity, response,
combat and dungeon entry/return owners remain responsible for their existing
behavior. There is no namespace prefix rule, replacement spawn routine or
synthetic death.

## Focused native proof

The original full log, native XML, all 59 JUnit XML files, source hashes and
pinned runtime hashes are retained in
[`phase4-native-portal-identity-a760528.json`](evidence/phase4-native-portal-identity-a760528.json).
The successful frozen source exactly matches the source commit above.

- **381 Java tests pass**, with zero failures, errors or skipped tests; client
  and native fixture compilation succeeds.
- **Four selected native cases pass out of 564 discovered cases**: saved native
  expiry, neighboring portal identity, terminal road navigation, and native
  red-gate entry/lock/completion/return. This is a focused run.
- The neighboring-gate case runs the real saved-age expiry owner. In two actual
  entity ticks it produces exactly eight living native monsters, one native
  incident and one operation. The addon records precisely those eight UUIDs.
- Young native Portal1, valid native DatapackGate and native Portal12 controls
  are placed within the original selector area. The datapack control is
  initialized and bound to shipped content before admission. All three remain
  alive and lack escape provenance tags.
- A fourth live Portal12 enters through the actual server join event with an
  existing native escape tag and a distinct fixture-owned incident UUID. Native
  and addon observation leave its identity, position and persistent data intact.
  The actual native persisted-body and combat predicates reject that portal and
  still accept all eight monsters. Actual native rediscovery creates no portal
  incident, operation or ecology member, and preserves the real outbreak.

## Natural-spawn boundary

The overlap is permitted by the inspected native spawn preconditions; the
fixture does not claim to have observed a random natural coincidence. The
upstream `GateSpawnerUtil` checks dry/sturdy terrain within a square around a
player but does not enforce entrance spacing. Expansion `GateSeeding` checks
distance from the player and a nearby datapack-gate count. Its `SiteClaims`
check protects occupied dungeon volumes and other registered structures, not
gate entrance entities. An unopened legacy gate therefore need not exclude a
fresh entrance from the original 18-block candidate area.

The complete native suite, optional-runtime gates and normal rendered journeys
remain separate acceptance checks. This proof does not replace them.
