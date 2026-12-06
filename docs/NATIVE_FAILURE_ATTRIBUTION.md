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

## Required validation

The source must compile in the full profile, and the Treasury mixins must
apply during an original native run before their observation path is
qualified. The full city profile is necessary to observe its actual
concurrent native fixture context. A separate NPC acquisition execution must
provide original branch/custody evidence. Passive records explain observed
operations; compilation, a previous profile's pass or the presence of a
sidecar cannot certify the still-unresolved outcome.
