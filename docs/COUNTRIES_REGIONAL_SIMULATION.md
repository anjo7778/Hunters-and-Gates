# Countries and regional simulation — original Phase 3 baseline

This module extends the existing Hunter Society population. It does not install
Folkhold, create a replacement population, own native XP/currency/loot, or start a
second Hunter Society day. The first optional Phase 4.1 city adapter consumes
these records; road/vehicle integration remains separate Phase 4 work.
This baseline supplies national records,
policy, migration and native aid integration. The `0.5.0-alpha.1` society release
also completes the expanded Phase 3.1–3.15 services within the published alpha
acceptance boundaries, including staffed departments, careers, international
licenses, organizational politics and broader regional progression. This document
describes the original country module; [PHASE3_ACCEPTANCE.md](PHASE3_ACCEPTANCE.md)
and [PHASE3_VERIFICATION.md](PHASE3_VERIFICATION.md) record the combined society
contracts and release evidence. The active eight-mod pack remains on that society
release. The new city adapter is a development integration and does not establish
functional Association/guild buildings or transport services.

## World records and player controls

World creation → Hunters & Gates Settings → Countries configures 1–32 fictional
countries, a territorial cell width of 1,024–65,536 blocks, and 0–8 regional city
sites per country in addition to its capital. The world seed fixes distinct names,
bounded national territories and non-overlapping planned city footprints. Outside
the finite national bounds is unclaimed land. Geography is persisted once; a
settings edit or rejoin never rerolls it. Country and capital names, border rules,
migration laws and international assistance can be changed by the actual
singleplayer world owner. National governments and Hunter Associations are
persistent administrative records, not extra entity populations.

The Countries screen shows national population, native guild affiliations, public
registered-rank standings, city site coordinates and diplomatic relationships.
National rankings use the registered human rank, public native level and a stable
name order. They do not reveal the extension's private potential/current strength.
The native nameplate and authorized Society Hub use the same public registered
rank projection. Legacy SLR functional/admin rank values remain E–S.

Nationality is stable; residence and a chosen city site can change. A player can
register their own residence without joining a guild or gaining permission to
edit national laws. This is an administrative migration; it does not teleport a
character, build a city or create an invisible border wall. Existing native
`profile.country` remains the character's original identity/population-balance
field. Nationality and residence do not change native guild membership, local
settlement ownership, gate rights or entry permits.

Border policies are Open, Allies and Residents. An explicit closed diplomatic
relationship prevents international registration and assistance. Existing
residents/citizens retain entry to their own country. International emergency aid
is separately voluntary on both sides; it can permit humanitarian assistance
between neutral countries. Disabling migration also prevents new domestic
residence registrations in that destination. Defaults are neutral and open;
there is no player-hostile faction default or automatic attack behavior.

## Optional physical cities — Phase 4.1 development

With the pinned Lost Cities `1.21-8.4.8` development runtime present, the new-world
Countries editor exposes **Physical cities**, defaulting to **Off**. **Use for
this world** applies both the country configuration and this choice; **Revert
changes** restores their applied values. The in-game editor has no city-generation
toggle. The active `0.5.0-alpha.1` pack is unchanged.

The creation handoff is scoped to the exact new world path and owner. Before
initial generation, the server binds the native `huntersgates_modern_v1` profile
and freezes a seed/geometry fingerprint in separate physical-city SavedData.
Only complete chunks contained in both an approved capital/regional footprint
and its national bounds are eligible. Ordinary country queries still read
records without loading chunks. Existing worlds are not retrofitted, and absent,
changed, quarantined or unreadable activation/geometry pauses this generation
path rather than replacing saved geography or player builds.

Lost Cities supplies native buildings and local streets within eligible chunks.
The development profile disables native decay, extra random cities, highways and
railways. It does not yet create a connected intercity road network, furnish the
buildings with other mods, or give civilian/transport services physical facilities.
See [LOST_CITIES_ADAPTER.md](LOST_CITIES_ADAPTER.md) for the reviewed dependency,
native lifecycle, generation hook and profile limits.

The first optional full-pack CI run and its separate
[rendered city workflow](../.github/workflows/city-client.yml) passed. The rendered
fixture exercised actual creation controls, capital and regional building/street
blocks, outside-footprint denial, screenshots and same-world save/rejoin with
unchanged sampled block hashes. [PHASE4_CITY_VERIFICATION.md](PHASE4_CITY_VERIFICATION.md)
identifies the successful source and evidence, the preserved baseline gates and
the follow-up rerun required after fixture-only accounting/presentation changes.
This one fixed-seed result does not replace multiple-seed, independent
generation-order or terrain-suitability acceptance. The implementation remains
partial Phase 4.1, with the active society pack unchanged.

## Autonomous simulation and native emergency integration

The regional worker follows Hunter Society's committed simulation cycle. It
processes at most 16 citizen records per server tick with a 1 ms soft processing
budget; one record can always make progress. A separate bounded reconciliation
pass observes at most 16 native profiles per tick. An ID snapshot is taken once
per reconciliation sweep/day; snapshot creation and the native Society daily
cycle are not claimed to be time-budgeted. The native daily cycle remains a
synchronous upstream operation and is measured separately by the population
GameTest.

Only free, healthy, independent NPCs can autonomously change administrative
residence. Busy hunters and guild members keep their native activity owners.
Ambitious eligible independents have a seeded 5% daily opportunity after a
seven-cycle interval, subject to destination laws. The result is reproducible
from world seed, UUID and native cycle, is written before the work cursor advances,
and never rerolls identity or grants XP. Loaded presence observations are separate
from residence; crossing a boundary does not change citizenship.

National emergency response uses the actual native
`EmergencyOperationsManager.strongestResponder` path. Country policy filters its
candidate guild collection; the existing manager still chooses an available team,
calculates success/injury/death, records its native operation and applies native
progress/reputation. The extension adds only country attribution and deduplicated
international assistance counters. Three successful aid operations between the same two countries, in either
direction, can move a neutral relationship to Cooperative; reciprocal aid is not
required. An explicit Closed relationship is
never automatically reopened by replaying an older result.

## Persistence and practical limits

`huntersgates_countries.dat` stores the complete country state, citizens,
relationships, assistance totals, response IDs, native-cycle checkpoint and the
unfinished citizen list/cursor in the same SavedData object. JSON is stored as a
bounded UTF-8 byte array, not an NBT string with a 65,535-byte UTF limit. Strict
numeric/type checks reject partial or malformed checkpoints. Unknown schemas and
corrupt payloads are preserved read-only; unreadable compressed files are not
replaced with defaults. Regional work pauses in that condition. Native emergency incidents remain open
until country policy can be read again; other native Society simulation retains
its original owner.

Native emergency operation records persist country attribution alongside their
existing native operation UUID. Reconciliation can rebuild a missed country
observation from the native history without executing the native reward path
again. The country ledger retains 8,192 recent response IDs plus a closed-cycle
watermark when old IDs are compacted. This prevents ancient replays from adding
totals again. Native history and country SavedData are separate Minecraft files;
this does not claim an atomic multi-file transaction or recovery of data that the
Minecraft save system never committed before a process/storage failure.

The population cap is 100,000 regional character records and the serialized
checkpoint has a 64 MiB bound. These are defensive limits, not recommended live
entity counts. The optional city adapter admits complete chunks inside the saved
footprints; terrain suitability, coast/river-aware borders, foundations, city
boundaries, road topology, construction and driveability still require Phase 4
acceptance. A future terrain survey can relocate a planned city through `withSite`,
which rejects any footprint escaping national bounds or overlapping another site.
That survey must precede freezing the physical generation plan; a changed saved
geometry currently pauses city generation rather than moving generated buildings.
No country lookup, reconciliation or migration loads a chunk or spawns an entity.

## Folkhold assessment and provenance

Reviewed the official repository at
[`65e25a4d21d628e5d3d6886fe5b15f51f97d7ab0`](https://github.com/Nicolas-s-minecraft-mods/Folkhold/tree/65e25a4d21d628e5d3d6886fe5b15f51f97d7ab0):

| Upstream source | Assessment for this integration |
| --- | --- |
| [FactionGenerator](https://github.com/Nicolas-s-minecraft-mods/Folkhold/blob/65e25a4d21d628e5d3d6886fe5b15f51f97d7ab0/core/src/main/java/io/github/nicolasgoyon/folkhold/core/sim/faction/FactionGenerator.java) | Its player-relative allied/hostile defaults and unbounded nearest-center ownership conflict with bounded, neutral political countries. |
| [TerritoryClaims](https://github.com/Nicolas-s-minecraft-mods/Folkhold/blob/65e25a4d21d628e5d3d6886fe5b15f51f97d7ab0/core/src/main/java/io/github/nicolasgoyon/folkhold/core/sim/territory/TerritoryClaims.java) | Finite settlement claims, coarse spatial indexing and deterministic ties are useful Phase 4 references. They represent settlement claims, not national jurisdiction. Its area-count scan does not belong in a per-tick path. |
| [TickScheduler](https://github.com/Nicolas-s-minecraft-mods/Folkhold/blob/65e25a4d21d628e5d3d6886fe5b15f51f97d7ab0/core/src/main/java/io/github/nicolasgoyon/folkhold/core/sim/tick/TickScheduler.java) | Per-step budgeting is appropriate, but restoring explicitly discards unfinished work and polling removes a failed item. Our native-cycle/UUID ledger needs persisted pending work and idempotent outcome observation. |

Decision: implement this bounded integration in first-party code. No upstream
source, assets or binaries are copied or packaged, and no Folkhold dependency is
added. The [upstream code license](https://github.com/Nicolas-s-minecraft-mods/Folkhold/blob/65e25a4d21d628e5d3d6886fe5b15f51f97d7ab0/LICENSE)
is MIT (copyright 2026 nicolas-goyon). Any future actual code adaptation must retain
that notice; asset licensing is separate and must be checked for each asset.
