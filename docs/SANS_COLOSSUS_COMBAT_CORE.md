# Sans Colossus combat core — integration status and checkpoint history

## Current integration status — 2026-12-02

Integration source `6b37c95728996733e5cfc771d4da6bed1aec2ff7` combines
the registered native Colossus, earned three-slot roster, owner management menu,
six additional Sans techniques, and saved Eye of Judgment modes. Sans has 43 registered abilities; the
three Colossus slots are instances of one ability. The management screen has
four pages: Roster, Orders, Attacks and Recovery.

The full-pack Java 21 Gradle build and all four source sets compiled. Verification
passed **241 JVM tests**, **499 full-pack Minecraft GameTests**, **295 GameTests
with Hunter Society absent**, and **239 Python tests**. The native executable
sources last changed at `e634d4c2`; its complete tree is identical to the tested
`39fc4dd4` tree. The subsequent `6b37c957` integration adds client-test code and
its evidence verifier without changing production, JVM-test or GameTest sources.
Generated-content verification reported 74 families and 296 abilities with no
drift; all 67 licensed asset records and required notices were verified.

Actual registered menu packet dispatch now passes, including owner tokens,
selection, settings, replay, dormant slots and replacement-source rejection.
Scripted native encounters earn the second and third certificates through real
damage and upkeep; the dual-source case consumes actual native mana potions.
The new client fixtures require six management-menu captures and fifteen Eye
captures, including actual save/rejoin. Their current rendered acceptance is
tracked in [development PR 69](https://github.com/anjo7778/Hunters-and-Gates/pull/69)
and remains a required promotion gate. The older published `686157f` source passed
its own rendered contract (3,650 checks, 444 screenshots, 296 abilities); that
result does not cover these newly added client fixtures.

Natural-world mastery playthrough, crowded multi-body balance, playable native
Osteoforge, Job/Authority trials and full-family acceptance remain unfinished.
This is a development integration, with release and Test Studio promotion pending.

Earlier checkpoints below record the state at each original implementation
stage. Their one-body limits, unregistered components, separate branches and
pending local compilation describe those stages, not the current integration.
Checkpoint eleven and the current verification receipt supersede those statuses.

## First implementation checkpoint — historical

This PR adds a dependency-free Java 21 combat scheduler, not a registered Minecraft summon or a completed Colossus. It is scoped to the Sans lead branch. The existing shared wolf/stag summon bodies and family extension controllers have finite lifetimes; the latter also have a four-block registration bound. Do not reuse those finite lifetimes for a sustained dragon or weaken the bounds of unrelated families.

## Rules and integration contract

- Native paid initial admission and world budget must precede admitPaid. The scheduler does not authorize casting, create bodies, or own a resource ledger.
- The server must call advance once per world tick with currently valid, paid owner leases and the earned concurrent limit. Remove returned bodies immediately. Follow the existing owner/session cleanup on unload, death, logout, dimension change or revocation.
- Per summon, 1% maximum native mana every 20 ticks, even on Hold. Zero or failed upkeep dismisses; newest first on insufficient combined upkeep. No fixed lifetime while paid and retained. Missing a full payment interval cannot be caught up for free.
- Claw, bite, tail and physical slam have zero extra mana cost. Only the beam pays 4% native maximum at fire, after one-second telegraph, with the next upkeep reserve retained. Independent cooldowns, shared recovery within a body, and staggered beam starts across bodies. Commands cannot reset committed recovery or replay a strike ticket.
- Follow, Guard, Attack, Hold, Ride and Land command intent is represented; actual navigation, collisions, target geometry, safe dismount, native damage and animation must be implemented by the entity owner. Ride requires explicit attack input. Dismissal is an owner operation, not a free cast.
- The future adapter must debit actual HunterMana through the native server-thread authority; no private mana pool. The integer cost path rounds up and fails closed if an amount is unrepresentable. Uncapped-stat native numeric support remains a separate integration check. Recovery survives replacement within the same owner session; persistent health and native resummon cooldown still need the entity/ownership integration.
- Do not register a usable new ability until exact native paid admission, level 50 + Advanced mastery, sustained attackable body, commands/AI, real hitboxes, dragon model/beam alignment, and cleanup are verified. This PR changes no stable ability IDs, assets, generated catalog or release pins.

## Verification

The two Java files were compiled directly with Java 21 and the standalone checks executed: 3,665 passing assertions, including 3,600 simulated tick checks over three minutes of funded idle upkeep, plus physical versus beam payment, limits, cancellation, stale tickets, stagger, failed payment and invalid numeric inputs. The same checks are wired into JUnit. These are component checks using a mock native balance, not Minecraft gameplay or native payment acceptance. Full Gradle build, native server/client integration and Test Studio release remain pending.

## Second implementation checkpoint

- The prepared `ColossusNativeRuntime` adapter calls the repository's existing native `HunterMana.current/maximum/spend` API. It accepts only a live, exact, funded Sans controller belonging to the same player, world and cast session; it rejects free-cast mode, unrelated sources and invalid ownership. It is not registered or invoked yet. The existing finite anchor must be replaced with a reviewed sustained admission/lifecycle before use.
- `ColossusBeamGeometry` computes a bounded world-space ray from a supplied animated mouth position, clips it to the supplied unobstructed distance and checks actual target bounds against the same centerline. Unloaded/unknown geometry must supply zero. The entity and renderer must supply the real mouth transform and server block trace; this helper does not perform them.
- The native runtime requires a single owner-session instance, server-thread tick ordering, real earned capacity, and entity-managed health, persistence, AI and movement. Neither a new ability ID nor an unlocked summon is introduced. No global combat or enemy-scaling change.

### Local verification receipt

Java 21 standalone compilation and execution: combat controller 3,665 assertions, beam geometry 319 assertions (26 directions, origin/range, target bounds, blocked endpoints, invalid numeric inputs). Geometry checks are also wired into JUnit. The native adapter is source-reviewed against the existing API but not compiled against Minecraft/SoloCraft here. No in-game verification, native payment proof, merged build or Test Studio activation is claimed.

## Third implementation checkpoint — attackable body and motion

- Added native `ColossusBody` (PathfinderMob), separate paid `ColossusLeaseAnchor`, owner-session scheduler retention and swept-volume movement. The anchor checks standard level 50/Advanced mastery, paid funding, ownership and safe body geometry; cleanup retires the body. Native finite controller lifetimes remain unchanged except a narrowly guarded, explicit funded Sans Colossus opt-in.
- Body source includes follow/guard/attack/hold/land intent, collision-aware local ground/flight step selection, target protection, physical strike geometry, a shared synced mouth-ray frame and paid beam resolution. The physical damage attribution and native stats require real integration verification. There is no arbitrary lifetime on the paid anchor. One body is allowed pending earned multi-summon challenges.
- These classes are not yet registered with the entity/ability catalog. A real renderer/model, native registration, paid spawn rollback/transaction review, safe mount/dismount, durable health/defeat recovery across sessions, navigation around complex geometry, compression-aware level eligibility and real native tests remain blocking. Session-only health retention is not a durable anti-healing guarantee. Current follow motion is local obstacle avoidance, not full pathfinding. No other family is made persistent.
- Local Java 21 compilation and execution of the exact motion source/check files: **3,652 assertions passed**. Git blob identities must match the verified files. Minecraft-linked body, anchor and native runtime source has not been compiled against the pinned dependencies; no gameplay acceptance is claimed.

## Fourth implementation checkpoint — original skeletal rig

Added original procedural bone geometry (no donor assets), 12 articulated joints, skull/eye sockets, swept crests, open rib cage, teeth, wings, claws and segmented tail. Two mesh budgets: 15,552 close and 5,328 distant triangles. The renderer reads the authoritative phase and mouth/endpoint frame, and uses the saved Sans material palette. The model shares the default mouth transform with the body and aligns the skull to the actual synchronized ray during charge/fire. Wings/limbs/tail and jaw pose are driven by the existing flight, walk and attack phases. This is a first-pass model; it is not a verified HD art result.

Java 21 local run: 21,593 assertions passed on the exact rig/check files (Git blobs d8631ba261ffff239a67a9e01b4d46c3f0909872 and 7949a995a24efac1c49c6c02832467d15cb48866). Checks include 26 directions, all joint bases, mesh face integrity and attack pose differences. The Minecraft-linked renderer is source only and still unregistered, because native entity registration, paid admission, safety, full client rendering, art review and release checks remain pending. The environment has Java 21 but cannot resolve GitHub from the build container; pinned dependencies are not available for a full native build. No installed game, pack pin or other family was changed.

## Fifth implementation checkpoint — recovery, riding and registrations

Added a versioned player attachment with copy-on-death health fraction and a world-time defeat recovery deadline. Ordinary dismissal/rejoin cannot intentionally refill a wounded body. Defeat recovery is a proposed 60-second world-time delay with 25% starting health; only admitted bodies update the saved state. Unknown versions fail closed. Native save, clone, logout and canceled-spawn behavior still require real tests.

Owner-only mounting and native input intent are wired to the body. The first implementation limits mounted movement to loaded swept volumes with standing passenger clearance and a nearby revalidated supported dismount. Forward plus look pitch controls climb/descent; no automatic attacks are admitted while riding. Voluntary dismissal refuses unsafe dismount; forced lease retirement still uses native dismount/fall behavior if the terrain changed. High-altitude travel, mounted explicit attacks, complete emergency dismount guarantees, input/network and collision verification remain pending.

The body and paid anchor types, attribute listener, dormant family handler and client renderer registrations are now written. Both types are unsaved and cannot be summoned by commands. No native catalogue skill is added yet: real funding, body admission rollback, movement, riding, save/rejoin, target protection and visual acceptance are required. Other family runtimes are unchanged. A separate commit synchronizes only the previously stale Spirit Arsenal derived records from their existing authored JSON, addressing the exact three catalogue-drift errors reported by workflow 46923663029 without changing authored content.

Java 21 local tests on exact source blobs: 3,017 recovery assertions and 35,678 riding-input assertions passed. These verify recovery math, codec, time lock and bounded input/movement selection, not Minecraft gameplay. Native-linked source and registrations remain uncompiled until the hosted build passes.

## Sixth implementation checkpoint — approved mana reconstruction (supersedes timed recovery)

- Removed free timed defeat recovery. Version 2 stores exact health fraction; valid version 1 data migrates without healing. A defeated record remains at zero indefinitely until a paid reconstruction successfully joins the new body. Unknown versions are preserved.
- Existing paid anchor keeps its ownership, capacity, attack recovery and upkeep while reconstructing. Defeat attempts one 18%-of-maximum native mana debit; if denied/disabled, dismiss. After 80 ticks, revalidate placement, join a body at 25% health and consume the durable defeated state only after successful admission. No attacks without a body. No paid ticket survives lease loss. A deliberate recast of a defeated body uses its exact native initial payment, not an extra 18% debit.
- Ordinary repair costs 1% maximum mana for up to 5% health. Proposed repair intervals: low 4s, normal 2s, high 1s. Default optional-spend reserve 25%; preserve at least the next upkeep bill even at reserve zero. Beam consumes its original 4% only; check settings and reserve at both windup and fire. Physical attacks and movement unchanged. Mandatory upkeep continues independently of optional reserve.
- Persist owner-only repair/reconstruction toggles, reserve, priority and beam mode. Added `/huntercolossus status|repair|reconstruct|reserve|priority|beam` command interface; graphical controls and manual mounted beam input remain pending.
- Exact paid initial cast guard reads the completed existing native funding receipt; expected amount is captured at native admission preflight. The native registry's actual percentage-cost configuration still must be implemented and tested BEFORE adding the catalogue skill. Wrong-price or free casts cannot spawn the body. No player-facing summon ability is enabled. The existing single-body earned-cap restriction remains. Visual bone assembly/regeneration, transaction rollback, native tests, release and Test Studio are still pending.
- Locally compiled with Java 21 and executed `ColossusRecoveryChecks`: **2,845 checks passed**. Exact source blobs: f4b146dbc437dda6846b35f5024783fb26d3e868, bda5b5b6d6cf4e01fe0e9f5e4cead7cf019d1ce5, 5c6d0f60f8e98157bf591b55e78a8db38031ce80. Tests cover saved-data migration, paid reconstruction timing and one-use completion, repair interval and costs, reserve, invalid values and settings. Native Minecraft integration is source-only; no full build or gameplay success claimed.

## Seventh checkpoint — native skill candidate, command routing and initial assembly

The development branch registers `sans_gaster_colossus` as a canonical native skill, standard level 50 plus earned Advanced mastery, player-only. The native registry cost hook targets only that stable ID and captures the rounded 18% amount for the invocation. The initial guard and committed receipt require the same native debit; normal native cooldown is 600 ticks. Native band metadata is NOMINAL for compatibility; the tooltip states the percentage. Cost and gating changes are unverified against the native dependency until CI executes. Compressed caps, UI cost preview and higher native numeric widths remain open.

Owner-only commands now reach live paid sources: follow, guard, attack, hold, ride, land, dismiss, strike <claw|bite|tail_sweep|ground_slam|gaster_beam>. Manual attacks share the actual scheduler, target checks, attack recovery and resource policy; there is no direct damage or free extra beam path. Initial geometry assembles over 22 ticks and cannot initiate an attack or mount before completion. The same initial assembly follows a paid reconstruction; full destruction and pre-body rebuilding effects remain open.

Added native survival GameTest for level 49/50, actual exact payment, insufficient mana, idle upkeep and cleanup; generic player matrix and rendered-client probe require actual owned body and renderer. The new ability is intentionally not used by NPCs; existing legacy NPC regression cases remain intact. Native gallery fixtures set the appropriate level instead of bypassing the gate.

**Actual local verification:** Java 21 compiled and executed `ColossusSkillRules.java` and `ColossusSkillRulesChecks.java`, 60,009 assertions passed; expected Git blob hashes bd13e083965a314651d1124c2383e39c1e8ee1d2 and 4598bf755c1a24b278614a3aeb9fbb94c2f39bb8. These are pure numeric and eligibility checks only. No native compilation or in-game evidence is claimed. The full Minecraft build is not executable in the local container because the pinned dependencies are absent and GitHub cannot resolve there. Do not merge, publish, or activate this candidate until exact hosted native and rendered-client gates succeed.

## Eighth checkpoint — owner management interface (stacked development PR)

This follow-up branches from the exact seventh checkpoint c5bc344d8e289cfee9cfc6377b863f21a7b5b52f without changing its running workflow. It adds `/huntercolossus menu` on compatible clients: three pages for orders, explicit aimed attacks (including riding) and recovery preferences, real server health/mana percentage/status refreshed every two seconds, and an explicit Apply/Revert settings draft. The server rejects stale settings baselines, unknown save versions, non-Sans users, foreign menu tokens, replayed requests, arbitrary action/target strings and excessive request cadence. The existing owner anchor and native scheduler remain the sole execution and payment owners. No packet creates a summon, grants mana, changes mastery or accepts client damage/positions. The menu supports the current one-body runtime only; no additional summon challenge is granted.

The dependency-free menu protocol and its checks were compiled and executed in Java 21: **4,065 assertions passed**, exact local Git blobs 88037ada74370c61a43f6f5a2391861e04e63749 and e8b98cc077fd5bfb0dfe9eb69391630e1bebbc52. This validates parsing, bounded fields, sequencing, replay, rate limiting and expiry; it does not prove actual networking or GUI rendering. Native compilation, actual menu save, denied-owner packet and rendered-client checks on this follow-up remain required. Neither the current Colossus PR nor this branch has been merged or released by this checkpoint.

## Ninth checkpoint — earned simultaneous Colossus capacity

Stacked on the verified one-body commit c5bc344d8e289cfee9cfc6377b863f21a7b5b52f (workflow 46933472020 passed native and rendered gates). The new roster preserves v1/v2 health as slot 1, independently saves up to three health fractions and permanent sequential certificates, never saves live entities or native payment tokens, and fails closed on unknown versions. Effective capacity above one requires earned Transcendent mastery. Pending slots reserve before native join callbacks; every additional body is a distinct full native 18% paid cast using the existing native cooldown and the shared construct budgets. The sole capacity exception is scoped to the exact funded Colossus handler, not other families. A shared scheduler debits 1% per body per second and staggers beams, retains stable slot cooldowns, and retires newest bodies when combined upkeep cannot be paid.

Proposed certificate objectives: first, 60 actual paid combat seconds plus 10 confirmed hits against 3 distinct naturally encountered hostile targets; second, 120 paid combat seconds per dragon with both alive and recently fighting, at least 20 confirmed hits (minimum 5 per dragon) across 5 distinct hostiles. Idle casts, neutral targets, farm-tagged targets, other summons, and repeated same-tick receipts do not count. Unfinished progress is session-local and resets on relevant dismissal/logout; earned certificates persist. The owner can view all slot health/status and select an active slot with `/huntercolossus select <1|2|3>`. Menu branch #62 is deliberately separate and will need a roster-aware selector when integrated.

Local Java 21 actual checks: 5,211 roster/certificate checks and 3,665 original combat-controller checks passed; exact committed roster, mastery and checks blobs bd0eb4bbfd34cc54f5deaa802c7c6efe3e943572, 7f7b24a9a5c0dfdf741e803bd3f1d5afc40443a8, 5e1a8d4fc0e48ada007a870c237d92393cd76976; changed combat controller blob 94b175ef3cc4eb73ee327bfb0b71a56138113a21. Native multi-body GameTest uses a restored earned-certificate save fixture, not manufactured runtime payment. Full native challenge playthrough, menu integration, save/rejoin and actual multi-body rendered acceptance remain unverified. No release or Test Studio changes.

## Tenth checkpoint — management of the earned roster

The management and mastery sources are reconciled. `/huntercolossus menu` now
shows a Roster page with the three stable slots, each slot's own saved health and
live phase, the earned simultaneous capacity, and the server-owned selection.
Earned dormant slots can be inspected; locked slots cannot be selected. Orders,
aimed attacks, riding and dismissal use only the selected active paid source.
A dormant selection does not silently redirect commands to a sibling. Recovery
preferences retain their existing owner-wide scope and are labeled as shared.

Menu protocol version 2 sends exactly three bounded display records. The
server remembers the selected slot and source UUID it last showed, and refuses
an order if external selection, dismissal or replacement changed that source.
Client packets cannot supply a target/source UUID, arbitrary slot index, health, capacity,
damage or payment. Existing menu tokens, sequence/rate checks, settings baseline,
owner/eligibility checks and the native anchor's execution/payment checks remain
in force. Opening or selecting a roster slot grants no summon or certificate.

Actual local Java 21 compilation and execution: **4,096 menu protocol checks
passed**, including source replacement, stale selection, dormant targets,
capacity/order/health bounds and the existing replay/expiry cases. The native
paid multi-body fixture now additionally checks the roster snapshot, locked
selection, independent third-source Hold/Dismiss, no redirect after dismissal,
unchanged native mana and preservation of an unknown save version. Those new
Minecraft assertions passed in the combined 489-test run at `f61ff9cf`.
At that checkpoint actual menu packets and rendered GUI interaction were still
unverified; checkpoint eleven adds the packet coverage and client scenarios.
No release pins or Test Studio instance were changed by checkpoint ten.

### Tenth-checkpoint verification commands — historical

Run with Java 21, Gradle 9.2.1 and the hash-pinned full-pack dependencies:

```text
# From addon/; the local run used an isolated populated Gradle cache and --offline.
gradle --no-daemon -PfullPackRuntime=true build compileGameTestJava compileClientTestJava runGameTestServer
# From the repository root.
python -m unittest discover -s tests -v
python tools/family_content.py generate --check
```

The JVM XML reports 234 tests with zero failures, errors or skips. The fresh
`addon/build/gametest-world/gametest-results.xml` contains 489 cases with zero
failures or errors; the server reported all 489 required tests passed. Generated
content verification reported no changed outputs. The rendered client was not
run locally because this environment has no Xvfb display runner; hosted or
interactive client verification must still exercise the current source.

## Eleventh checkpoint — native earning and registered packet acceptance

The first certificate case starts with one slot and earns the second through a
paid cast, actual hostile damage and sixty paid combat seconds. Idle upkeep and
a farm-tagged hostile do not manufacture progress. The dual case restores only
the previously earned second-slot prerequisite, waits through the ordinary native
summon cooldown, and sustains two separately paid sources. It requires 120 paid
combat seconds per source, at least five spaced hits per body, twenty total hits
and five targets. Four native mana potions are the only supplied restoration
inventory; actual item use must consume each used potion and restore exactly its
native amount without overfilling. A pre-completion checkpoint meets the hit and
target objectives while still refusing the certificate on duration. Losing
either source clears unfinished dual progress. Earned capacity survives
dismissal and cast-session cleanup, and certification creates no free summon.
These are deliberately scripted native encounters, not a natural-world playthrough.

Two packet GameTests open the real owner command, encode and decode Minecraft's
registered payload envelopes, dispatch through the native server listener, and
observe responses actually emitted by the mock transport. They exercise foreign
and superseded tokens, replay/rate limits, locked/dormant selection, stale saved
settings, actual paid source replacement and packet-driven orders/dismissal.
The three-slot certificate fixture used by other roster tests remains explicitly
separate from this earning evidence.

Two hosted `686157f` builds exposed an older NPC fixture losing its controlled
target between native movement retries. The test-only correction reacquires only
the still-valid Trial target before the ordinary native decision. Positive and
negative native regressions require real paid movement/decoys and reject missing,
removed or neutral targets. Production behavior, retry budgets and existing
outcome assertions are unchanged.

Current verification commands, with Java 21 and the pinned full-pack dependencies:

```text
gradle --no-daemon -PfullPackRuntime=true build compileGameTestJava compileClientTestJava runGameTestServer
gradle --no-daemon -PfullPackRuntime=true -PwithoutSociety=true runGameTestServer
python -m unittest discover -s tests -v
python tools/family_content.py generate --check
python tools/verify_asset_library.py
```

The full native XML contains 499 passing cases; the optional-dependency-absent
XML contains 295. The JVM XML contains 241 tests with zero failures, errors or
skips, and the Python runner reports 239 passing tests. The new client evidence
contracts have adversarial parser tests and compile with the pinned runtime.
Actual client execution must still load their mixins, interact with the menu,
submit Eye vertices, capture real PNGs and complete the real save/rejoin sequence.
Local graphical execution is blocked by the runtime's denial of Unix display
sockets; the hosted Xvfb workflow provides that execution environment.

## Twelfth checkpoint — real menu input timing

The first hosted attempt on `fd1cbd62` reached the real Roster, Orders, Attacks
and Recovery captures, then stopped at the Apply click. The screen's normal
two-second refresh started between the fixture's separate readiness and input
steps, temporarily disabling the button. The captured controls fit their real
480-by-270 GUI; this was an input scheduling race in the fixture.

Client-test correction `86f8679d` checks readiness and performs the actual mouse
or packet input in one client-thread polling call. A pending refresh continues
the existing wait. Active/layout guards, one send per action, correlated real
responses, all capture requirements and existing timeouts remain intact.
Production behavior is unchanged. The corrected fixture compiles against the
pinned runtime; its 28 menu-contract and 60 broader client-evidence tests pass.
The development PR tracks the required new graphical execution, including the
two remaining menu captures and Eye scenarios not reached by the first attempt.

### Reconciled protocol-3 candidate

Retains the newer PR 69 native earning, actual packet and rendered menu/Eye acceptance fixtures, and the PR 72 viewed-slot/source UUID echo guard. The registered packet and rendered probes now submit the v3 source fields. An additional native regression sends the retired source UUID after the replacement has already been shown; the delayed order must not act on the replacement. Dormant orders are refused at the stricter displayed-source boundary. The synthetic verifier fixture reflects that denial; no observed screenshots or runtime receipts are claimed for this source. All exact-source verification gates remain required.

### Protocol-3 rendered request pacing

Hosted retry 46959040661 failed at the actual `select_dormant` response with `Request refused: RATE_LIMIT`. Production uses four native server world ticks between admitted requests; the existing client fixture could submit the next request once four client ticks elapsed, while the integrated server was behind. This test-only follow-up passively observes every actual menu request at the server handler and samples the same owner's world clock on real server ticks. The existing atomic click/packet poll now also waits for the unchanged native request interval. No server tick, sequence, rate limit, menu state, packet response, or proof is synthesized. All original response/capture and native negative assertions remain enabled. Exact-source build and rendered validation are still required.
