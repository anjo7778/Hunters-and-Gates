# Phase 4 food and Credits integration

## Native qualification follow-up

The follow-up to `2abcac58` records the failed original gates, source-specific
native corrections, complete rendered travel qualification and evidence recovery
in [PHASE419_NATIVE_QUALIFICATION_FOLLOWUP.md](PHASE419_NATIVE_QUALIFICATION_FOLLOWUP.md).
Its focused results do not certify a later combined source. Merge, publication
and active-pack installation require the complete acceptance sequence below.

## Source and release boundary

The user authorized integration after raising the risk of changing Phase 4's
existing payment system. This candidate reconciles:

| Component | Source |
| --- | --- |
| Published Sans baseline | `d720e76bd64d4cbbfe2e4fda9c7fdd85fd1d8cee` |
| Latest Phase 4 candidate at reconciliation | `0eaeff5456563bf853feda9d4f492ae1a74ffce8` — PR #52, including the Sans baseline, deferred-combat cleanup, native return safety coverage and read-only travel diagnostics |
| Accepted Phase 6 main | `86bfb6838065cc5703cf5fb989d1bc70b76e7c15` — merged PR #190, retaining equipment, workshops, phone services and their original acceptance |
| Completed isolated food/Credits source | `cd81a5cf1149fa64b028465dae60c226738b3818` — draft PR #192 |
| Combined development branch | `integration/phase4-food-credits-20261203` |
| Combined addon candidate | `0.6.0-alpha.4` |

Phase 4's independent branch and acceptance results are preserved.
The separately accepted Phase 6/Phase 4 alpha.2 release branch has the same tree
as accepted main. At the 2026-12-04 05:09 UTC coordination check, both alpha.2
attempts had failed, both publisher jobs were skipped, and no alpha.2 tag,
release, draft or live attempt existed. This clears the earlier active-publisher
hold; refs and publication state must still be checked again before merging or
publishing. The two release candidates remain separate. Published Sans alpha.1
is versioned and hash-pinned; its release API does not report immutability.
The combined alpha.4 candidate must pass its own native/rendered
acceptance before publication and installed-pack activation. No prior isolated
food result or Phase 4 result certifies the combined source.

## Why the earlier draft could not be installed unchanged

The isolated draft globally intercepted Hunter Society's `PlayerGuildFunds`
without preserving the original wallet mode. Existing worlds could therefore
read zero in a newly introduced Credits account even when they had native Gold.
Disabling food or omitting Lightman did not remove those payment hooks. Its old
baseline also did not contain the latest Phase 4 transport implementation.

The integration changes this boundary rather than converting existing balances:

- Production backend configuration defaults to `preserve`.
- An existing unmarked save retains the original native Gold wallet, fractions,
  pending payments and prices; a marked save retains its exact saved authority.
- The native creation screen defaults a genuinely new world to Credits, using
  the actual Lightman personal bank if installed or built-in Credits otherwise.
  Classic Gold remains selectable.
- An owner/path-bound one-shot creation handoff installs that selection before
  the new overworld is initialized. Loading an existing world cannot reuse it.
- Explicit configuration mismatches, corrupt state or unavailable banks pause
  payments without changing ownership or falling back to private System Gold.
- Public labels follow the saved authority, including when payments are paused.
  Client display synchronization never grants payment authority.

The complete behavior, configuration and payment contract are in
[PHASE419_CURRENCY.md](PHASE419_CURRENCY.md).

## Reconciled Phase 4 behavior

Current main's Sans combat and native staff provider remain included. The latest
Phase 4 training commit notification runs only after a successful native paid commit;
deferred combat cleanup remains scoped to the retired session. Both original
native and rendered assertion inventories are retained. Existing rendered
fixtures explicitly select legacy currency when they create their disposable
worlds so the new default cannot rewrite their original Gold expectations.

The latest Phase 4 follow-up keeps the native return destination inside its
authored arena, adds an actually obstructed-return negative and preserves every
original return/health/ownership assertion. Its added travel diagnostics observe
native ticking without changing vehicle movement, chunk loading or journey
limits. Its source and component evidence remain recorded in
[the Phase 4 follow-up](PHASE4_A24D_FAILURE_FOLLOWUP.md); the combined food source
must still pass its own complete matrix.

The combined payment audit adds bounded failure handling for real Phase 4
services. Vehicle seller capacity is checked before buyer debit, and an unexpected
recipient rejection leaves ownership unchanged with a recoverable refund claim.
Refund/revision capacity and private-air charter mutations are preflighted before
payment. Original successful fare, lease, deed, inventory and ownership behavior
remains unchanged.

## Reconciliation with accepted Phase 6 main

While `7fd9ed69` was being tested against the Sans baseline, PR #190 merged to
main. The cached PR base still reported the old commit; the actual main ref
`86bfb683` is authoritative. This successor merges that accepted source and
retains both histories, all distinct native tests, workshop/provider jobs,
required mixins, licensed resources and the existing time budgets.

Shared public services retain Phase 6 fixed-price offers, transfers, savings,
workshops and expanded phone panels while respecting each world's saved currency.
New public amount templates follow that authority; private System equipment and
forge funds retain their original owner. Credits failure cannot fall back to
private Gold. Existing native savings and escrow records are preserved.

The new-world tab retains the original Society controls together with food,
hunger and currency selection, and all five creation/cancellation handoffs.
The accepted training commit and retiring-combat-session guards are retained.
Curios API's exact accepted full-runtime pin is added to the inactive alpha.4
definition, bringing it to 26 artifacts; active pack definitions remain unchanged.

These are integration changes awaiting their own complete source-bound acceptance.
The prior food screenshots, 745 JVM cases, 775 full native cases, 502 Society-absent
cases and 880 preserved-wallet cases belong to `7fd9ed69`/`841ede9a`. They do not
qualify this later source.

### Combined archive size

The accepted Phase 6 CI addon measures 20,762,813 bytes. A diagnostic combined
archive built from that authenticated provider, actual recompiled production
classes and the merged resources measures 21,101,753 bytes, exceeding the old
20 MiB compressed limit by 130,233 bytes. Its 338,940-byte growth consists of
303,021 compressed class bytes, 4,565 other compressed payload bytes and 31,354
bytes of ZIP overhead. Both nested provider archives remain byte-identical.

The publisher's compressed limit is therefore 21 MiB (22,020,096 bytes), leaving
918,343 bytes above this measured archive. The independent 100 MiB expanded-size
and 10,000-entry bounds and all class ownership, Java version, mod identity,
mixin, license, provider and public-byte checks remain unchanged. The diagnostic
archive is not a release artifact or installation pin. The complete CI build
and the subsequently published bytes must pass the same strict inspector.

## Required acceptance

| Gate | What it establishes |
| --- | --- |
| Existing powers/staff/city/modern matrix and Phase 6 providers | Accepted main and Phase 4 behavior, original native assertions, both workshop providers, complete paid travel, generation-order controls, save/rejoin and rendered captures. |
| Full legacy native profile with Lightman installed | The original Gold tests still run against the real native wallet. A separate witness preserves fractional Gold and an independent bank balance, with no numeric mirror. |
| Bank with and without Society | Actual pinned bank ownership, finite public transactions, private Gold separation, correct failure behavior and source-bound native evidence. |
| Bank with city and native transport | Eight native cases cover stock/items/property/lease, paid tickets and exactly-once refunds after native save/load, vehicle purchase/rental/capacity rejection, refund exhaustion, charter exhaustion, savings principal/replay, recipient-owned transfer escrow, and fixed-price original-item trades. |
| Food present/absent profiles | Actual supported ingredients/equipment, finite food stocks, agriculture, workers, courier and diner ownership, persistence and optional-mod absence. |
| Rendered Credits creation/purchase/rejoin | Native selector clicks, genuine fresh-world owner/path, production-created authority before fixture funding, actual item/price change, private Gold preservation and same saved authority after rejoin. |
| Installed release and Windows delivery | The published JAR and exact external food/currency dependencies actually install, boot, save, update, roll back and repair while preserving saves and personal settings. |

The food and currency workflows are reusable required dependencies of the powers
publication job. The two existing Phase 6 workshop workflows also admit this exact
integration head, retaining their Linux/Windows preflight and restart providers.
All four provider executions are required before source merge and release
preparation; the PR has 21 combined jobs plus four providers and three companions.
The workshop workflows remain separate source gates, as in accepted main. Strict verifiers discover annotated methods from the current
source and reject missing/duplicate/skipped cases, stale source hashes, altered
private Gold, changed bank pins and contradictory authority evidence. The
rendered food/currency contract has 46 ordered checks and seven original captures.
Original journey time budgets and assertion predicates have not been relaxed.

### Native fixture follow-up after accepted-main reconciliation

The first reconciled source, `b8888435`, stopped both workshop restart providers
before their six native process trials: the compiled profile included the food,
currency, backend and test-scope dimensions, while the inherited verifier still
expected the older profile name. The subsequently received `1141572f` correction
requires the complete baseline identity in the strict acquisition and restart
verifiers. Its 41 focused controls were independently rerun successfully. The
compiled-profile generator retains every economy dimension and isolated output.

The earlier alpha.2 release run on `86bfb683` also exposed native fixture issues
in code inherited by this integration. Its original artifacts remain attributed
to that source; they do not qualify the food candidate. The follow-up corrects
these test interactions while retaining the actual gameplay checks:

- The in-memory survival client now replies only to keep-alive challenges
  actually emitted by the native listener, through the original native handler
  with the same challenge ID. Its God/NPC fixture still requires the exact player
  and connection to remain live. The original log records a client timeout before
  the NPC helper's subsequent removal; the fixture now performs the normal
  protocol response while retaining the server timeout and test deadlines.
- The single manual fuel-transition test temporarily uses the existing workshop
  opt-out, so the background scheduler cannot independently advance its owned
  transaction during the original 25 native ticks. The Pylon still processes
  real fuel. Terminal cleanup restores the exact prior property, including its
  absence, before the next property-dependent batch runs. All eleven original
  predicates and the 160-tick deadline remain; the surplus assertion now reports
  observed status and quantity. The old XML did not reveal which conjunct failed,
  so the competing-scheduler explanation remains an inference from the source.
- The diagonal traffic fixture services native completion tasks for at most
  one normal 50 ms tick while its original entity-region readiness predicate is
  false. Its original 30-second, 4,000-poll, 4,600-test-tick and 580-driving-tick
  limits remain. The failed predecessor exhausted readiness in 2.522 seconds;
  the next ordinary entity-manager tick must still establish genuine readiness
  before either original vehicle spawns. Vehicle movement and collision checks
  remain unchanged.

The landmark wait correction was already retained from the latest Phase 4
source; the predecessor alpha.2 failure does not establish a new defect in that
different fixture. These follow-up edits still require fresh complete hosted
acceptance, including both workshop providers and the actual God/NPC journeys.

The combined run on `cab50a7d` recorded one native residence-preparation failure
among 877 cases: the unpaced GameTest server exhausted 240 readiness polls in
2.026 seconds, before the hidden-civilian UUID assertions ran. The shared fixture
now services queued native work for a bounded normal 50 ms tick slice while
readiness is pending, then returns for the ordinary entity-manager tick to
consume completed IO. It checks all required chunks and releases only its own
tickets. The 240-poll, 260-test-tick and 35-minute workflow limits and every
gameplay assertion remain unchanged; pending-chunk diagnostics identify any
remaining loading or ticking failure. This correction requires fresh combined
native/rendered acceptance; the earlier partial success is not a release pass.

### Phase 4 training commit reconciliation

Read-only comparison with the later, still-unaccepted Phase 4 candidate
`38c860df285979206fb953d67541f03864ba1b80` identified two obsolete laboratory
notifications retained during reconciliation with accepted main. Ordinary
`PowerEngine.execute` could record an experiment before the native registry's
final payment and cooldown checks. A later funded/profile notification repeated
the existing authoritative notification. The report stores ability IDs in a set;
this finding does not establish duplicate monetary rewards.

The integration adopts only those two exact removals. Its single remaining
`TrainingService.executed` call is inside the original successful native commit
predicate, after useful execution, actual payment and cooldown qualification.
The existing real paid ordinary cast and funded success/failure controls remain.
A new ordinary-cast negative control requires a positive native price and spends
the real mana reserve from an owned construct's actual admission callback. It
requires zero remaining mana, the original ordinary-cast cooldown, and no
laboratory report credit for the unpaid ability. Session shutdown must still
remove the admitted effects through the original cleanup path.

This narrow correction retains the current readiness limits, AIR clock and
retirement assertions, all Credits adapters, and the charter's pre-debit revision
guard. It does not import the sibling draft's alternate fixture timing policy.
The corrected source and added native control require fresh complete acceptance;
the preceding source's checks are historical evidence only.

### Native expectation follow-up to `36d76073`

The original city preflight recorded 1,057 native cases with two failures before
rendering. The retained source, artifact digest and exact failed predicates are
recorded in [the native failure record](verification/food-credits-native-36d760.json).

The new ordinary laboratory negative had assumed that a failed final mana spend
also suppresses native cooldown. Independent inspection of the exact pinned
`SLR1.3.3.jar` establishes otherwise: its ordinary registry discards the spend
boolean and then applies cooldown. The existing addon hooks preserve that ordinary
behavior; funded/profiled casts have a different admission contract. The corrected
test positively checks the native price, actual reserve drain, zero remaining
mana and preserved cooldown, followed by the original paid-report exclusion and
cleanup assertions. Observed mana and cooldown now accompany compound failures.
The production commit predicate and native cooldown behavior are unchanged.

The NPC fixed-price resale case had retained an exact lowercase `gold` string.
The public row now uses the world's selected `Gold` or `Credits` label, so that
literal predicate was false before purchase assertions ran. The test now requires
the same exact whole-lot price with the selected world unit. Its buy/no-auction
actions, owner and quote refusals, original item components, custody, funded
payable, conservation and exactly-once settlement assertions remain unchanged.
The failure now includes actual row text and action verbs.

Two other native failures needed more evidence at that source. The preserved-wallet full profile
failed the original Tanker X-grade axe conservation assertion, although that case
passed in native-modern and the Windows workshop preflight. The existing bounded
money observer now also covers that exact axe/role, and the unchanged final
assertion included both actual balances and cycles. That diagnostic follow-up
retained the 1,000-Gold total, 700-tick native combat observation limit and
800-tick GameTest timeout; that failure did not establish a payment defect or an
ambient-simulation cause.
The legacy workflow also retains those existing single-line observations using
the modern native gate's bounded extractor: at most 128 MiB scanned, 32 KiB per
row and 64 rows/256 KiB retained, with explicit truncation counters and source
identity. This diagnostic collection runs even when the native step fails; it
does not change the native command, verifier or pass/fail result.

The Windows fresh NPC Aegis acquisition reached original boss completion but
stopped in custody phase zero. At most six read-only snapshots now identify which
existing wait is active: original core escrow, original scoped return portal, or
original party navigation. They reuse the original portal results and chunk
predicate observations with their actual observation times. They add no authority
queries, chunk loads, movement or collection calls. All original assertions,
the 4,000-tick stage limit, 16-ticket cap and four-block navigation step remain.
The snapshots also record the actual stored native exit block and its current
entity readiness through read-only, non-loading predicates. Those observations
do not control fixture progress. They let an empty scoped portal query be
compared with the original exit geometry and loading state, instead of leaving
out-of-range and unavailable-exit explanations indistinguishable.

This follow-up corrects two expectations and adds bounded diagnostics and their
artifact retention, with no production, runtime-default, dependency or deadline changes. Neither
the original compound failure messages nor the changed assertions are a
substitute for fresh complete native execution on the corrected source.

### Transaction boundaries and garage observations after `02b2b23e`

The preserved-wallet run on `02b2b23e`/`7eb7c388` executed 1,122 native cases
and failed only the Tanker's paid `argentite_spear` case. The actual purchase
had debited the Hunter from 1,000 to 980. After native combat and the original
20-Gold claim, the seller held 20 and the Hunter held 3,446; the original native
simulation cycle had advanced from 7 to 8. The exact intervening wallet writer
was not retained. The pinned native market can pay daily income and perform
other trades for this living, registered Hunter, so an unchanged global wallet
total across unrelated native time is not a transaction invariant. The passing
targeted legacy witnesses still preserved fractional native Gold, the independent
Lightman bank and the saved legacy authority. Neither those witnesses nor the
separate passing native-modern run erase this full-profile failure.

The corrected shared weapon fixture checks exact conservation immediately after
the original purchase, including its funded seller payable. It retains that
payment's original ID, owner, amount and reason through actual combat and custody
reload. The later actual claim must credit exactly 20, leave the current canonical
Hunter wallet unchanged, and remove the original seller escrow. Repeating that
claim must fail without changing either wallet or any remaining payable.

The spear/Tanker case also performs one real, finite resale before native combat:
a supplier provides a marked original battleaxe for 1 Gold, the Hunter lists the
same unused lot at its native quote, and a second native Hunter buys it with a
finite initial balance. Actual escrow delivery and the supplier's actual claim
must conserve all three wallets, change the original Hunter's balance by exactly
the quote minus 1, and preserve the original spear and its 20-Gold payable.
The control requires unchanged native/game clocks, canonical owners and rank,
and rejects a repeated purchase. It proves a valid independent income path; it
does not identify the historical 2,466-Gold writer. Every original native hit,
wear, sheath, reload, redraw, break, no-regrowth and rank assertion remains,
with the same 700-tick observation and 800-tick test limits.

The same source's rendered journey stopped when the existing native garage
guard refused storage of the owned delivery van. The bus, border taxi, city car
and city taxi milestones had completed; rail and air had not started. This was
an explicit storage refusal, not a journey deadline failure. The retained result
did not distinguish body availability, garage access, the two distance bounds
or passengers at the actual rejected call.

A client-test-only observer now captures the original vehicle, entity and garage
locals immediately before that guard's original rejection. It wraps the existing
garage-access call once and returns the original result unchanged; a short-circuit
that never evaluated access remains explicitly unknown. Pure position, distance
and passenger readings are labelled as observations in the same server call.
At most four rejection snapshots and eight passenger details per snapshot are
logged. Diagnostic failure cannot replace the original rejection. Existing log
scrubbing remains in place; equality flags preserve identity correspondence after
UUID redaction. No production guard, original journey action, movement, chunk
request, distance threshold, clock or timeout changes.

Exact failed-source artifacts and the scope of both corrections are recorded in
[the subsequent failure record](verification/food-credits-native-02b2.json).
All four workshop provider jobs passed on `02b2b23e`, including the original
Linux/Windows acquisition and six-cut restart checks; these do not explain the
older custody timeout or qualify this later edited source. The corrected
transaction checks and injected observer require fresh complete hosted acceptance.

### NPC-first pickup correction after `88998fed`

The Linux preflight on `88998fed` passed exact-source compilation, ordinary unit
tests, the original God acquisition and all 55 native workshop cases, including
the real funded spear/Tanker resale control. Its separate fresh NPC acquisition
failed in the original 4,000-tick post-discovery bound. The four retained custody
snapshots identify the failed branch as original core escrow, before any return
portal query. The exit remained ticketed, entity-loaded and entity-ticking; the
original raid body remained alive and loaded.

At the first snapshot, the NPC's entity tick was 2,404 and the original drop was
two ticks old with its normal pickup delay. Later snapshots show that drop
discarded at age 10, one core in the nearby test player's inventory, and no NPC
escrow. The unchanged NPC collection hook runs on each twentieth body tick.
Vanilla player pickup checks its expanded physical bounding box every ordinary
tick after the original ten-tick item delay. The fixture had left the player
about one block from the drop after assisting in combat, so the player could
collect it before the NPC's next normal opportunity. The retained nonempty stack
on the discarded entity also matches vanilla's post-pickup count restoration.
This explains this source's observed failure; the older Windows timeout lacked
the corresponding fields and is not retroactively attributed to this cause.

The fixture now keeps the same unmounted player outside the original core's
actual pickup volume while its original delay is active. It selects from eight
bounded points in the existing room, requiring collision-free space, a loaded
and ticking chunk, separation of the translated pickup box from the actual item
box, and a distance of at most four blocks from both the player and the drop.
The existing one-step party navigation helper performs the move and preserves
the original live body and party. The original code then positions that same
NPC at the unchanged drop and waits for production entity-tick collection.

If the player already owns the core, or overlapping pickup geometry is first
encountered after the delay expires, the fixture fails explicitly. It never
repairs lost custody. The original drop, delay, every-twentieth-tick collection,
copied-drop and missing-roster negatives, inventory and escrow ownership checks,
4,000-tick stage bound, sixteen-ticket cap and four-block navigation bound remain.
There is no direct successful collection, inventory grant, pickup suppression,
game-mode change or production edit. The narrow Java 21 API compile passed.

The first focused native run of this correction then failed at the unchanged
4,000-tick custody bound. All four new snapshots showed zero player-owned cores
and the original loaded drop surviving to age 4,001 with its pickup delay expired.
The living original NPC remained beside the drop, but no escrow was created.
The original verifier correctly rejected the failed native XML. Its separate
source manifest check authenticated 3,047 source/resource files and 3,371 compiled
classes. This resolves the observed player race in that run and leaves another
collection refusal to diagnose; it is not successor acceptance.

The failed-source artifact, original message, all four snapshot observations and
correction scope are retained in [the NPC pickup failure record](verification/food-credits-native-88998.json).

### Babylon NPC projectile fixture after `88998fed`

The original hosted failure remains recorded against head `88998fed9c189b44e495499c766c185612b13a63`, tested merge `96f8c28b2d83473bb9a2912013f986d301998204`, Powers run `47275474487`, and legacy job `144848186785`. Its 1,122-case XML has one failure: the original Babylon NPC predicate required both a positive Treasury hit count and reduced target health. The target fell from 500 to 487.98077, but hits remained zero and the controller was discarded at age 20 after one volley. The recovered original terminal trace shows 16 retired published channels and live, loaded actor/target bodies. It does not retain the earlier damage-event order or prove which source caused that health loss.

Two focused local comparisons kept the full native dependency profile, the original single family case, native actor AI, and the 85-tick predicate:

| Comparison | Observed native damage | Original verdict |
| --- | --- | --- |
| Original geometry, read-only observer | One Mage incoming 10 at age 26 with zero initial iframes; one Post damage 9.84; Treasury hits 1. No melee or other-source events. | Passed, 3.888 seconds. |
| Temporary controlled melee before the volley | One deliberate original `HunterEntity.doHurtTarget` at age 15 returned true: incoming 13.094657, Post damage 12.885142, iframes 0 to 20. All 16 subsequent Mage-10 attempts at ages 18–20 had iframes 17/16/15, no cooldown bypass, no cancellation, and no Mage Post damage. | Failed the unchanged original predicate, 2.176 seconds: hits 0, health 487.11487, controller removed at age 20. |

The second comparison retained 19 events with no drops, observer errors, or other damage sources. Its later natural melee attempt at elapsed tick 21 was also rejected; only one action was deliberately invoked. Together with the pinned native damage implementation, this establishes that real melee can consume the projected volley through normal invulnerability frames. It reproduces the hosted failure shape, but does not retrospectively identify the hosted damage writer.

The proposed 18-line correction qualifies the existing suspended target for this NPC crossfire fixture by placing that same body six metres higher before the native cast. It checks the complete body against the original arena, native loading/ticking and collision state, width-derived melee separation, the authored projectile range, exact loaded identity, native target eligibility, and actual line of sight. It changes no health, iframes, AI, resources, native damage behavior, timing, or original assertion. The deliberate counterexample action is absent.

The proposal passed a narrow Java 21 API compile in 2.141 seconds with six class outputs and no diagnostics, using the unchanged probe interface, authenticated current production JAR, and the same 159 cached classpath entries. The focused hosted run on `3f9ec056` subsequently passed the original family case in 3.236 seconds with all 25 pinned dependencies. Its actual Mage hit caused 9.84 post-damage, health 500 to 490.16 and one controller hit, with no melee, other-source events, dropped observations or observer errors. The original 85-tick predicate remained. This qualifies that focused diagnostic; complete exact-source integration acceptance remains separate.

Evidence identities: positive trace `4f26556cd6e6a8f41795ed057c40d3c1c68c1cb5a5e0ba6e7729007b73992542`; controlled trace `2d73d4e2a1384c8ff32a3bec61a0707357032afa243155806e5184c407f5ac7a`; controlled XML `1b627a68a3ab3858b61c86cd6cb499912e27d468ed44c6af386743f6626dd58a`; proposed holder SHA256 `3914fe7ce9b03ed02447be709ea4265daedcd1d194d6d6e0306ad63083ebdd8e`.

### Actual NPC collection and bounded return approach

The isolated `3f9ec056` diagnostic retained the actual native collection calls.
On the first observed escrow tick, the original NPC passed eligibility, identity,
all current admission checks, exact drop selection, pickup delay and real line of
sight. Production `collectCore` returned true at drop age eleven. The following
original custody snapshot confirmed the empty/discarded drop, stored original
Hunter-owned core and zero player cores. The observer had no dropped rows or
errors; this run did not reproduce the earlier local collection refusal.

The later wait was `original_scoped_return_portal`. The original player-centered
192-block query ended at X 4100.263091, while the recorded native exit was at
[4109, 97, 4104], outside its X boundary. Its chunk was already ticketed, loaded
and entity-ticking. No portal was observed in that unchanged local query, and the
original 4,000-tick custody bound correctly failed. This identifies the fixture's
missing approach action; the saved exit alone is not a direct observation of a
portal entity outside the query.

The follow-up stops resetting the NPC to the old drop after custody. If no portal
is found and the recorded exit is outside the existing query, the same original
party advances toward that exit through the existing four-block navigation
helper. The next ordinary tick performs the original query again. The fixture
still requires one actual scoped portal and its real interaction; it cannot
spawn one or make an absent portal pass. The original party/body identities,
sixteen-ticket cap, query radius, custody bound and 240-second wall guard remain.
The exact holder passed a narrow Java 21 API compile. Its dedicated NPC-only
follow-up on `9ddfa642` then passed the original case in 17.570 seconds and its
unchanged strict receipt verifier. The actual return, funded frame, awakening,
ward, seven-cycle resale, reload and replay negatives passed in 2,616 native
ticks, with a maximum four-block step and twelve of sixteen allowed tickets.
The actual collector first refused the original pickup delay, then collected
through its original native tick after the delay expired.

This generated exit was already inside the unchanged query, so the positive run
did not exercise the newly added outside-query approach branch. The earlier
local uncollected-drop observation remains separately recorded rather than
being assigned this different cause. Both normal Linux and Windows preflight
collectors retain the bounded actual collection trace for the final source.
These focused observations do not transfer acceptance to the versioned combined
source; its original 28 required checks remain necessary.

The final combined source is planned as `0.6.0-alpha.4`, separating it from the
parallel Phase 4 draft's `alpha.3` candidate. Historical alpha.3 diagnostic
identities remain unchanged. Current refs, versions and active publishers must
be checked again before ordinary publication and pack activation.

### Historical local observations before the preceding hosted run

Before the accepted Phase 6 merge, the main/client/focused-native source sets compiled. The focused build
passed 745 JUnit cases in 155 reports with zero failures, errors or skips. The
preceding complete repository run passed 753 Python cases; subsequent source
reconciliation and delivery changes require the final repository run again.
Canonical asset generation has no uncommitted generated drift, and 104 licensed
asset records/notices pass their verifier. These observations are source-build
and tooling evidence for the preceding candidate. They are not compilation or
gameplay evidence for the accepted-main successor. Exact final-source CI results
must be recorded separately.

## Food and delivery scope

The source supplies all ten food subphases described in
[the food implementation](PHASE419_FOOD_ECONOMY.md). Nineteen original premises
include production sites, distribution, all fourteen requested business types,
physical staff, finite stocks and autonomous eating/commerce. Food/hunger
settings remain explicit; Relaxed is the recommended hunger selection.

Food districts are commissioned by the world owner. Normal Phase 4 city generation
does not yet place a food district automatically. Loaded agriculture/animals and
courier travel retain physical requirements; offscreen processing remains bounded
by owned ingredients and saved permissions. This integration does not claim native
crop growth in unloaded chunks or vehicle-based food delivery.

The inactive alpha.4 pack candidate adds the six reviewed food mods, their three
required dependencies and Lightman to the exact Phase 4 runtime, retaining
accepted Phase 6 Curios alongside them. Safe native
currency templates suppress automatic issuance without forcing a world backend.
Active manifest/lock/overrides remain on the last published accepted version until
an immutable combined release, public-byte authentication and installed-pack gates
complete. Updated delivery-library support must reach Test Studio before a profile
can activate newly reviewed external artifacts or normalized native config files.

Old Gold worlds are preserved, not migrated. There is no currency exchange or
historical-balance split. Separate SavedData/inventory/bank files do not provide
crash-atomic transactions; normal save/reload tests must not be represented as
power-loss recovery guarantees.
