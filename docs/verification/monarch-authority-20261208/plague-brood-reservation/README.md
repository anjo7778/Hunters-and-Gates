# Plague follow-up resource reservation — December 8, 2026

**The optional custom-cast reservation is implemented and its JVM regressions
pass. The required native colony → Brood prefix still fails. No Partial or
Complete Authority was earned.**

This continues the [infection-protocol checkpoint](../plague-infection-protocol/README.md)
on draft [PR #318](https://github.com/anjo7778/Hunters-and-Gates/pull/318). It
records source-specific local diagnostics, including failures. It is not a CI,
release, installed-pack, autonomous-acquisition or all-nine acceptance receipt.

## Source boundaries and results

| Source | What changed or ran | Actual result |
| --- | --- | --- |
| `667ce381b2985a9e4e8ede78851f62514f63edc4` | Passive fixture trace; production unchanged | GameTest compilation failed on a lambda/local-name collision. No native world executed; no old native outputs were attributed to this build. |
| `f9c9af271ceb448df492a98eacaa985795364e3e` | Corrected fixture trace; tree `55ba6855bd6c1663ead7184ccf8af67af8755e61` | Compilation passed. One required native prefix case executed and failed. First colony observed; no Brood payment. |
| `88df2fd0dd924f47843d4cf68d815dba28bd9403` | Optional custom-cast reservation and three JVM regressions; tree `f20a951b064ef48eeef48f2ff2d5db1a4782a3d0` | Main/JVM/GameTest compilation passed. **104 JVM cases in 19 suites passed**, with zero failures, errors or skips. One required native prefix case executed and failed. First colony observed; no Brood payment. |

Every execution began and ended on its recorded clean source. The later
publication descendant adds documentation/evidence only. The baseline native
manifest confirms unchanged production source and compiled production classes
relative to the earlier `54d63174` execution. The reservation run changes the
two production files and the already disclosed fixture; its JVM test source is
retained in the source commit and its actual XML reports are included here.

The runtime used the complete Temurin 21.0.13.1+2 JDK and the pinned 25-archive
set. Although the launch uses `-PfullPackRuntime=true`, the actual manifest
profile is
`pack-no-cities-no-transport-society-no-food-mods-no-currency-mod-preserve-baseline-no-tacz`.
This is an isolated diagnostic runtime, not installed full-pack acceptance.

## The implemented correction

The original planner sorted the next paid Authority action ahead of ordinary
custom abilities. If that preferred action could not run, it could still spend
the shared native fatigue capacity on a cheaper unrelated custom action. The
earlier recorded example was 84 fatigue, a 21-cost Brood and a 12-cost poison
fallback. The ID-only source/cooldown reservations did not prevent that spend.

`NpcCastPlan` now has an additional budget predicate. For a live admitted NPC
with an accessible next paid ability, an unrelated optional custom action must
leave enough capacity for that preferred ability's full current native cost.
The bridge rereads the registered profile, native tag fatigue and actual costs
before each candidate, including after an earlier failed attempt's callbacks.

The preferred action and existing emergency recovery/charged guard priorities
still reach their original execution and payment gates. Existing retained-source
and future-ability restrictions remain in force. Empty, player, inactive,
malformed, completed-prefix, incoming-event and same-source-only plans create no
new paid-action reserve. An inaccessible preferred ability creates no reserve.
Invalid resource/cost observations cannot authorize unrelated optional spending.

The fix does not change native class selection, support/escape priority, custom
turn alternation, movement fatigue, recovery, costs, cooldowns, damage floors,
target/cast relations, proof protocol or trial deadlines. The reserve protects
one current paid objective; it does not forecast native class expenditure or
reserve a later Brood during a same-source Complete-stage spread objective.

At the exact boundary, an optional 12-cost action is allowed with 33 capacity
and a 21 reserve, and rejected with 32. The baseline Manifestation at tick 195
spent 21 from fatigue 58, leaving exactly 21 capacity. **This particular cast
would remain allowed by the new predicate.** It must not be described as a cast
the fix would have blocked.

## Passive trace and its limits

The fixture adds change-only snapshots during native stages 3/4 and immediately
before/after its existing controlled planner calls. It records tag and profile
fatigue separately, actual cost/delay, readiness and custom-yield state, current
goal, native target and target relation. Unchanged observations are counted with
first/last ticks instead of repeatedly printed.

Additional passive observers retain original-owner temporary cave-spider joins,
later runtime ownership/positions, and Domain versus summon-path damage events.
Lease/cast candidates and completed receipts are reported where available;
multiple live sources remain explicitly ambiguous. Incoming/post HP deltas are
paired only for the same target, tick, stack path and exact `DamageSource`
reference. The native event amount and float-rounded HP delta remain separate.

New observations share a 512-record cap with explicit overflow. Domain and
summon paths each have separate 32-incoming/32-post limits; warnings and body
observations are also bounded. Both completed runs had no diagnostic warning or
overflow. These observations do not create a cast, summon, effect or trial fact.

The fixture still supplies earlier mastery/discovery prerequisites and controls
local navigation, target selection and additional planner invocation timing.
It preserves the original actor, party, instance and consumed fragment. This
remains a controlled native diagnostic, not proof of autonomous progression.

## Native baseline before the reservation

At `f9c9af27`, the original actor was admitted at tick 118. Domain paid 21 at
143. The native state then recorded Slash Dash at 170, and a separate custom
Manifestation paid 21 at 195 while the first infection was pending. Domain
established the qualifying colony at 200, independently reread at 201.

At ticks 217–221, tag fatigue was 79, enough capacity for the 21-cost Brood.
However, native readiness was 222 and the post-custom yield deadline was 249.
At 222, the recorded native skill became Blade of Light and fatigue rose to 99.
Later native state changes included Meteor Fist and Slash Dash. No controlled
before-call snapshot simultaneously satisfied affordability, native readiness,
custom readiness and the yield guard.

The saved Partial attempt was abandoned at 417 with exactly its header,
Domain payment and colony fact. There was no Brood payment, join or summon-path
hit. All 234 controlled calls returned false; the two completed custom payments
were observed through actual native planner invocation. The trace retained 85
new diagnostic records and suppressed 726 unchanged snapshots.

## Native result with the reservation

The final executed source is `88df2fd0`. This fresh run's original body is
`d315917d-f20a-4f2f-aee5-7c44581fa099`, instance
`454c50e8-9d56-4407-9733-5dbb692e4fa7`, and Partial attempt
`8d4e37b8-f53f-44cd-90c0-11bb10fd3162`.

| Tick | Observed event or native state |
| ---: | --- |
| 116 | Original body admitted to the versioned Partial trial. |
| 163 | `poison_1` completed an actual 12-fatigue custom payment. |
| 190 | Native last skill became Meteor Fist; fatigue 39. |
| 215 | Native last skill became Provoking Quake; fatigue 58. |
| 240 | Domain paid 21; the same cast established the qualifying colony in this tick. Fatigue 78. |
| 241 | Colony independently verified; Brood preferred, cost 21, deadline 440. |
| 241–264 | Recorded fatigue 77–79 could fund Brood, but native cooldown remained until 267 and the custom-yield deadline was 294. |
| 267 | Native last skill became Breaker Combo; fatigue 92, next native readiness 292. |
| 292 | Native last skill became Slash Dash; fatigue 98. |
| 317 | Native last skill became Ground Slam; fatigue 100. |
| 342 | Native last skill became Iron Knuckle; fatigue 100. |
| 451 | The saved original attempt was abandoned after its 440 follow-up deadline. |

Domain cast `1a98204c-dc4c-405b-8e94-3da9c566305c` infected original eligible
`slrdungeons:unnamed_thing` target `69cea85d-4e22-4f22-8e87-c5627e6bcd0d`.
This run's actor had native INT 12. The native damage event reported
0.29282254 HP; the independently paired float health delta was 0.2927246, with
no absorption. These are different recorded quantities, not rounded proof.

No further custom payment occurred after Domain. There was **no Brood payment,
no Brood join and no summon-path hit**. None of the controlled before-call
snapshots satisfied all four affordability/readiness/yield conditions at once.
All 249 controlled calls returned false. The trace retained 98 new diagnostic
records and suppressed 771 unchanged snapshots, with no warning or overflow.

The saved journal contains exactly three Partial facts: header at 116, Domain
payment at 240, and versioned colony at 240. It has no qualifying events and
no Partial/Complete progress IDs. Its original NBT SHA-256 is
`dd68d8f742e8d7668900ab2ba57bfc05eee16e63fe3e3345a939d04d99e15605`.
The required XML failure is the live-original-trial assertion after retirement,
not a failed first-colony assertion.

The two runs use distinct fresh actors and encounters. They are not a paired
experiment. The code and JVM boundaries establish the new spending rule; the
native result establishes its remaining limits under real execution.

## Remaining work

Native class actions can still consume capacity during the preserved custom
alternation window. Native movement also has fatigue costs, and tag/profile
fatigue can temporarily differ during recovery. Gross recovery is not a promise
of net recovery while movement and combat continue. The next development gate
is coherent trial resource planning within native action arbitration, retaining
support/emergency behavior and all real costs and deadlines.

Because neither new run paid for Brood, its physical admission, actual target
selection and single-hit damage threshold remain unverified here. Static review
found that ordinary summons independently select a nearby enemy, and Brood must
deal at least 1 actual damage to the colony's original target within 200 ticks.
Those are downstream risks to measure, not observed Brood failures in these runs.

Full Partial/Complete trials, player Authority, Complete spread, all-nine native
earning, autonomous acquisition, rendering, balance and the earlier failed Void
handoff remain open. No main merge, release, installed-pack activation or
user-save change occurred.

## Evidence layout

`runs/` retains each launch, original output hashes, logs, XML, source/class
manifests, fresh-world marker and saved Authority journal where a native run
actually occurred. Deterministic gzip copies preserve their original
uncompressed bytes. `retention-map.json` records their original paths, hashes and
encoding; `artifact-index.json` hashes the complete bundle except itself.

`prior-head-ci/` concerns the prior published `db9fe3eb` only. Its original CI
artifact contains the workflow-scrubbed log, including redacted identifiers.
That evidence is not substituted for the local saved journals or successor CI.
Archived launch/extraction scripts and runtime verification identify how these
records were collected. `receipt.json` summarizes local results with
`ci_receipt: false` and explicit failed native acceptance.
