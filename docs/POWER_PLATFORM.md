# Data-driven power platform

The platform is published in the active `0.3.0-alpha.1` pack. The combined
`0.4.0-alpha.1` source candidate adds native hunter growth and custom-power combat;
it requires its own final runtime/client gates before pack promotion.

The seven existing player skills now execute definitions from
`addon/src/main/resources/data/huntersgates/powers/catalog.json`. Stable family,
ability and native skill names preserve existing saved attachments, learned skills,
equipped slots and cooldown keys. The four awakening weights remain 1/4/3/4 in the
same order, preserving previous deterministic assignments.

## Authoring contract

Schema 1 permits 256 families, 2,048 abilities and eight operators per ability.
The catalog includes all 74 requested families; four are enabled, 70 are planned.
Definitions are validated on startup. Change JSON and rebuild/restart both sides;
live datapack reload and server-to-client catalog negotiation are not implemented.
Do not enable a planned family until it has balanced native skills and tested art.

A family specifies a stable `id`, display `name`, `category`, `awakening_weight`,
`enabled`, `authority`, `authority_eligible: true`, and
`maximum_strength_determined_by_rarity: false`. Weight changes frequency only.
An ability specifies its family, stable id/name, native text descriptions/color,
native mana band (`NOMINAL`, `LOW`, `MEDIUM`, `HIGH`, `APEX`), cooldown ticks and
ordered operators. No commands, scripts, nested executable objects, file paths or
third-party Java classes are accepted. Unknown operators/parameters fail startup.

Numeric parameters are finite and nonnegative. Range/radius are at most 64 blocks,
counts/jumps/target limits at most 16, speed at most four blocks/tick, duration and
lifetimes at most 1,200 ticks, damage/capacity at most 1,024, attribute bonuses at
most four, reflection/falloff at most one, healing at most eight per pulse and
effect amplifiers at most four. Runtime summon limits are tighter: four mobs.
These are safety limits, not balance targets.

| Operator | Runtime behavior | Current visual boundary |
|---|---|---|
| PROJECTILE | Loaded collision sweep, native target protection, finite lifetime | Standalone animated Sans bone preset |
| BEAM | Charged, wall-clipped ray; one damage application, finite visible duration | Animated FxUndertale skull, emissive eyes, layered beam and charge/fire sounds |
| FORMATION | Bounded orbit/retract/release sequence | Three licensed Quaternius blade meshes; no items equipped |
| TELEPORT | Loaded, clear, supported ground; no fluid destination | Existing Shortcut particles/sound |
| BUFF | Temporary movement/attack modifiers; original mantle preserves its native behavior | Lightning aura preset |
| TRANSFORMATION | Temporary scale, movement and attack modifiers, reversible cleanup | Mechanical operator only; unique forms/skins/rigs remain planned |
| DEBUFF | Native registered potion effect on nearest valid visible target | Native effect appearance; family art still required |
| CHAIN | Native valid targets, wall checks, bounded jumps and damage falloff | Jagged emissive electrical arcs |
| AREA_ATTACK | Loaded visible native-valid targets with a hit limit | Expanding geometry preset |
| DOMAIN | Timed repeated bounded area operation | Generic geometry; unique domains remain planned |
| AURA | Timed self-healing pulses with bounded interval | Generic electrical aura; party-support selection remains planned |
| SUMMON | Reviewed wolf/iron-golem allowlist; ownership and expiry cleanup | Native mob models; bespoke summons remain planned |
| BARRIER | Bounded damage reduction per hit while active; optional guarded reflection | Generic dome; damage is still routed through native events |
| AUTOMATIC_DEFENSE | Same bounded incoming-hit operator | Generic aura; Ultra Instinct targeting/dodges remain planned |
| KINETIC_RELEASE | Existing player guard store, aimed release and one discharge | Expanding orange shockwave plus impact particles |

`visual` is descriptive preset metadata in this schema; it does not load arbitrary
art or select unimplemented models. `entity` selects only reviewed summon types;
`effect` selects native potion effects. `attribute` and `target` are reserved
metadata, not implemented custom targeting/attribute expressions. Compositions
execute in order: a successful earlier operator is not rolled back if a later
operator has no target. Native SLR handles the player cost/cooldown once for the
whole skill. SLR's existing no-effect cooldown semantics are preserved.

## Ownership, lifecycle and budgets

SLR owns player awakening, class, current rank, stats, mana, cooldowns, learned
skills and interface. No extra mana/XP system, System unlock or equippable donor
item is introduced. Native party, team, pet, shadow and PvP filtering remains
authoritative. Epic Fight's action lock and confirmed guard observer are retained;
the addon does not replace skeletons, attack animations or weapon movesets.

Construct allocation rejects more than 12 per actor and 256 within the queried
128-block area. The original three native construct skills retain their earlier,
stricter concurrent-cast guard. Timed state allows four entries per actor and
512 server-wide. Duplicate timed ids are rejected. Visual effect entities are
limited to 128 in the queried area and 40 ticks. These spatial limits are not a
global cap across infinitely separated loaded regions. Meshes are cached until
resource reload, at most 4,096 triangles per mesh; arcs have at most 20 segments.

Player logout, family changes, death/respawn and dimension changes invalidate
temporary combat state. Generic timed effects also check their original level,
death/removal and expiry. Constructs/effects are unsaved. Temporary native summons
are discarded on cleanup and any disk-loaded copy is rejected, so shutdown cannot
turn them into permanent pets. Barriers reduce up to `capacity` **per hit**, not a
finite shield-health pool. Reflection recursion is guarded.

## NPCs and potential

Managed Hunter Society NPCs now bind family and cooldowns to the stable native
character profile. Native growth supplies their one hidden ceiling, independently
of family rarity, and owns training, capacity unlocks and public evaluation.
First binding adopts valid legacy entity family/cooldown tags and can preserve an
initial legacy ceiling with native starting rank as its floor. Later presence
replacement cannot reroll these values. Invalid saved extensions are quarantined.
Unmanaged hunters retain the earlier entity-tag policy and fail closed if their
native player-mana capability is absent.

The optional combat hook offers custom abilities before native
`HunterSkillLibrary.skillsFor`, after canonical-vessel priority. Sans, Lightning
Spirit Arsenal and Kinetic use native fatigue, action pacing and current targets. Shared
effects respect native hostility, detection, raid/support protections, loaded
line of sight, the hunter's own stats and eligibility/family cleanup. Kinetic
uses confirmed SLR block reactions, bounded transient charge and a target-directed
release. Only the suppressed native defensive countdown is restored; native AI
continues to choose the block and release timing.
No NPC mana pool or donor item is introduced.

E through X are legal human ceilings; NPC God ceilings are rejected. Native rank
fields retain E..S while growth projects higher earned strength numerically.
`HumanPotential.permits` allows only players to exceed their human ceiling.
Every family has an Authority route in data; Authority abilities remain planned.
See [NPC_GROWTH_FOUNDATION.md](NPC_GROWTH_FOUNDATION.md) and
[NPC_COMBAT_INTEGRATION.md](NPC_COMBAT_INTEGRATION.md) for migration, provisional
costs and the remaining verification/Phase 3 boundaries.

## Verification and promotion

Run the root Python tests, `tools/verify_asset_library.py`, then Java 21:

```text
python tools/fetch_addon_dependencies.py --full-pack
cd addon
./gradlew --no-daemon -PfullPackRuntime=true build runGameTestServer runClientSmoke
cd ..
python tools/verify_client_smoke.py
python tools/verify_asset_library.py --jar addon/build/libs/huntersgates-0.4.0-alpha.1.jar
```

The development full-pack profile includes hash-pinned WoM 2.0.178 as an extra
compatibility dependency alongside Epic Fight 21.17.3.1. This does not silently
add WoM to an existing installed pack. Third-party JARs remain ignored downloads.
Free standard public GitHub runners execute the same build/GameTests and an
Xvfb-rendered client. A new published addon must pass both jobs before Test Studio
can consume a new immutable release pin. Pack activation is a separate tested
change; the source version may be newer than the active runtime pin.

The stress GameTest measures 1,000 rejected casts with 12 live constructs and a
five-second safety bound. It tests allocation-budget behavior, not full-combat TPS.
Client evidence includes capped frame interval samples, mean, p95, p99 and max
across setup/reconnect; this is diagnostic data, not a steady-state FPS claim.
Large battles, 100–200 simultaneous families, low-end GPUs and human physical-input
combat remain performance/playtest milestones. No new family is complete merely
because its catalog entry or generic operator compiles.

## Parallel-work integration

The combined candidate in [NPC growth PR #5](https://github.com/anjo7778/Hunters-and-Gates/pull/5)
includes the published platform baseline and the native growth/combat adapter.
Managed potential now has one native growth owner, with initial entity-tag
migration. This source integration is separate from active-pack promotion.
[Appearance/effect PR #6](https://github.com/anjo7778/Hunters-and-Gates/pull/6)
remains separate, unmerged work; its files and plans are preserved and are not
claimed as part of this candidate.

For appearance integration, preserve Fx's licensed UVs/animation and the server's
synchronized aim/charge/beam endpoint. Take a single immutable appearance snapshot
per cast and synchronize it before enabling tinting. The future shared renderer
may consume these endpoints, but must not recalculate damage/range. Register any
new original art and its provenance in the asset gate. Merge the client fixtures
and their verifier requirements together; neither set of regressions may be lost.
