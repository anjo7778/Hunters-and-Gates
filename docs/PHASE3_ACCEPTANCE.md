# Phase 3 Hunter society — expanded acceptance

This matrix covers the original native integration baseline and the expanded
Phase 3.1–3.15 implementation in the verified **0.5.0-alpha.1 release**. Historical
[PR #5](https://github.com/anjo7778/Hunters-and-Gates/pull/5) remains the baseline
checkpoint; its successful tests are not new-feature evidence. The
[verification record](PHASE3_VERIFICATION.md) identifies the final combined source,
passing native/rendered gates and activated artifact. These contracts remain
required for future changes.

The [society guide](SOCIETY_GUIDE.md) describes the actual controls. The repository
manifest/lock remains the source of truth for the installable pack; a source version,
passing development test or release tag alone does not activate a managed update.

## Scope and ownership

Hunter Society stays installed and owns its existing population, classes, native
mastery/XP, guilds, teams, equipment, recruitment, personalities, careers,
relationships, training, injuries and daily activities. The extension adds stable
human growth/capacity, shared family abilities, public assessment presentation
and national records/policies around those owners. It does not replace native
lives with a player-scaled population or award native progress a second time.

All 74 families have authored starter kits and player-only Authorities in the
merged source. Sans, Lightning, Spirit Arsenal and Kinetic are the baseline's
dedicated managed-NPC guard/beam/squad/workload probes. The all-family matrix and
rendered gallery remain required complementary gates. Default random acquisition
retains the original pool; the owner can explicitly select/configure the other
implemented kits subject to policy. Further fictional kit depth, family-specific
Transcendent mechanics, fusion and visual work retain Phase 2.5 ownership.
God/beyond-X Hunter progression and the unique System remain player-only; every
NPC stays within the human E–X scale regardless of power mastery mode.

## Required acceptance matrix

| Contract | Implementation and required proof |
| --- | --- |
| Stable identities and private growth | Native profile inline growth/power records; delayed initial enrollment, frozen innate capacity/curves, native outcome checkpoints, delayed registered reassessment, no player scaling, replacement identity and corrupted/future record preservation. Unit and native persistence tests plus real singleplayer save/rejoin. |
| Native progression and equipment | Existing training/raids, mastery, salaries/equipment and injury/retirement ownership retained; earned numeric growth projects through native recalculation. Native encounter tests verify thresholds, successful/failed raid rewards, equipment survival and repeat-completion denial. |
| Shared powers and resources | Native target/party protection, native fatigue/global pacing, supported class guards and Kinetic charge, baseline four-family Society probes plus the all-family matrix, no donor item requirement, bounded transient effects and own-stat damage. Native and rendered Sans/Kinetic probes retain actual cast/guard evidence. |
| Mixed native squads | Canonical priority followed by native heal/taunt/defense/escape/support decisions, custom offense in an offensive or genuinely unused action window, shared target adoption, no double payment, retreat/protect/backline movement respected. Twelve actual native decision/movement GameTests and rendered heal → shared delay → beam → enemy death. |
| Public registered ranks | SS, SSS, EX and X shown through native synchronized nameplates and authorized Society Hub snapshots; skin insertion preserved; native E–S functional/admin fields unchanged. No private extension strength/ceiling in public payloads. Native payload/nameplate tests and actual rendered nameplate/roster evidence. |
| Existing encounter and loot owners | Threat 1–9 native team/XP/reserve mappings retain their native labels; finite physical hunter stats; native deployment completion pays once. An actual native NPC kill of a Goblin King produces its actual native A-rank crystal once; rendered beam/death/item observation identifies the real item UUID. This does not claim automatic instance boss-death gate completion from a fallback completion test. |
| Persistent countries | World-creation count/territory/city-site options; stable country/capital/regional-site records, governments/Associations, live native guild associations and public national rankings. Owner-authorized names/laws/diplomacy; individual residence without guild membership or teleportation. Native UI/payload, authorization and geometry/save-rejoin evidence. |
| Regional behavior | Native committed-cycle work, seeded eligible independent migration, retained nationality/native origin, busy/injured/retiring/dead exclusions, deleted-profile tombstones, native emergency candidate filtering and deduplicated observed aid. Actual native dispatch tests cover closed/permitted borders, strongest lawful response and unreadable-policy deferral/recovery. |
| Interrupted/invalid data | Country pending work and processed cursor save with outcomes; strict typed data validation, replay IDs and inline native attribution preserve valid/future/corrupt data. Compressed NBT test exceeds the short UTF limit and resumes unfinished work. Exact-world creation handoff, stale edit rejection and real normal save/rejoin. |
| Sustained workload | 48 loaded native Hunters, 24 replenished hostiles, 1,024 additional offscreen native profiles, 120 warm-up and 1,200 active ticks. All four cohort families cast, guards occur naturally, native/region enrollment budgets hold, no fabricated charge/refills, extra forced chunks, duplicate presence or unearned offscreen outcomes. Measure native whole-day cost separately. |
| Compatibility and packaging | Pinned MC 1.21.1/NeoForge 21.1.259 full-pack build; full native suite; independent suite with Hunter Society absent; Python/package checks; all packaged asset license/source-hash checks; rendered client evidence independently validated against the integration tree. |

## Evidence locations

[PHASE3_VERIFICATION.md](PHASE3_VERIFICATION.md) records the exact release source,
CI runs, measured workload, artifact hash and active-pack compatibility. The full
development/rendered fixture has nine pack mods including WoM; the activated
eight-mod pack excludes WoM and is checked with the exact published addon.

The addon workflow collects scrubbed JUnit/native reports and native logs into
`test-results/powers`. `population-benchmark.json` records the actual workload and
runner measurements with its commit. The benchmark is emitted after its workload
assertions pass; final fixture cleanup is checked by the enclosing native test. The build must separately pass the full native suite; a passing
benchmark alone does not hide another failing test. Expanded society evidence is
derived from all annotated cases in the eight current GameTest source classes.
Each must pass exactly once, and the common wire tests must also pass without
Hunter Society; packaging independently rechecks the actual native XML.

The required rendered-client job runs the actual singleplayer client and native
widgets under a software-rendered display. The separate evidence artifact
contains checkpoints, entity/item identities, source commit, screenshot hashes
and source-specific summary. The verifier rejects missing, mismatched or tampered
country, squad, native-loot, registered-rank, society transaction and reconnect
evidence. Review the
actual relevant screenshots in addition to the structured report.

These measurements are evidence for the pinned pack and fixture, not a universal
FPS guarantee. The addon bounds its per-profile work, constructs/effects and
reconciliation; full ID snapshots, public ranking census and the upstream native
daily simulation still do whole-population work. Save/rejoin and resumable local
checkpoints do not make separate Minecraft data files one atomic transaction.

## Expanded roadmap and Phase 4 handoff

[COUNTRIES_REGIONAL_SIMULATION.md](COUNTRIES_REGIONAL_SIMULATION.md) is the country
record/policy contract; [NATIVE_ENCOUNTER_BALANCE.md](NATIVE_ENCOUNTER_BALANCE.md)
records the existing encounter/economy owners and measured workload contract.
The Folkhold code/algorithm assessment is documented with pinned source links;
no Folkhold module, copied assets or second settlement/NPC engine is installed.

The expanded requirements remain in Phase 3 and are implemented by the modules
and acceptance contracts below. They are not moved to Phase 4.

Physical Lost Cities generation, terrain-aware placement, roads, stations,
airports, ports, rail services, private/public vehicles, civilian traffic,
Lightman's Currency integration and additional selected dungeon/boss content
remain in the accepted Phase 4 roadmap. They will consume the authoritative
country/city identities and policy APIs; Phase 3 does not claim those physical
transport/world-generation integrations have already passed their own gates.


## Expanded Phase 3.1–3.15 contracts

| Subphase | Functional implementation and required proof |
| --- | --- |
| 3.1 Identity and history | Native UUID biographies, original traits/ambitions, bounded memories from actual interactions and native outcomes. Life model/native tests, shared save and public-redaction tests. |
| 3.2 Careers and licenses | Existing awakenings choose eligible careers; canonical/native staff are retained. Actual player registration, reassessment, solo/party gate checks and immediate supported-warrant enforcement. Native civic entry/report tests and real rendered registration packet. |
| 3.3 Academies | Compatible paid native training, instructor/mentor capacity, actual country residence checks before tuition, earned native XP/fatigue, no duplicate training day. Life native tests, concealment projection and academy screen. |
| 3.4 Routines and generations | Native work/retirement remains authoritative; specialist work, partner support and civil dependent care use actual native funds. A grown dependent can occupy only a native-authorized replacement vacancy, retaining its family UUID and receiving fresh native progression. Native lineage and interrupted-save tests. |
| 3.5 Relationships and families | Reciprocal adult partnerships, friendship/rivalry, witnessed/shared-event memories, bounded adoptive households, guardianship and bereavement. No involuntary romance or fabricated initial family history. Life/family pure and native tests; family details restricted to owner views. |
| 3.6 Associations and laws | Nine national departments, current-country licensing, directed international recognition, configurable public use/property rules, evidence-based investigation work and warrants. Civic state, native gate and actual assault tests. |
| 3.7 Guilds | Native recruitment, contracts, payroll, promotions, teams, mergers and disbanding; persistent native-master succession/votes, finite treasury-funded regional offices and actual native offers. Native guild tests preserve player/canonical ownership and recheck current borders/funding. |
| 3.8 Public knowledge | Disclosed titles, native raid/solo/guild and recorded rescue/discovery/challenge standings, anonymous news and paid public-record intelligence. No System/private potential reads. Native outcome/leaderboard/privacy tests; public portal and news screens. |
| 3.9 Crime | Opt-in bounded groups use existing Hunters and actual wallets/items; secret research, brokers, supported cases, investigation escrow, witnessed corruption, international warrants and repeat-crime sanctions on existing native guilds. Actual transaction/replay/report/bribery tests. |
| 3.10 Teams and rescue | Retained native parties, preparation, combat decisions and emergency dispatch; noncombat careers/serious rivalries/active escort reservations constrain actual native recruitment, and civic checks precede real gate entry costs. Baseline squad, native party and civic tests. |
| 3.11 Economy | Exact-component item escrow, real NPC bids, refunds, native recipe/repair/enchantment/brewing commissions, reputation/time/material requirements and finite workshop/native-business sponsorships. Native commerce/guild money/item conservation tests plus UI quote, payment and saved-lot claim. |
| 3.12 Society services | Recorded event news, councils prioritizing actual cases, loaded local escorts, managers paid for observed work, reserve-limited real-death insurance, memorials and optional future-raid challenges. Civic/commerce native tests; no automatic permanent crises or fabricated wins. |
| 3.13 Offscreen persistence | Native simulation cycle, resumable bounded queues, domain record limits, native-save co-location for NPC wallets/escrow, quarantine of malformed/future data; no wall-clock catchup or forced chunks. Model, actual compressed save, interruption/replay and existing workload tests. |
| 3.14 Countries | Retained stable countries, governments, national Associations, laws, relations and public registered rankings. Existing geometry/authority/save-rejoin tests plus national civic policies. |
| 3.15 International society | Native-origin/nationality retention, lawful independent migration and emergency cooperation, international license recognition, current-residence tuition and treasury-funded regional recruitment. Country, life, civic and native guild acceptance tests. |

The rendered client additionally uses the new ESC → Hunters & Gates Settings →
Hunter society entry, captures all eight pages, submits authenticated registration,
opens an actual item auction, reviews a price before paying one insurance premium,
rejects a stale owner policy request, closes/reopens the real world, then cancels
and claims exactly one original item. The independent verifier requires these
checks, transaction identities, monetary differences, revisions and matching image
hashes. Synthetic screenshots/fixture reports are used only in verifier unit tests.

### Simulation and delivery limits

Academies and regional offices are functional organizations; their generated physical
buildings are Phase 4. Family continuity is explicitly adoptive: the native population
has no biological parentage, and no extra combat population or copied parent stats
is created. Private security is loaded local duty, with no forced travel or chunk
loads. Enchantment and brewing use supplied native recipes/materials; neither
specialists nor sponsors mint unlimited rare equipment or currency.

Normal save/rejoin is verified. Separate vanilla player files and native guild/
country files are not one cross-file crash transaction. Unknown data is preserved
and its dependent services stop. The actual workload fixture and rendered run do
not establish a months-long population soak, physical combat feel or a universal
FPS guarantee. These are specific alpha acceptance boundaries, not replacements
for any required gate above.
