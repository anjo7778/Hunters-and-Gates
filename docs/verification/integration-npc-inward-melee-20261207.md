# Original NPC melee stance and native altar placement

The local original acquisition built from
`43499a8415329fc73ab9a2260f75464ecaa4f7ed` failed its unchanged 10,000-tick
combat limit. Its world and logs are retained under `native-attempts/43499a8` in
the integration workspace. The diagnostic receipt says `source_commit: local`
because the environment did not supply a source identifier; the retained source
and compiled manifests and frozen checkout identify this attempt. This is a
failed native result, not integration acceptance.

## Observed final obstruction

The original ground-route receipt records lair bounds `[4012,96,4176]` through
`[4042,109,4206]`, no unready original altar sets, 112 completed transitions and
zero invalidations. Its final plan at combat tick 9,993 reports one ready altar,
685 expanded nodes, 709 retained nodes and the unchanged 8,192-edge limit.
The final native boss health is 511.50574 of 5683.44 after 99 submitted NPC
attacks. The earlier recovery rejection is historical; native movement resumed
and it is not evidence of a final recovery deadlock.

The saved native entity region
`world/dimensions/sololeveling/dungeon_dimension_s/entities/r.7.8.mca` has SHA-256
`9d2b9645dbabb630e5ab0396cc8cf408a936e751b8c72b0563756f65eac97d27`.
It contains the exact original boss
`bafe0105-50eb-4065-ab1a-8cfc0583cb2c`, bound to original instance
`1aa4be32-8d8b-4484-b6c7-c03488d4609d`, and its remaining native altar registry
entry at `[4047.5,97,4194.5]`. The matching original Interaction
`a06016bb-dcf2-477e-847b-8fc4e8727465` remains at that position, has native width
`1.2999999523162842`, and names the same boss in its native owner tag.

That altar's nearest X face is approximately 4046.85. Even ignoring all other
collision and ray obstructions, a normal player body wholly inside the original
room can put its eye X no farther than approximately 4042.70. The horizontal
gap is therefore at least 4.15 blocks, exceeding the unchanged three-block reach.
No search priority or additional search budget can make this final altar
reachable under the original room and reach requirements.

Inspection of the pinned `slrdungeons-0.34.1-beta.jar` explains how this can arise:
`DivineAltars.spawnSet` uses the boss's current block position, with four preferred
diagonal offsets of seven blocks. `findSpot` searches within a horizontal radius
of three and four vertical blocks, then tries a nearby fallback.
`reachableSpot` checks actual loaded support, open space, boss separation and
collider sight. It does not check this fixture's original lair boundary.
The saved world proves the final geometric obstruction; it does not retain the
boss's exact position when this altar was raised or prove every intervening
movement that led there.

## Scoped preventive change

The existing melee search still builds the same guarded 24-by-eight candidate
pairs. Selection now prefers the smallest combined horizontal squared distance
of the NPC and player to the authored room center, with the previous distance
from the current player as its tie-breaker. Height is excluded from the center
score so the change does not favor elevated candidates. Equal scores retain the
existing candidate order.

This makes an ordinary inward melee stance the fixture's preference instead of
following the most recently approached altar toward the edge. It is a preventive
combat tactic whose sufficiency must be demonstrated by the original native
case. It cannot repair an altar that has already been raised outside reach.
Native AI and altar placement remain authoritative. The candidate set, four-block
player motion, original room, native collision and pickable checks, actual helper
admission, line of sight, reach, attack cadence, target identity and all search,
ticket, combat and custody limits remain unchanged.

## Verification and remaining gate

The existing 83 focused strict-reader controls for altar ground routes, defense,
acquisition evidence, entrant approaches, cadence and detours pass, as does
`git diff --check`. They do not execute this Java stance selection. No synthetic native success or
additional acquisition case is supplied. Java compilation and the complete
original fresh-world acquisition on this correction remain required; a further
native failure must be diagnosed from its own retained evidence.
