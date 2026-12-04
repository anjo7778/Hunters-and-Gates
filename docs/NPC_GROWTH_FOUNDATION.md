# Human hunter growth integration

**Future policy amendment:** [Infinite Evolution](INFINITE_EVOLUTION_EXPANSION.md)
accepts earned NPC progression beyond X and replaces permanent potential
ceilings with learning-efficiency talent. The implementation below remains the
bounded baseline to migrate; the new design does not grant levels or rewrite
saved characters. See the [versioned progression contract](expansions/infinite-evolution/NPC_AND_MONSTER_PROGRESSION.md).

## Ownership and implementation status

The combined source candidate for the original Phase 3 baseline connects immutable human growth rules
to existing Hunter Society character records and native earned activity. It
implements persistent identity, potential, training/reawakening, delayed
registration and numeric power projection. The combined branch also adds
[native custom-power combat](NPC_COMBAT_INTEGRATION.md). The repository's managed pack now pins the verified `0.4.0-alpha.1` starter-kit
release. This additional society integration remains a separate draft candidate. Original Phase 3 baseline
implementation and acceptance are tracked in
[PHASE3_ACCEPTANCE.md](PHASE3_ACCEPTANCE.md).
SLR remains the owner of player progression. Native Hunter Society retains NPC
mastery XP, classes, equipment, injuries, guilds, activity scheduling and combat AI.

The adapter was inspected against the exact [locked binary](../pack.lock.json):
`SLHS-1.0.11.jar`, SHA-256
`f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd`.
Its internal `hunter_society` mod version is `0.17.0.14`; the filename is not its
loader version. Native hooks must be rechecked before changing that dependency.
Third-party binaries and decompiled inspection material are not shipped in source.

## Rank, potential and provisional balance

`NpcGrowthProfile.HumanRank` contains E, D, C, B, A, S, SS, SSS, EX and X only.
Player transcendence beyond X is outside this type. The invariant is:
`awakening <= registered <= current <= unlocked <= potential <= X`.

- **Awakening:** the rank adopted once from the initialized native character.
- **Current:** earned strength, which can exceed its latest public evaluation.
- **Registered:** the last public evaluation, never a disclosure of potential.
- **Unlocked:** the currently accessible growth band.
- **Potential:** the fixed private absolute ceiling for this character.

Family rarity and the player's power are not inputs. A common family can have high
potential and a rare family can have low potential. There is no global scaling to
the player's rank. These initial balance choices are provisional, not a measured
claim about the final world population or rate of advancement.

The initial potential is selected deterministically from the stable hunter UUID.
The raw one-million-bucket distribution is:

| Potential | E | D | C | B | A | S | SS | SSS | EX | X |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Raw share | 25% | 25% | 20% | 15% | 10% | 4% | 0.8% | 0.15% | 0.04% | 0.01% |

The adopted starting rank is a lower bound on potential, preserving existing
strong hunters. Consequently the effective distribution depends on the native
starting population. Initial unlocked capacity is one band above the starting
rank, limited by the selected potential. Neither value is rerolled on reload.

At the first native power binding, a valid ceiling from the published platform's
legacy entity tag can be adopted before any earned extension outcomes or growth.
It is floored at the initialized native awakening rank. Thereafter this native
growth record is the sole managed-NPC potential authority; presence replacement
and later entity tags cannot reroll it. See the combat integration's migration
contract for family and cooldown adoption.

The initial stored rule ID is `native-society-v1`. Its exact threshold table is:

| Current rank | E | D | C | B | A | S | SS | SSS | EX |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Units to next rank | 80 | 160 | 320 | 640 | 1,280 | 2,560 | 5,120 | 10,240 | 20,480 |

Completed training contributes 4 units, a raid win 24 and another completed raid
16. Excess at a locked ceiling is discarded. When locked below absolute potential,
eligible outcomes can unlock one further band: deterministic per-identity/event
hashes implement nominal rates of 1/512 for training and 1/128 for raids. An unlock
grants no rank or training units; later earned outcomes supply the strength.
Raid eligibility requires the current native-equivalent rank, capped at S/score 6.
When reconciling multiple raids, only the latest known raid can use `lastGateRank`
for this check; earlier unknown-difficulty raids cannot borrow its eligibility.

Each character stores its ceiling, exact curve, positive per-event limit (initially
100,000), baseline powers and outcome checkpoints. Rule IDs version the remaining
policy. Future balance changes need an explicit migration; changing global defaults
must not silently reroll or reinterpret an existing character's stored settings.

## Stable native identity and enrollment lifecycle

The key is `SocietyHunterProfile.hunterId`, resolved through native society data.
Presence entities can be replaced, unloaded or moved without changing that ID.
Names, positions and entity UUIDs do not create growth identities. A public lookup
also requires a native managed combatant; a stray profile tag cannot enroll an entity.

Native registration queues the profile ID. First enrollment waits until both
`NpcGuildBootstrap.isComplete(server)` and native `isWorldAgeInitialized()` are
true. This lets native population migrations, canonical initialization and initial
history finish before freezing the baseline. Their final training/raid counters
become consumed checkpoints; installing the extension does not reward that history.
New profiles are adopted during reconciliation after their native factory finishes.

Loading a valid existing extension restores it. Repeated registration keeps its
immutable state. Replacing the native record with another instance of the same ID
preserves the existing extension or quarantine tag before the map entry changes.
Unregistered previews do not acquire hidden potential simply because they are saved.

## Native outcomes, deduplication and scheduling

An `awardXp` return hook observes native cumulative `trainingSessions`, `raids`
and `wins`; the audited native producers update those counters before calling it.
The extension never calls `awardXp` or writes native XP. An unrelated XP award
without a new activity counter cannot award extension growth. Native level 100
does not erase activity outcomes merely because its mastery XP has reached its cap.

Persisted checkpoints consume each observed activity once. A monotonically growing
extension sequence seeds reawakening decisions; duplicate observations and reloads
do not replay rewards. Counter regression does not rewind checkpoints. Impossible
counters are rejected and the extension is quarantined. Sequence/power arithmetic
saturates at the long limit rather than wrapping.

One observation processes at most 64 outcomes. Missed history has no complete event
order, so the provisional replay order is wins, other raids, then training; each
win consumes one raid. Dead, retired or retirement-requested characters discard
pending growth rather than bank it for revival. No reward is created from elapsed
wall time, idle ticks or time while a singleplayer world is closed.

The server pass handles at most 32 profiles per tick, prioritizing queued new
registrations, and otherwise starts sweeps at 200-tick intervals. Building a sweep
still copies all profile IDs: the complete pass is not constant work independent
of population. It does not load chunks or add an offscreen combat scheduler.
Native presence limits and native AI costs remain those of Hunter Society; this
branch does not establish a new safe population limit or promise a frame rate.

`NpcGrowthLedger` remains a pure domain contract for identity, frozen-curve and
ordered-event validation. `NativeGrowthState` reuses its invariants; runtime growth
does not maintain a second ledger, separate XP balance or duplicate event journal.

## Power projection and public evaluation

Enrollment preserves the initialized native numeric baseline. For native S hunters,
provisional starting-band inference uses innate power of at least 13,000 for SS,
34,000 for SSS, 90,000 for EX and 240,000 for X, evaluated from highest to lowest.
These thresholds preserve exceptional native strength; they do not introduce new
native rank strings or certify a final encounter/loot balance.

Current innate power and power ceiling are projected as their saved originals times
`2^(currentRank - awakeningRank)`, with saturation. Native `recalculatePower` then
applies its own mastery, equipment and injury rules. The extension does not reset
native potential/mastery, classes, skills or equipment to generate those numbers.

Registered rank catches up only when at least seven native simulation cycles have
passed since its last assessment and the active hunter is operationally idle.
Native rank fields and guild rosters accept E..S; extended registered ranks project
to S there while the extension retains SS..X and uses native numeric power.
Loaded native presences can be refreshed through the native identity/stat path;
the bridge's refresh does not heal them by increasing their current health.

The public adapter returns only registered rank. The presentation bridge uses
that value for native nameplates, authorized Society Hub snapshots and the
Countries screen rankings. It never sends the extension's hidden potential or
current-strength record. Native functional/admin rank values remain E–S. The pinned binary's inspected profile
`save/load` callers were native SavedData and two native self-tests, not a payload
serializer; this finding must be revisited when upgrading Hunter Society.

## Inline persistence and quarantine

`NativeGrowthCodec` stores schema 1 under `huntersgates_growth` inside the native
character NBT. Stable UUID, named ranks, partial progress, exact curve, numeric
baseline and activity checkpoints therefore save with the same native character.
The earlier standalone `NpcGrowthSavedData` prototype was not released or wired
into gameplay and is superseded by this inline path; no parallel growth file is used.
The combined combat adapter stores stable family and cooldown state beside it
under `huntersgates_powers`; that record does not own another hidden ceiling.

Unknown schemas/rule IDs, wrong NBT types, invalid values and mismatched identities
disable only that extension. Its original encoded tag is preserved on subsequent
saves and replacements. The bridge does not throw such failures into native whole-
society loading, silently erase the tag, or enroll fresh potential over it. Invalid
native enrollment baselines receive a quarantine marker instead of guessed values.
Saving follows the native world-save lifecycle; crash recovery and externally
restored/edited files are not certified by the checkpoint logic alone.

## Evidence and acceptance

Included unit tests cover domain invariants, frozen curves, ordered events,
deterministic enrollment, duplicate/counter regression handling, bounded backlog,
latest-raid eligibility, caps, evaluation and saturation. Native GameTests exercise
the transformed profile/registration/award methods, delayed enrollment, identity
replacement, inactive outcomes, quarantine and numeric projection. The disk fixture
writes actual native SavedData, waits for IO, reads it through fresh vanilla storage
and restores the character with the native profile loader. The separate rendered
client probe saves one native fixture through the real singleplayer world lifecycle,
stops and reopens its integrated server, then checks a newly loaded character object,
the complete private state and duplicate-outcome protection. The extended probe
also observes a normal native NPC cast, damage/fatigue and a firing beam frame,
then checks saved family/cooldowns through a replacement presence.

The local integration checkpoint passed compilation/JUnit, the full combined
native GameTest suite and a separate disposable run with Hunter Society absent.
Exact counts and the rendered-client evidence contract are recorded in
[NPC_COMBAT_INTEGRATION.md](NPC_COMBAT_INTEGRATION.md). Neither disk persistence
nor save/rejoin fixtures certify crash recovery.

Sans, Lightning, Spirit Arsenal and Kinetic now have a native fatigue/action
adapter in source. Kinetic observes confirmed native blocks and restores the
suppressed native defensive countdown. The candidate also integrates native
mixed-squad priorities, public registered-rank presentation, existing encounter
and loot contracts, and persistent country records with native emergency policy.
The sustained population workload measures 48 loaded and 1,024 added offscreen
profiles; rendered checks exercise the actual client, squad attack/native boss
loot, native rank displays and normal save/rejoin. See the acceptance matrix for
the exact required gates. These fixtures do not certify arbitrary hardware FPS,
unbounded populations or atomic recovery across several Minecraft save files.
See [NPC_COMBAT_INTEGRATION.md](NPC_COMBAT_INTEGRATION.md) for the combat contract and
[MOD_INTEGRATION_PLAN.md](MOD_INTEGRATION_PLAN.md) for staged additional mods.

The merged source also contains all 74 authored starter kits and player-only
Authorities. Their historical family-lane tests do not certify the combined
managed-NPC growth/mastery integration; the full merged matrix and client suite
must pass. The later planned Phase 3.1–3.15 career, relationship and organizational
extensions remain distinct from this native growth baseline.
