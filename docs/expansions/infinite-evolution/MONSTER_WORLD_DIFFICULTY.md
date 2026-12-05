# Monster world difficulty: prospective native components

ME-03 adds an explicit, revisioned choice to the existing monster ecology owner.
It does not scale a monster to the player, replace its species, invent a new
population, or change an authored encounter's configured attributes. Existing
worlds keep their previous behavior and canonical save bytes until their
integrated world owner adopts a mode.

## Supported modes

Natural and Dynamic are independent components. `Natural + Dynamic` selects
both; it is the intended combined choice when a world adopts the feature.

| Mode | New natural development | New dynamic admissions |
| --- | --- | --- |
| Legacy, before any explicit choice | Existing behavior | Existing behavior |
| Static | Disabled | Disabled |
| Natural | Enabled | Disabled |
| Dynamic | Disabled | Enabled |
| Natural + Dynamic | Enabled | Enabled |
| Cataclysmic v1, explicit opt-in | Enabled, with two paid development opportunities and a more frequent eligible elite gate | Enabled, with the original admission costs and cadence |

Natural controls new births and colony development, exceptional guard
emergence, new settlement adoption and paid rebuilding, and remains-funded
recruitment. Original food, capacity, species, cadence, terrain, identity and
resource checks still apply. Individual XP, paid practice and new learned route
observations additionally require the existing `monster-growth` option. A mode
choice never enables that separate option as a side effect.

Dynamic controls new territory expansion, expedition departures and individual
elite objective admission. Expansion still transfers the original adults and
supplies. Expeditions still reserve the original roster and food. An elite may
only begin an objective that its existing perception, injury, home and target
checks admit. There is no player-level input, catch-up multiplier or synthetic
offline enemy.

Static retains earned XP, existing physical attributes, learned route memory,
original identities and already committed outcomes. It prevents new
progression-driven strength gains even when `monster-growth` remains selected.
Disabled practice days and completed objective receipts are consumed without
banking awards for a later re-enable.

Cataclysmic v1 is a fixed, versioned profile of those same original producers.
Each fed colony may buy at most two development opportunities per day, paying
the original two supplies again before each opportunity. Each adds the original
`1 + workers / 8` development, up to the unchanged limit of 120. A colony that
can afford only one opportunity buys only one; a colony already at the limit
pays nothing for development. Feeding, births, practice, missions and the day
cursor still run once.

At an otherwise eligible original weekly elite check, the seeded admission gate
uses one in six instead of one in twelve. It still requires colony age 28,
stage 3, at least four guards, the original stock reserve, and the actual
24-supply payment. It retains the original elite UUID and trait, the living-elite
exclusion, the 21-day succession interval and the four-generation archive limit.
Expedition cadence, expansion costs, species capacity and incident ownership
remain original. The resulting pressure depends on actual resources; it does
not guarantee that every species has a larger population.

The persisted identifier is `CATACLYSMIC_V1`. Changing its numerical rules would
require a different profile identifier and another explicit owner choice. The
current profile's paired calibration and resource limits are documented in
[MONSTER_CATACLYSMIC_CALIBRATION.md](MONSTER_CATACLYSMIC_CALIBRATION.md).

## Original obligations continue

These switches affect new work. A departed expedition continues through its
original outbound, engagement, occupation, return or withdrawal states with the
same UUID, casualties, upkeep and survivor settlement. An existing elite
objective may complete, suspend or be abandoned for its original reasons. Static
does not admit a replacement objective, including a new recovery objective after
abandonment. A loaded body continues to obey its existing native damage,
navigation, target and death owners.

Feeding, foraging, starvation, maturation of already existing young, real
casualties and native healing continue. Paid maintenance can repair an existing
structure to its original maximum; a destroyed structure needs Natural before
new paid rebuilding can begin. Real battle remains stay in the original bounded
ledger while recruitment is disabled and can fund a later ordinary recruitment
opportunity. No retroactive recruitment or missed-day loop is performed.

The disaster ledger records facts; it is not a separate monster spawn producer.
All modes retain genuine original gate escapes, each escaped mob's UUID,
verified body-to-colony transfers, actual deaths, witnesses, responder ownership,
containment and clearance. Static cannot hide a real breach, erase an incident,
reclassify an unresolved threat as safe, or strand a legitimately transferred
native body. Authored native gate openings and breakouts retain their existing
configuration and owner. This mode does not replace those native settings.
Population-driven escalation and expansion are constrained at the ecology
producers described above, while incident severity continues to report reality.

## Commands and day boundary

The existing integrated-owner `/hgmobs` command exposes the policy:

```text
/hgmobs difficulty
/hgmobs difficulty static <current-revision>
/hgmobs difficulty natural <current-revision>
/hgmobs difficulty dynamic <current-revision>
/hgmobs difficulty natural_dynamic <current-revision>
/hgmobs difficulty cataclysmic <current-revision>
```

The first explicit choice uses revision `0`. Status displays the current mode,
revision and the ecology day after which it was selected. Every changed choice
increments the revision; choosing the same mode at the same valid boundary is
idempotent. Stale revisions and revision overflow are rejected before mutation.
The original integrated world owner must issue the command in the overworld;
other players and a dedicated console do not gain new editing permission.

Selection requires a healthy calendar and original ecology, no partial native
day, and every colony caught up to the current native ecology day. Existing
queued days finish under their old policy before a new choice is accepted. A
choice neither changes elapsed game time nor moves the saved calendar. It begins
prospectively after the completed day shown in the receipt.

## Save compatibility

The optional policy lives in `huntersgates_monster_society.dat`, beside the
original ecology fields. There is no parallel authority or new time owner, and
the separate `EvolutionPolicy` schema is unchanged.

Untouched canonical schema 10, 11 and 12 records retain their prior encoding.
An adopted record uses schema 13: the original colony, mission, diplomacy,
presence, campaign, disaster, objective, evolution and adaptation sections are
followed by a positive policy revision, explicit mode name and nonnegative
selection day. Schema 13 allows an empty adaptation section before any learned
observation; schema 12 retains its original nonempty validation. The selection
day cannot exceed the fully completed ecology day. Unknown, corrupt, truncated,
foreign or inconsistent data remains preserved by the original read-only
SavedData fallback.

## Frozen offline work

The exact original ecology snapshot hash already frozen at clean departure
authenticates the adopted policy. The pending batch additionally freezes the
policy revision, mode and selection boundary in its ecology owner ID. Every
native before-image, partial candidate and final after-image must retain that
same policy. Changes before the first return, between batches or during prepared
recovery fail closed without reinterpreting the admitted interval.

Legacy operations retain the exact `ecology-owner-v1` binding and version-one
planning wrapper. Adopted operations use `ecology-owner-v2`, appending revision,
mode and selection day to the same admitted journal binding. Their strict
version-two wrapper carries those three fields with the original native payload
and exact paid work count. Once ready, the installed after-image is still only
the original native SavedData payload. Journal admission, finite cap, first
return, committed prefix, excluded tail, cancellation and terminal consumption
schemas are unchanged.

The independent Python evidence verifier decodes the disclosed original
one-colony schema-11/schema-13 fixture, including its actual native progression
offsets and bounded policy fields. It independently reconstructs both adapter
bindings and validates both planning wrapper versions, native tag types and
partial work cursors. It is deliberately not a general-world binary decoder.
Existing legacy evidence remains readable; the current dedicated gameplay
launcher defaults to requiring the actual saved ecology to contain
`NATURAL_DYNAMIC`. Its explicit `--monster-mode CATACLYSMIC_V1` option instead
requires that exact adopted profile. A legacy, other-mode or future-profile run
cannot satisfy either selected acceptance gate.

## Verification boundaries

Focused Java tests cover exact prior schema hashes, prospective revision guards,
resource-paid elite emergence and expansion, real mission settlement after a
switch to Static, deferred finite remains, preserved breach provenance, disabled
award consumption, strict v2 partial recovery and changed-policy rejection.
The native GameTest exercises registered owner commands, unauthorized and stale
edits, unchanged clock and roster fields, and a fresh native file reopen.

The five-process ordinary dedicated harness explicitly adopts its requested
profile in its disclosed historical ecology fixture before the genuine clean
departure. Production startup recovery must apply the native paid day,
survive its original owner-install interruption, consume its terminal receipt,
reopen without replay, and complete a second finite operation before disabling.
The fixture is created only in the initial process. Later processes do not
recreate the colony or award XP themselves. The independent verifier requires
schema-13 policy bytes and the v2 binding for both operations.

Unit and codec checks do not substitute for that original native process gate.
Hosted qualification must retain the exact source, original files and process
receipts. The Cataclysmic increment includes direct JVM resource calibration and
recovery controls. Its actual command/reopen case and complete five-process
profile sequence now pass on the integrated local source. The expanded hosted
matrix requires both Natural/Dynamic and Cataclysmic on Linux and Windows.
[Exact local observations and retained failures](RUNTIME_VERIFICATION_9D4F5A3.md)
remain distinct from that pending committed-source gate.

Adaptive trials remain separately gated. The original dungeon generator can
freeze a participant-derived level in its saved instance, but safe optional
trial admission also needs a fixed consenting roster, restricted later entry
and independent auditing of native completion, story and reward owners. Ordinary
world encounters are not made player-relative by any mode here.
