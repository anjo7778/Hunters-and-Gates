# Phase 5 — tournaments and suppression

## Development status

This guide describes `feature/phase5-tournaments`, with source version
`0.5.0-alpha.5` reserved for this delivery. Final combined native,
rendered-client and release acceptance is **pending**. The lead must add the
verified source, complete results and artifact identity before changing this
status. The managed pack currently selects the published **0.5.0-alpha.4** addon;
the alpha.5 source reservation does not change that pin. The current source also
includes the merged Phase 4.1–4.3 city, gate-access and road-planning work.

Release packaging requires every current tournament, tournament sponsorship and
suppression GameTest exactly once in the full native report. Suppression tests
must also pass exactly once with optional Hunter Society absent. Existing
per-method Society and wire acceptance remains required. The version reservation
does not publish a release or activate a new managed-pack download.

Publication also requires the merged city-regression workflow on the same source
commit: native tests with the optional Lost Cities runtime, rendered city
generation with save/rejoin, independent generation-order comparisons for seeds
3 and 23, and the city-disabled diagnostic control. These run alongside the
ordinary rendered-client gate. Their separate Actions artifacts retain measured
world evidence, original screenshots and diagnostics; the downloadable release
still contains the addon and its checksum file. Final integrated acceptance of
these gates remains pending.

Combined production, unit, GameTest and client-test compilation passed. The
`a37709afaf01e40a645658e81611212106884ece` tree passed 278 Java tests,
413 native GameTests, 266 GameTests without optional Hunter Society, and
247 Python checks locally; the hosted build independently passed the same
Java/native/absence totals. The evidence collector accepted all 76 required
method checks, and all 38 licensed asset records passed validation. Seventeen
tournament domain/codec tests are included in the Java total, covering every
bracket size 2–32 with a reload after each result. Final rendered-client,
integrated-city and release acceptance remains pending.

Phase 3's voluntary seven-day **raid challenges remain separate**. Their existing
`CivicCompetitionState` and `CivicCompetitionService` compare real future native
raid counters. Phase 5 has its own physical tournament ledger; old raid challenge
results are not reinterpreted as arena victories.

## Playing and organizing

Open **Hunter Tablet → Tournaments**, or **Hunter Society → Tournaments**.
The existing civic interface exposes registration, brackets, divisions, results,
public standings, funded claims and organizer actions. Clients submit choices and
record identifiers; they cannot submit a winner, rank, damage score or wallet.

The world owner can build a venue on a clear, flat **27 × 27 field** in a
registered Overworld country. The complete site must already be loaded, inside
the world border and free of buildings, containers, fluids and other living occupants.
Construction provides a marked ring, stepped spectator galleries and a medical
area. It does not load distant chunks. Starting a bracket requires a clear,
intact, loaded ring.

Venues are explicitly constructed and registered here. Phase 4 city generation
is integrated into the source, but does not automatically place tournament
arenas. Automatic event proposals use existing registered venues.

Example organizer sequence:

```text
/huntertournament arena create Association Arena
/huntertournament create national open B
/huntertournament assess
/huntertournament enter <event UUID>
/huntertournament enroll <event UUID> <native Hunter UUID>
/huntertournament start <event UUID>
```

NPC entrants are actual loaded, willing native Hunters near the venue. They keep
their identities, equipment and native combat AI. Entry reserves them against
incompatible native raids, contracts and other tournaments. No replacement
population is created to fill a bracket. Native hostility, managed-Hunter
targeting and contributed-power target checks recognize the actual drawn pair.
Medical patients remain reserved throughout their protected recovery, including
after the bracket finishes. Spectators remain reserved while assigned to the
gallery; the runtime clears their assignment when its event is no longer active.

| Ordinary command | Operation |
| --- | --- |
| `status` | Active events, own entry, venues and season. |
| `assess` | Register or reassess the current native rank through the Association. |
| `conceal true` / `conceal false` | Change public disclosure independently of combat strength. |
| `enter <event>` | Request entry using the server's canonical identity and eligibility. |
| `withdraw <event>` | Remove an unstarted entry. |
| `surrender` | Concede the current physical bout. |
| `limiter release` | Leave the limiter and receive disqualification. |
| `spectate <event>` / `leave` | Enter the protected gallery or leave seating/recovery. During an active bout, `leave` counts as surrender. |
| `fund <event> <gold>` | Put existing native gold into event escrow. |
| `claim <event>` | Collect an eligible funded prize or unused sponsor refund once. |

Organizer commands are `arena create [name]`, `arena list`,
`create <training|academy|national|international|guild> <newcomer|open> <rank> [arena]`,
`enroll <event> <hunter UUID>`, `start <event>`, `frequency <1–365>` and
`enabled <true|false>`. Administrative actions verify the integrated world's owner.

## Formats and divisions

| Event | Eligibility and results |
| --- | --- |
| Training | Local physical practice. No official standings, titles, prize pool, XP or equipment rewards. |
| Academy | Local newcomer-oriented competition. NPCs need real mentorship/lessons; licensed independent players can attend the public academy. |
| National | Individual entrants from the event's country. Guild membership is optional. |
| International | Multiple countries, subject to current Association license recognition. |
| Guild championship | One representative per native guild. Actual individual bouts contribute guild wins and titles. This is not simultaneous team-versus-team combat. |

Training, academy, national and command-created guild events require the
entrant's registered country to match the event's country. International events
permit other countries subject to license recognition. Academy entrants also
need native newcomer-history eligibility, including in an open division.

**Newcomer** entry requires genuine newcomer history and both unsuppressed and
registered rank at or below the ceiling. Prior official tournament bouts prevent
re-entry as a newcomer across seasons and history compaction. Current native
level and native raid history also participate in server eligibility.

**Open suppressed** divisions admit stronger eligible Hunters who accept the
effective combat ceiling. A God-ranked player is not relabeled a newcomer.
NPCs cannot acquire a beyond-X rank through competition.

Association assessment records the current assessed native rank. Complete the
native Rank Evaluator first if the character is unranked; blank, `Unranked` and
unknown values cannot create or replace a license. The pinned native evaluator
awards E through S. Supported extended player ranks, including God, remain
unchanged when recorded and when entering an open division.

The existing rank sequence remains `E, D, C, B, A, S, SS, SSS, EX, X, GOD`.
`EX` is retained; no incompatible `NATIONAL` rank identifier is added. Official
division ceilings stop at human `X`.

Enrollment snapshots canonical identity, player/NPC kind, name, country, guild,
true rank, registered rank, registration and newcomer eligibility. One identity
cannot enter two active events. Current actor, license, presence and equipment
checks also apply before physical competition. Concealment cannot change the
private eligibility snapshot.

## Brackets and physical outcomes

Brackets use deterministic seeded single elimination. Enrollment order does not
alter the draw. Non-power-of-two fields receive explicit byes, and later pairings
follow prior winners. The model supports 2–32 entrants; organizer events
currently use eight slots.

Only the current unresolved match can complete. Each result retains its match
UUID, round, slot, participants, conclusion, tick and contested flag. Repeated
completion cannot add a victory or pay another prize.

- An observed lethal sanctioned hit produces a **knockout** before death and
  ordinary death loot/rewards.
- A contestant may **surrender**, or lose by leaving the marked ring.
- The time limit uses actual observed damage for a contested non-tied decision;
  an equal result does not invent a winner.
- Limiter release, ineligibility or departure produces a disqualification or
  safe cancellation based on the observed state.
- Missing both entrants cannot create a guessed victory.

Byes, no-shows and a surrender/ring-out before observed engagement may advance or
close a bracket but create no competitive credit. A bracket survivor without a
contested win receives no official title or funded winner prize. Unused escrow
then remains claimable by its original sponsor.

Bout cleanup ends contributed combat leases and removes contributed temporary
summons and owned projectiles. It also removes direct native combat effects,
including control debuffs and defensive buffs that have no contributed-power
lease. The three admitted prematch utility effects—night vision, glowing and
water breathing—are preserved. Effect cleanup requires the tournament's own
suppression marker. Temporary limits do not replace native SLR progression or
Epic Fight/Weapons of Miracles movesets.

The medical area provides bounded timed recovery up to **prematch limited
health**, capped by the current native maximum. Removing a limiter restores no
saved health, absorption or mana. Leaving the medical area ends its protection;
switching suppression is not a healing transaction.

On restart, a saved running bracket with no matching physical runtime is
cancelled. Observed results remain recorded, unused funding remains refundable,
and stale limitation/return markers are cleaned as actors rejoin. No winner is
inferred from elapsed time.

## Enforced limits and reviewed powers

Suppression is a temporary server-issued lease bound to a match UUID. Owned
transient attribute modifiers and native effective-stat/mana hooks apply the
ceilings. Permanent rank, level, base statistics and learned skills retain their
native owners.

The server sends the participant's temporary division and match identity to that
participant's client. This keeps native effective-stat calculations, maximum
mana and the native HUD's periodically refreshed mana cache consistent with the
server. The notification has no serverbound handler and cannot issue a server
lease. Ending the bout or disconnecting clears the client mirror; neither side
restores spent mana.

| Division | Maximum health | Damage per hit | Maximum mana | Effective native stat |
| --- | ---: | ---: | ---: | ---: |
| E | 40 | 6 | 1,000 | 5 |
| D | 60 | 9 | 1,500 | 10 |
| C | 90 | 13 | 2,500 | 25 |
| B | 130 | 18 | 4,000 | 50 |
| A | 180 | 24 | 6,500 | 100 |
| S | 240 | 32 | 10,000 | 200 |
| SS | 320 | 42 | 16,000 | 400 |
| SSS | 420 | 54 | 25,000 | 800 |
| EX | 550 | 70 | 40,000 | 1,600 |
| X | 720 | 90 | 65,000 | 3,200 |

Further limits cover movement and excessive horizontal motion, armor, toughness,
absorption, attack speed, knockback resistance, interaction range, summon
population and construct population. Contributed temporary summons inherit the
same division lease and are removed when it ends. Server damage boundaries
include attributed projectiles/summons.

Equipment is reviewed by exact registry ID and division. Vanilla tiers,
specified Epic Fight gear, and the pinned WoM Agony/Moonless entries have explicit
minimum divisions. Additional items need an explicit
`huntersgates:tournament/<rank>` review tag and still undergo attribute/enchantment
checks. A shared mod namespace is not approval. Equipment is refused, not deleted.

Enchantment levels have division ceilings; unreviewed enchantments are rejected.
Entry rejects unreviewed ongoing potions/effects, flight, invulnerability and
native authority forms. Ordinary protected item use blocks potions, golden
apples, milk, chorus fruit and pearls from bypassing the bout. The actual native
Hunter Tablet remains an admitted held item.

The pinned native **Fighter** class has a narrow admission exception for its
equipment passives. Both the native class registry and saved class value must
identify a Fighter. Strength I requires a reviewed mainhand sword in the native
`minecraft:nsword` tag; Resistance I requires a reviewed shield in the offhand.
Each effect must have amplifier zero, 1–60 ticks remaining, and no ambient flag,
particles or HUD icon, matching the pinned native passive procedure's shape.
Other classes, weapons, effects, stronger or longer buffs, infinite durations
and different display flags do not qualify. Equipment and enchantment checks
still apply, and admitted passives remain under the division's attribute,
effect and damage ceilings. Both combat effects are removed when the tournament
lease ends; the three benign prematch utility effects remain preserved.

Thrown potions are intercepted before impact when their vanilla splash area
overlaps an active protected venue. Effect clouds overlapping that venue are
discarded before their next tick, including clouds created before the event and
clouds growing into it. This closes the instant-healing path that does not pass
through damage events. Ordinary potion effects outside the venue, direct native
healing and eligible contributed abilities retain their own behavior and limits.

Power admission is specific:

- Authorities are ineligible, and mastery has a division ceiling.
- Revive, portal, anchor and phase operators are excluded.
- Domains require at least B division.
- Steal-copy and execute/seal/suppress control modes are excluded.
- Ranges, radii, duration, resistance, reflection and summon counts must fit
  the division.
- Native SLR skill entry points reject techniques that do not resolve to an
  eligible contributed Hunters & Gates technique. Unreviewed native active
  callbacks are denied before their mana or cooldown costs; approved native
  weapon movesets remain available.

Adding currently refused third-party equipment or techniques requires reviewing
and testing their real native behavior. These checks do not certify unknown
future mod content.

## Standings, seasons and conserved rewards

An official contested bout adds one match per entrant. Its winner receives a
win; points are one for participation plus two for a win. An eligible official
champion receives a title and ten additional points. Guild events use the
representative's snapshotted guild for equivalent accounting.

A season lasts ninety native society days. Lifetime records survive season
changes, including newcomer eligibility history. Competition does not grant
native XP, rank increases, rare drops or equipment.

Public names and standings follow current civic concealment; official eligibility
remains private and unchanged. Concealment is public-information control here,
not an invisibility or physical mana-sensing ability.

An official event has at most one sponsor and 1,000,000 gold of prize escrow,
funded from existing native gold. While registration remains open, the same
sponsor may make explicit additional deposits; each deposit debits its full
amount from that sponsor's native wallet. Only an eligible champion may claim its prize.
Cancellation or an unplayed outcome leaves the original sponsor a refund.
Unclaimed money prevents eviction of that event. Settlement remains idempotent
after reload.

Three verified official arena wins and a title also qualify a publicly disclosed
Hunter for existing specialist/guild sponsorships, as an alternative to existing
gate-clear/public-reputation eligibility. The original native sponsor wallet or
treasury, funding cap and fourteen-day sponsor cooldown still apply. The campaign
still requires its next recorded gate clear before payout; unused funding
expires back to the sponsor.

## Scheduling, bounds and persistence

Automatic proposals use the native society clock, defaulting to seven days
between offers. Owners may select 1–365 days. Proposals require a registered,
intact, loaded venue near a real player and consider willing local native Hunters.
Registration opens when the event is created. The scheduler attempts to start
its bracket after one native society day when at least two entrants are present;
stale enrollment that cannot start is cancelled after three days.

No remote fight is simulated for results, money or training. A closed world
pauses; reopening does not replay missed wall-clock intervals.

| Record | Bound |
| --- | ---: |
| Registered venues | 32 |
| Retained events | 128 |
| Simultaneously active events | 8 |
| Entrants per model event | 32 |
| Matches per event | 31 |
| Individual standings | 16,384 |
| Guild standings | 4,096 |
| Issued event identity receipts | 8,192 |
| JSON checkpoint | 32 MiB |

Compaction retains lifetime standings and a replay floor. Issued-event receipts
also prevent recreating an evicted UUID with a newer cycle. Full budgets reject
new work instead of dropping unpaid claims or reusing identities.

The codec checks exact fields, scalar types, canonical UUIDs, duplicate keys,
enum values, collection limits and nesting. It reconstructs deterministic
bracket links and validates result ordering, completion, cumulative points and
retained standings. Malformed/future NBT or JSON is preserved read-only. An
unreadable existing file cannot become an empty replacement.

## Acceptance matrix

| Area | Evidence | Status at this checkpoint |
| --- | --- | --- |
| Brackets, eligibility, seasons, guild standings, replay, escrow, strict codec | `TournamentStateTest`: 17 tests; every size 2–32 reloads after each result | Passed within the 278-test combined Java run. |
| Native health/mana/stat/equipment limits | `TournamentSuppressionGameTests` | Local and hosted native verification passed at the source checkpoint above; final release-source verification pending. |
| Extreme attributes/regen and summon inheritance | `enormousBaseValuesAndResourceRegenerationStayWithinCaps`; `temporarySummonsInheritTheSameHealthAndPopulationLimits` | Local and hosted native verification passed; final release-source verification pending. |
| Native weapons and forbidden operations | `pinnedEpicFightAndWomWeaponsKeepNativeEquipment`; `authorityAndUnsafeDirectOperationsAreDenied` | Local and hosted native verification passed; final release-source verification pending. |
| Native Fighter equipment passives | `nativeFighterEquipmentPassivesPermitEntryWithoutAdmittingPrecastBuffs` | Local and hosted native verification passed; final release-source verification pending. Invokes the real passive producer on its natural cadence, checks class/gear/effect shape, bounded admission and cleanup, and rejects stronger, longer, differently flagged or unsupported effects/equipment. |
| Native callback costs and direct combat-effect cleanup | `unreviewedNativeCallbacksAreBlockedBeforeCostsAndResumeAfterTheBout`; `endingSuppressionClearsNativeCombatEffectsAndPreservesPrematchUtilities` | Local and hosted native verification passed; final release-source verification pending. Checks real native dispatch and direct slowness/resistance without a contributed lease, all three benign effects, and untouched ordinary-world effects. |
| Incoming instant-heal splash and preexisting cloud exclusion | `outsiderPotionsAndExistingCloudsCannotHealActiveTournamentVenues` | Local and hosted native verification passed; final release-source verification pending. Real native projectile/cloud ticks have positive healing controls; an active venue blocks outsider splash and preexisting cloud healing, while outside clouds and direct native healing remain available. |
| Real sponsor debit, escrow, cooldown and gate-based payout | `NativeSocietyTournamentSponsorshipGameTests` | Local and hosted native verification passed; final release-source verification pending. Seeded recorded results are fixture setup, not physical fight proof. |
| Assessed rank preservation and invalid-rank rejection | `godAssessmentAndOpenEntryPreserveRankWhileUnassessedRequestsLeaveRecordsUntouched` | Local and hosted native passed: real-capability GOD assessment, civic save/load, open-E admission, and nonmutation for blank/unassessed/unknown ranks. |
| Client limiter and native API/HUD restoration | `tournamentLimitLeaseUsesBoundedClientOnlyCodec`; `malformedTournamentLimitsFailBeforeClientMutation`; actual rendered `limited_client` / `restored_client` observations | Native and wire checks passed. Client6 completed real cap/clear and unchanged spent-mana assertions; complete rendered acceptance remains pending. |
| Authenticated construction, creation, entry, withdrawal | `NativeTournamentClientProbe` via `RenderedClientSmoke` and strict `verify_tournaments` | Final rendered execution pending. The fixture keeps the real native Hunter Tablet in hand and places its disposable pad inside the participant's existing licensed country; citizenship is preserved. |
| Physical venue and tablet layouts | `tournament_arena` original capture; real tablet app navigation; narrow/wide tournament captures; civic/tab/grid and wire tests | Final rendered execution and original-image inspection pending. The camera stands on a supported platform outside the actual packet-built venue, after client geometry synchronization. |
| Native pair targeting, nonlethal knockout, bystander and clinic protection | `nativePairKnockoutKeepsLoserAliveAndProtectsBystanders` | Local and hosted native verification passed; final release-source verification pending. Checks normal native target retention, real damage resolution, living profiles, no death/XP/gold rewards, immediate end of hostility and continued medical reservation after bracket completion. |
| Ordinary native AI produces actual sanctioned damage | `normalNativeAiDealsRealDamageToItsDrawnOpponent` | Local and hosted native verification passed; final release-source verification pending. Enables the real native AI and observes its positive damage event against the drawn opponent; no test hit or injected winner substitutes for that observation. |
| Player safety and physical conclusions | `playerKnockoutDoesNotBecomeAnAssaultOrDeathReward`; `surrenderUsesTheActiveBoutAndDoesNotRefillResources`; `releasingLimiterDisqualifiesWithoutUncontestedAwards`; `leavingThePhysicalRingRecordsTheObservedResult`; `equipmentChangedAfterEntryIsCheckedAgainDuringTheBout` | Local and hosted native verification passed; final release-source verification pending. Covers native assault/reputation counters, finite resources, result replay, uncontested awards and live equipment changes. |
| Restart, stale limiter, finite refund and quarantine | `restartCancelsAnUnfinishedSavedBoutAndRestoresEntrants`; `prizeEscrowDebitsNativeGoldAndRefundsAtMostOnce`; strict domain/codec and suppression lifecycle tests | Domain and native restart/refund paths passed; final rendered save/rejoin and release-source results pending. |
| Optional Hunter Society absence | Every current `TournamentSuppressionGameTests` method plus the established absent-Society wire suite | Local and hosted absence runs passed; final release-source verification pending. Collector requires each source-discovered suppression method exactly once in both native environments. |
| Integrated Phase 4 city regressions | `city-smoke / rendered-cities`; `independent-city-orders (3)` and `(23)`; `city-disabled-order-control` | Final integrated-source run pending. Requires the optional native runtime, exact-source world reports and original images; the diagnostic control cannot replace either strict generation-order audit. |
| Distribution | Exact production JAR, checksum, compatibility and Test Studio pin | Not activated by this development document. |

Pending rows must be replaced with exact source and evidence only after their
checks pass. A state-only fixture, compile or server startup cannot certify
physical combat, camera feel, original-image quality or deployment.
