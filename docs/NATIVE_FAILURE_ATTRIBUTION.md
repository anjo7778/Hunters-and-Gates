# Native failure attribution

## Original unresolved outcomes

PR231 head `ed0abdcbb5dc1a41d9c364e7ba9c0d1eaf63be1f` and its original merge
execution `433f024581204f9c67c6d9a41f82ccb96edd98d3` have the same complete
tree. The original city and NPC acquisition failures remain failures. This
continuation retains missing observations; these observations do not change
their historical cause or establish a repair.

The city artifact `15970628595` contains 1,114 native cases with one failure:
`huntersgates:family_npc_gate_of_babylon`. Crossfire recorded zero Treasury
hits, target health declining from 500 to 487.42462, and a removed controller
at age 20. Health loss alone cannot attribute a Treasury hit. The independent
native Fighter movement/basic-attack owner remains active in this fixture;
an ordinary earlier hit and the target's native invulnerability window are
a possible interference path, not a proven explanation. The same case
passed in the separate original modern-native profile. No repeated run
replaces the failed city evidence.

The main artifact `15971280430` failed the NPC acquisition's 4,000-tick
post-discovery journey in phase zero. Original boss death, drops and unique
discovery checks had completed. The saved ledger remained discovered and
unissued. That does not identify whether physical core pickup, ordinary
return-portal creation or final party navigation was blocked. Existing
diagnostic lines were longer than the artifact scrubber's 1,024-character
limit and were omitted. Native Cartenon offer eligibility may suppress the
ordinary return portal for some entrants; this is a source-supported branch
to observe, not the established cause of that failed execution.

## Treasury observations

Two required GameTest-only mixins observe the single original
`TreasuryController.serverTick` call to `FamilyExecution.hit` and the original
`LivingEntity.hurt` operation on the exact tracked target. Each wrapped
operation runs once with its original arguments, Boolean result and thrown
exception unchanged. The observations never call eligibility, damage,
cooldown, movement or clock owners a second time.

An exact actor, target and paid controller session records native ticks,
controller age, original results, target health, absorption, invulnerability
time and damage-source identity before and after those operations. A
synchronous active Treasury call identifies its nested target-hurt attempt;
an attacker UUID or a health delta alone does not supply that attribution.
Nested hurt records retain their parent call, because an outer before/after
health span may include an inner operation. Direct health writes outside
`hurt` are not observed. A false hurt result does not by itself identify the
guard that rejected it.

Limits are 16 active sessions, eight nested calls, 128 hit rows, 256 hurt
rows, 512 KiB per sidecar and 64 sidecars per process. Missing, omitted,
unmatched or faulty observations are explicit. Sessions close on probe
verification or cleanup. Their status describes that probe only; original
GameTest XML remains the enclosing case's outcome. The existing 85-tick
observation and `hits > 0 && target_health_after < target_health_before`
predicate remain authoritative. No basic-attack deadline, target geometry,
damage, native lease or invulnerability rule is changed.

Fixed sidecars are written to `addon/build/modern-native-evidence` with the
profile, role and ability in the filename. The original native run manifest
supplies source commit, profile, run nonce and its hash when available; an
environment-only source stamp is labeled explicitly otherwise. City and main
artifact collection retain bounded original bytes and hashes separately
from native XML. A source mismatch or unavailable file remains diagnostic,
and can never manufacture a passing case. Modern-native artifacts already
retain this directory.

## NPC post-discovery observations

The existing return observation is also retained as
`npc-aegis-post-discovery-observations.json`, independently of the scrubbed
log. It includes at most eight rows and 128 KiB, the original fresh-world
nonce and source commit, final fixture phase, original core and live lot
state, current loaded-body geometry, cached native return flags and the
bounded scan of already loaded original portals. No chunk is loaded for
observation. Cached admission is labeled cached; the observer does not call
the admission owner merely to inspect it, because that owner may prune stale
authority.

The same observation is captured before an actual original return
interaction and when a phase-zero fixture closes. Runtime or I/O failures
in diagnostic collection are recorded without replacing the native
interaction or cleanup. The native 4,000-tick post-discovery limit, 16,000-tick
test limit, 240-second wall limit, original portal interaction, physical core
pickup, funded custody and restoration predicates are unchanged. No System
status, replacement portal, forced pickup or synthetic custody is granted.

## Supported rail approach

PR231 journey artifact `15971431753` failed during return-train boarding.
Two retained selected-door samples show a native-valid doorway at
`[424.875, 85.05, -123]`, a horizontally blocked player at x430.3 and
y84 then y83.5, forward held and jump released. The original straight-line
controller checked the low-platform threshold only after no door was
selected. Its close-range jump condition could not help a player more than
five blocks away. The first earlier displacement happened while the player
was crouching with forward released; its precise contact cause was not
captured. Successful original executions of the identical shared rail block
do not remove this conditional control defect.

Rail guidance now reuses the existing bounded `BoardingApproachPath` from
the actual feet. It requests no chunk and changes no terrain. A displaced
waiting passenger approaches an existing supported native platform pad near
the original anchor. An eligible original doorway is approached through
loaded supported waypoints, followed by a short horizontal segment with
actual foot overlap and full standing-body block clearance. Crouch remains
held before boarding. Ordinary jumping is requested only for an already
validated upward path step within the original jump geometry; no jump into
the doorway is added.

The low-height guard now applies before every unmounted rail early return,
including when a doorway is selected. Every route must remain inside that
same safety envelope. Target changes, lost support, blocked movement or
excess displacement invalidate the path. Missing safe geometry leaves the
passenger crouched under the original deadlines. A native rider immediately
releases forward, jump and crouch before any pending authoritative read can
return early. Original native door eligibility, paid admission and actual
server-confirmed riding still decide success.

The existing path helper and AIR guidance are unchanged. This client-only
wiring adds no mirrored unit test; existing helper coverage and source
review do not substitute for an original rendered rail journey. Whether the
generated scene supplies a route inside the unchanged height envelope and
whether the original native boarding completes remain execution questions.

### Original final-waypoint arrival dead zone

PR232 journey artifact `15975261107`, executing merge
`71d7279aa3374ef0dc4eb93dead66fd33cb08bbb` for published head
`f7f4626db584a5c9d13f05f38351b8d090e81373`, failed at the first
international-train boarding step with the original native-schedule deadline.
Its complete retained job log exposes an approach defect that was absent from
the final sixteen-row history. This original failed outcome remains unchanged.

In two same-side open-door windows, the grounded, crouching passenger stopped
near `(-773.431232, 85, -428.777503)` and
`(-773.464847, 85, -428.799237)`. The selected native-valid door target was
`(-774.125, 85.05, -427)`. The log repeatedly reports one supported waypoint; the original planner and
logged feet coordinates identify its source-derived current cell center as
`(-773.5, 85, -428.5)`. The log does not print that waypoint tuple.

| Horizontal squared distance | First window | Second window | Existing condition |
|---|---:|---:|---|
| Actual feet to door | 3.640830448 | 3.673056689 | Pad arrival requires at most 3.24 |
| Actual feet to goal center | 0.081736863 | 0.090778725 | Loose waypoint advance requires less than 0.16 |
| Goal center to door | 2.640625 | 2.640625 | Planner accepts a goal at most 3.24 away |

The goal center satisfies the planner, while the actual feet do not satisfy
`atPad`. Consuming that final waypoint with the intermediate-node tolerance
empties the path before arrival. Replanning selects the same one-point path,
which is consumed again, leaving forward input off. The log records this
sequence in both windows. A separate far-side window lacks enough path
information to assign it this same cause.

Only intermediate waypoints now use the existing loose advance tolerance.
The final supported waypoint remains active until the unchanged actual-feet
pad predicate takes over. Existing crouch, current support, standing clearance,
height, collision, step/jump and native doorway checks remain in their original
order. The generic A* helper, AIR guidance, native operations, schedules and
all acceptance deadlines are unchanged. The rail observation metadata now
reports `computed_timetable_deadline_is_diagnostic_only=false`, matching the
already enforced finite native bound; this is not a timeout-policy change.

This narrow wiring correction adds no test that merely repeats its Boolean
condition. The existing planner has native generated-terrain coverage, and
exact original coordinates and source predicates form the retained regression
witness. The original rendered rail exercise must still establish actual paid
boarding and movement; source arithmetic is not a replay or a passing journey.


## Required validation

The source must compile in the full profile, and the Treasury mixins must
apply during an original native run before their observation path is
qualified. The full city profile is necessary to observe its actual
concurrent native fixture context. A separate NPC acquisition execution must
provide original branch/custody evidence. Passive records explain observed
operations; compilation, a previous profile's pass or the presence of a
sidecar cannot certify the still-unresolved outcome.

## PR232 Arsenal and Red Gate failures

The first original PR232 execution used merge commit
`71d7279aa3374ef0dc4eb93dead66fd33cb08bbb`, whose complete tree matches head
`f7f4626db584a5c9d13f05f38351b8d090e81373`. City artifact `15973296879`
contains 1,114 cases and one failed Arsenal mastery playthrough. After ten
completed encounters, pinning lances left mana at 11,000 instead of paying
the original 440 cost; no tracked construct remained. The message's
`outcome=10` is the completed encounter count, not a native result code.
The original learned/cooldown precondition passed. Its combined post-cast
payment/cooldown assertion failed, but the retained artifact does not
identify the original rejection or exception branch.

Modern-native artifact `15973407507` contains 1,178 cases and one failure:
the surprise Red Gate case exceeded its unchanged 30,000-tick test bound.
The original result did not retain the current wait or phase. Both fixtures
passed in other original profiles, including PR232's main run. Those
passes do not establish the causes of the failed executions. The reviewed
fixture and owner sources were unchanged between PR231 and PR232.

The continuation records Arsenal's original returned/handled Boolean and
the original assertion inputs. The native registry can report handled
after a refusal or a caught executor exception, so that Boolean never
qualifies a cast. Only the existing exact mana debit and cooldown assertion
does. On failure, the fixture reads its current player/witness state and
already loaded regional formations before the existing cleanup. Optional
combat/traversal state is read only from an already existing attachment via
`getExistingDataOrNull`; absence is recorded explicitly. The usual creating
getters and cast-admission bridges are not invoked. Pinned bytecode confirms
the selected existing state getters are passive. Exact owner types and the
declaring class of `isDoing` exclude unsupported third-party overrides from
invocation. Traversal observation scans at most 64 existing actions and
retains at most eight active names, with explicit omissions. Current state is explicitly labeled as a
post-failure observation; it does not claim which earlier guard executed.
All casts, encounter delays, mana preparation, progression milestones and
native acceptance conditions remain unchanged.

The Red Gate fixture caches its current wait label and the Boolean returned
by its original stage-one `holds` call. Its failure listener records the
original stage, clocks, entry inputs, loaded chunk readiness, retained
instance counters, cached decision and native return counters. A callback
failure caches these facts before the original cleanup; a framework timeout
captures them before that listener's cleanup. Observation does not create
SavedData, poll admission again, load chunks, advance the native queue,
change eligibility or extend any clock. Capital readiness is limited to
nine chunks, dungeon readiness to 64 owned chunks, with explicit omissions.

The shared test-only failure writer emits at most 48 fields with 640-byte
JSON payloads, plus at most two diagnostic-fault rows. It writes the first
failure for each of these two fixtures once per process, using `CREATE_NEW`
and a 128 KiB file limit. The existing native run manifest supplies the
source, profile, nonce and manifest hash; unavailable or mismatching stamps
remain explicit. It logs the same bounded rows, and Arsenal also appends
them to its unchanged failed assertion message. Observation failures cannot
replace the original GameTest failure.

City, main and modern-native collection retain those original sidecars,
their hashes and the small original run manifest. A bounded scan also keeps
original `Contributed ability ... failed` and failure-observation log lines
with up to 32 following lines, so the native exception context can survive
even when the full log is too large for the ordinary artifact. Each source
log is scanned for at most 128 MiB, with a 16 KiB line limit and 256 KiB
retention limit; omissions and conflicting previous destinations are
reported. These records never replace the original XML or turn an
unobserved execution into a passing case.
