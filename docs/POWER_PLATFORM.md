# Data-driven power platform — 0.3.0-alpha.1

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

Native SLR `HunterEntity` receives persistent family and hidden-potential tags.
They are assigned once from identity/world seed and survive entity save/load.
Potential uses a separate deterministic draw from family rarity. E through X are
legal human ceilings; NPC God ceilings are rejected. `HumanPotential.permits`
allows only players to exceed an individual human ceiling.

This is a policy/model foundation. Expanded ranks, training, reawakening and
Authority progression do not yet replace or alter native SLR's rank system.
Every family has an Authority route in data; Authority abilities are not delivered.

The autonomous adapter uses the native NPC's existing target and resource helpers.
It never replaces navigation, class, rank or target selection. Missing native mana
capability fails closed; no parallel NPC mana pool is invented. SLR 1.3.3's public
mana API reads player capability state, so normal hunters without that capability
cannot cast through this adapter yet. NPC targeting/resource support remains an
explicit integration task; shared effects accept living actors, but autonomous
NPC power families are **not reported complete**. Kinetic's confirmed guard store
remains player-specific pending a verified native NPC guard/resource contract.

## Verification and promotion

Run the root Python tests, `tools/verify_asset_library.py`, then Java 21:

```text
python tools/fetch_addon_dependencies.py --full-pack
cd addon
./gradlew --no-daemon -PfullPackRuntime=true build runGameTestServer runClientSmoke
cd ..
python tools/verify_client_smoke.py
python tools/verify_asset_library.py --jar addon/build/libs/huntersgates-0.3.0-alpha.1.jar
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

At this candidate's baseline, [NPC growth PR #5](https://github.com/anjo7778/Hunters-and-Gates/pull/5)
and [appearance/effect PR #6](https://github.com/anjo7778/Hunters-and-Gates/pull/6)
are separate unmerged work. Their files and branches are preserved. Do not treat
their features as included in this addon release. Reconcile the hidden-potential
policy with the identity ledger before installing two NPC progression owners;
the entity tags here are not a second training/reward economy.

For appearance integration, preserve Fx's licensed UVs/animation and the server's
synchronized aim/charge/beam endpoint. Take a single immutable appearance snapshot
per cast and synchronize it before enabling tinting. The future shared renderer
may consume these endpoints, but must not recalculate damage/range. Register any
new original art and its provenance in the asset gate. Merge the client fixtures
and their verifier requirements together; neither set of regressions may be lost.
