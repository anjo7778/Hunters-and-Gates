# Infinite Evolution — implementation and acceptance

**Checkpoint: isolated implementation in progress. The complete expansion is not finished or released.**

Branch: `planning/infinite-evolution-living-time`.
Original source: `86bfb6838065cc5703cf5fb989d1bc70b76e7c15`.
Accepted design: `8e966c083c45e3f9140f68cef9c13ad2b4fd932d`.

The user authorized implementation on its own branch and asked to finish without
adding it to the live pack yet. Managed-pack pins, installed worlds and main are
unchanged. New per-world options start disabled. The [design preset](defaults.json)
is still a design snapshot; it is never silently imported into a live world.

## First source checkpoint

| Component | Implemented behavior | Remaining acceptance |
| --- | --- | --- |
| Explicit adoption | Independent NPC, monster and faction switches; revision checks, native persistence and quarantine | Exact combined native cases |
| NPC progression | Original training/raid XP continues past 100 through exact arithmetic in the same actor record; talent affects learning efficiency; original identity and counters remain authoritative | Actual native training, save, physical/projectile damage cases |
| NPC combat | Shared normalization carries earned strength beyond audited native attribute limits; native hit/armor/death/fatal-hit protections remain | Combined native combat |
| NPC inspection | Real Society dossier shows bounded canonical progression to the world owner; public rank and hidden information stay distinct | Network round-trip and rendering |
| Monster progression | Conserved sentries/champions practice with actual surplus supplies; loaded bodies and wounds prevent simultaneous practice; confirmed native objectives earn XP | Exact combined native run and balance |
| Monster persistence | Inline ecology schema 11 retains XP with original stock, wounds and objective receipts; untouched worlds keep schema-10 bytes | Corruption, lease and replay regressions |
| Criminal decisions | Motive, disclosed strength, rivalry, loyalty and current guild leadership influence existing native crime cells | Native funds/evidence/guild cases |
| Physical evil actors | Bounded actual rival encounters permit eligible criminals to attack through native AI and death handlers; narrow peer-veto adapters retain raid/ally/canonical/story safeguards | Real AI killing, cancellation, third-party and save cases |
| Living Time | Exact 60/35/5/5-minute calendar; native NeoForge solar rate/fraction synchronization; saved settings and owner commands | Live server tick and actual disk reopen cases |
| Calendar compatibility | Monotonic ecology anchor preserves old dates on activation and disabling; physical gameTime is not rescaled | Combined clock/ecology cases |
| Offline/story boundary | No wall-clock catch-up or absent-time chapter completion; unsupported skips reject the operation | Optional resumable skip/offline modes remain |

The original native level field remains bounded where its consumers require it.
Canonical continued level and XP live inline in that same saved profile; actual
combat carries strength beyond the original physical limits. A higher number is
not an Authority, God qualification or Ascension certificate. Ordinary NPCs do
not gain a System from adopting continued growth.

## Controls

`/hunterevolution status` and `/hunterclock status` report current choices.
Owner/admin controls independently enable or disable `npcs`, `monsters` and
`factions` under `/hunterevolution`. Clock controls are `/hunterclock enable`,
`/hunterclock disable` and `/hunterclock durations <daylight> <night> <sunrise>
<sunset>`, in whole minutes. Editing durations does not enable the clock.

The selected values **60, 35, 5, 5** total **105 minutes** at nominal 20 TPS.
Completed simulation ticks determine duration. Combat, cooldowns and physical
travel retain their elapsed native time. Existing city routine choices already
read solar time; work polling, wages, needs and recovery still use their original
elapsed/service owners. Historical Society source cycles are not reinterpreted.
An external time/provider edit pauses clock ownership for explicit recovery.

Disabling growth retains earned capability. Disabled periods consume observed
activity checkpoints without banking rewards for a later re-enable.

## Complete scope tracking

The [overview](../../INFINITE_EVOLUTION_EXPANSION.md) and three detailed contracts
remain the full 25-group scope. A shared component does not complete every group
that depends on it.

| Groups | Status |
| --- | --- |
| IE-01 / IE-02 | Native continued level/XP implemented; complete multidimensional development and additional reward sources remain |
| IE-03 / IE-04 | Existing native lives/relationships preserved; new inspection added; expanded mentors, aging, immortality and rankings remain |
| SU-01 | Rare NPC System ownership/services remain unimplemented and disabled |
| ME-01 | Conserved individual growth implemented; authored forms, full adaptation and divine qualification remain |
| ME-02 / ME-03 | Existing ecology/crises calendar-integrated; expanded realms and all difficulty presets remain |
| RS-01 / RS-02 | Motive-aware crime/guild decisions implemented; all proposed archetypes/political structures remain |
| RS-03 / RS-04 | Native criminal rival encounter and original evidence consequences integrated; broader wars/coups/prison breaks/divine conflicts remain |
| SE-01 / SE-02 | Expansion combat/techniques in implementation; existing family mechanics are reused |
| LE-01 / PD-01 | Existing exceptional encounters/sanctuary preserved; expanded legendary journeys and dimensions remain |
| EQ-01 / DG-01 | Existing artifact/dungeon owners preserved; expanded histories and dungeon rules remain |
| LS-01 / AV-01 | Existing lifestyle/presentation preserved; full expansion additions and rendering remain |
| BG-01 | Continued general progression implemented; earned Authority/Ascension/higher-dimensional routes remain |
| LT-01 | Solar clock and ecology continuity implemented; seasons/holidays/annual events/time zones and full schedules remain |
| LT-02 | Offline disabled and unsupported operations guarded; supported resumable skips/offline processing remain |
| HS-01 / WS-01 | Original identities/history/budgeted ecology preserved; complete cross-domain long-time processing remains |

## Verification

The earlier 12-file design checkpoint passed strict JSON/schema validation,
exact clock arithmetic, 25-group inventory and document link checks. Those were
design checks, not runtime acceptance.

The initial combined Java source, unit and native fixture classes compiled
against the pinned Minecraft 1.21.1 / NeoForge 21.1.259 / Java 21 runtime. Its
focused JUnit run passed **132 cases**, with no failures or skips. Later native
clock-rate, dossier and physical-faction additions passed a second combined
compilation and **144 focused JUnit cases** with no failures or skips. Four
independent evidence-verifier negative-control tests also passed.

A local full-profile native process completed the monster evolution case:
real navigation/attacks, rejected cancelled death, one confirmed kill, exact XP
and a saved ecological receipt. The process was terminated with SIGKILL during later cases, under constrained
host memory, before an accepted combined XML report was produced. That
incomplete run is not full native acceptance.

The [isolated workflow](../../../.github/workflows/infinite-evolution.yml) tests
the exact branch commit in a disposable world. Its
[independent verifier](../../../tools/verify_infinite_evolution.py) rejects
missing, duplicate, failed, errored or skipped required cases and emits a receipt
with the exact source commit. The workflow performs no merge, release or install.

No installed-world migration or rendered gameplay acceptance is claimed. Read
the exact workflow receipt before treating source integration as verified play.
