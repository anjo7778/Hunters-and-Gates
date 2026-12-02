# Chakra — implementation status

Owner: `physical-energy`. Stable family ID: `chakra`.

Full-family acceptance: **pending**. Preserved registration, starter or component
evidence does not establish complete moveset, mastery, Transcendence, Authority,
fusion, balance or performance acceptance. Keep unverified content explicit.

## Preserved checkpoint row

| Chakra | Chakra Threads; Chakra Spiral; Chakra Authority | chakra_authority — signature | Passed locally | Passed locally | Pending |

## Lane evidence

Record source SHA, commands, native outcomes, rendered artifact links, counters,
cleanup/save checks and remaining shared-interface requests here. Do not commit
runtime worlds, private logs, credentials or third-party mod JARs.

## Physical and energy lane — first contribution

Branch point: `09715a8d83e702d53210b8a11a768352b99ec642` (verified READY).
Branch: `power/physical-energy`; PR target: `feature/complete-power-families`.

Family asset research is **in progress**, recorded in `research.json`. Matching mod candidates, permission exclusions, retained licensed sprites and missing visual components are explicit. No new donor assets or gameplay dependency were imported. In-game visual completion is not claimed.

No new executable techniques are claimed in this preparation wave. All three inherited native skills, saved IDs/names and five mastery challenge IDs are preserved. Complete moveset, unique Transcendence and family-native/rendered acceptance remain pending.

### Concrete shared-interface requests

**PHY-004: Cancel only one controller-owned canonical effect/channel.** Existing exact-lease releaseControl/releaseControls already cover source-owned controls. Reviewed barrier/status cancellation and paid channel replacement remain pending with the lead.

Input: Existing canonical source lease plus owned effect handle, reason, and any permitted paid channel replacement.

Expected result: Immediate source-specific cleanup while unrelated status contributions, skills, mastery and native cooldowns remain intact.

Acceptance: Severed Chakra threads release their targets immediately; switching Ki attack/screen/movement removes the old channel and never duplicates paid allocation or refunds spent energy.

**PHY-005: Native attributed resource/recovery transfer transaction.** Current family SPI supports native upkeep, but has no canonical ally transfer or confirmed-wound conversion transaction across player mana and managed-NPC fatigue owners.

Input: Hostile source receipt, finite actually-paid input, conversion loss/cap, eligible consenting ally, source lease and native reserve policy.

Expected result: Native-owner-approved transfer or recent-wound recovery without directly writing MP/fatigue/HP ledgers or introducing another energy pool.

Acceptance: Self/ally/own-reflected input cannot refill; transfers cannot form positive cycles; at-cap output wastes/declines rather than creates energy; NPCs need no fabricated player mana.

**PHY-009: Shared research fixture must accept honest worker research.** Repository test test_current_74_family_scaffolds_are_honestly_pending_and_pure in tests/test_family_research.py requires every real family record to be pending with zero candidates. Mandatory worker research necessarily breaks that assertion.

Input: A valid family research.json with status in_progress, documented rejected mod candidates and reused hash-verified shared assets; no new art.

Expected result: Test scaffold initialization/purity on an explicit fresh fixture, while real source checks validate legal statuses, canonical references and evidence without requiring untouched pending records.

Acceptance: Run python -m unittest discover -s tests -q after research is authored. Current run: 174 collected, one failure at this assertion, one Windows skip. No worker edit to shared tests is made.

These requests are content contracts for lead review, not independently implemented shared engine replacements. Family code must not fabricate guard/trial receipts, mutate native resources directly, grant Authority, or introduce a second persistent character owner.

### PHY-009 resolved by the lead

The lead published `516617f44f3dc761f81119239452f297c2bb5a1c` before this contribution PR. This lane has now consumed that exact correction together with the READY attestation. It tests fresh scaffolds separately from valid real research progress. No worker-authored shared test or engine change was made. The earlier failing run remains historical evidence; a full repository rerun follows.

## Preparation verification receipt

The first contribution's repository rerun passes: 175 collected cases, zero failures and one Windows skip. Generation, inherited IDs/names, asset hashes and packaged notices pass. This validates the authored research/contracts and retained source; no new executable family techniques, complete mastery, Transcendence, Authority runtime or family visual acceptance are claimed here. Ki's separate native/rendered component receipt is in its own status file.

## Continued implementation after first-wave handoff

The first handoff was incomplete; unrelated implementation continues while the
lead reviews shared requests. Six new Chakra techniques are now authored:
Chakra Sense, Chakra Guard, Thread Net, Spiral Palm Chakra Lattice and Chakra Clone.

Thread Net selects at most three exposed forward threats. Lattice allocates at
most four surrounding threats. Each node owns an exact canonical native tether;
new walls, range separation, loss of eligibility, suppression or replacement by
another source retire that strand. Cleansed/broken strands do not reacquire for
free. An occupied weave rejects another controller without spending again.
Spiral Palm has a six-tick contact window, one hostile target and a narrow
three-and-a-half-block reach; retreat or turning away defeats the paid attempt.
No independent NPC scheduler, resource pool or player animation is introduced.

**PHY-004 correction:** `PowerOperations.releaseControl(owner,target,lease)` and
`releaseControls(owner,lease)` already provide exact-source native control
cleanup. Chakra uses these methods; severable thread controls are not waiting
for a new shared cancellation API. Barrier/status replacement and other shared
channel allocation still need lead review. The corrected scope was sent to the
lead at the user's explicit request.

Three later stable mastery milestones now reference Thread Net, Spiral Palm
and Lattice respectively, retaining their IDs, six-stage order, useful-outcome
thresholds, encounter/target spacing and already-earned native progress.
Dedicated native journeys are authored for Chakra and Ki: actual native casts,
real hostile outcomes and real encounter waits must earn all five transitions;
they cannot seed mastery or inject receipts. Fixture mana/deadline preparation
is explicit and never part of production code.

Build and all source sets compile. Native, rendered, lifecycle and workload
results remain in progress; no complete-family acceptance is claimed.

## Continued native progression verification

The family-owned `ChakraMasteryGameTests` entry point now exercises all five
existing stable milestone IDs from Beginner through Transcendent. The lane's
test-only `families.ki.gametest.NativeMasteryJourney` invokes the native skill
registry and actual attributed hostile damage, control, guard, recovery,
movement or evasion as appropriate. Separate real encounter waits, distinct
targets and useful outcome thresholds remain intact. Native skill projection
learns only techniques admitted by mastery already earned in the journey.

Fixture resource/deadline preparation and stabilization are explicit test setup.
No production resource refill, injected evidence, seeded mastery, world-clock
change, native System grant or rank/level mutation is used. Every earned stage
must survive the existing save codec. Native player journey verification is in
progress; it does not certify a complete expanded moveset, NPC mastery journey,
unique Transcendence mechanic, true Authority or final combat balance.

At the user's explicit request, the missing shared framework contracts were
sent to the lead Codex. The lead acknowledged PHY-001 through PHY-008, confirmed
reuse of existing source-specific control release, and prioritized attributed
recovery/status cleanup followed by confirmed reactions/interception and
reversible channel owners. Exact delivery commits remain pending; research or
an acknowledgement is not executable shared support.

Chakra Clone reuses the existing attackable, unsaved native-owner image service:
one finite utility clone, no damage/XP/loot, no power ownership or fragments.
Its renderer delegates to the actual owner's existing native renderer. The new
player/NPC probe requires real hostile target diversion; the client probe must
observe the production owner-image callback and capture the actual clone.
Clone-specific verification remains pending the current combined run.

## Verified native player milestone paths at 84384f0

The [exact-source hosted run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46705990647) passes 196 JVM, 430 full native
and 231 absent-Society native tests. Authored source `84384f061830eb7fd6dea75ca67f89ab20cf6c47`;
tested combined source `94391e17d42006ef1fba9f2d33b6d49dd7c3a3ba`. All twelve lane-specific player journeys
pass in both XML reports, earning the five stable milestones in order from real
native outcomes and preserving save-codec/rank/System invariants. Thresholds
are unchanged. This verifies the authored milestone path, including Chakra's
new technique references; full expanded moveset/Transcendence, earned NPC
journeys and final balance are separate outstanding acceptance work.

The rendered job passes 3,405 checks with 422 captured frames. Those global
counts are component evidence; the 12 inherited formation cases are not a
dedicated workload acceptance for this family. New Chakra/Poison probe frames
were inspected and are linked through their research records. No complete
family, physical keyboard/guard or release-promotion claim is made.

## Consumed native fixture follow-up

Merged the lead's tested `beda457872f5172efd45f3ff0b3fde0ff287a98b` and
`8a99f26be466469a971a1b008c3d837133213330` contract clarification unchanged.
Controlled contact placement now uses the approved preparation/final-cast
hooks; capture remains observation only and cannot fabricate readiness, reset
cadence or change payment. Short close-frame evidence uses the lead's native
`armCasterFrameCapture` interface, without a separate camera or proxy renderer.
Combined source verification is in progress. This delivery provides fixture
support; it does not deliver the remaining advanced reaction/profile/recovery
or Authority systems.

The combined working source now passes 200 JVM and 443 full native tests after
consuming the approved fixture update. All twelve player milestone journeys
remain green. Ground Grapple's native NPC may make ordinary native weapon hits
while holding contact; the probe validates its real restraint/lease separately
from the player-only no-free-spell-damage assertion. Exact-source absent-Society
and rendered checks for this follow-up remain pending its hosted run.

## Contact-frame cohort at d6651ec

Authored `d6651ec7da2cfd3a87cc6e3ed1bfa89f69fa363f` / tested combined `39308323025b2eec507568f87947bade3fc00301` passes
[all hosted gates](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46714480687):
200 JVM, 443 full native, 243 absent-Society tests; all twelve lane-specific
player milestone journeys pass in both XML reports. The rendered client passes
3,477 checks and captures 435 real frames. Six close production frames across
Chakra, Poison and Super Strength were inspected and hash-linked through their
family research records. Native clone/body placement, source-aligned strands,
palm preparation, corrosive impact and grapple contact are visibly readable.
The palm close frame shows preparation, not impact. The 12 inherited formation
diagnostics do not certify new-family crowded acceptance. Source-specific native
tests prove the associated outcomes separately. This immutable cohort excludes
later Nen work and probe refinements; full-family acceptance remains pending.

## Verified shared integration cohort at 92abfb0

Authored `92abfb0b45b1eeccde73ed096651c838a39aee32` / tested combined
`99d630ad5e10dc104a201d9156ec0a3aac364ab5` passes every
[hosted gate](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46727070549):
200 JVM, 462 full native, 261 absent-Society, 3,531 rendered checks and 441 frames.
All twelve earned player paths pass in both native reports. Ki's actual E-rank,
level-1 NPC earns all five milestones through Transcendent and is correctly
omitted without Society. Its initial aptitude100 is fixture setup, not seeded
earned mastery. Later Nen NPC work is outside this immutable cohort.

Both published archives were downloaded and SHA-256 verified. Current Gyo,
grapple and Chakra thread close frames were inspected after consuming the
lead's exact confirmed-hit/controller/image fixes. They show real native sword
contact and source-aligned control geometry on actual player models; they do
not certify a new family-specific NPC visual or crowded workload. Whole-family
acceptance and the remaining shared contracts stay pending.

## Verified Ki and Nen NPC cohort at 03010e7

Authored `03010e7676f980b716793c8039e326df8aff8b8c` / exact hosted combined
`57809cc62f12121a2f73be6bfaa4ac49022706a6` passes every
[gate](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46731388599):
200 JVM, 466 full native, 264 absent-Society, 3,531 rendered checks /441 frames.
The integration base is `951af1206b70b69f204370cc2a6fa2ec649546c0`; these are
the actual XML counts, not an assumed local-test count. Both Ki and Nen E-rank,
level-1 NPCs earn all five milestones through Transcendent with native fatigue,
cadence, actual useful outcomes and save/identity/rank/level checks. Their
aptitude100 is initial fixture setup; neither earned stage is seeded. Both NPC
generators are omitted without Society; all twelve player journeys pass both
reports. Both archives are checksum-verified. Current player Gyo/grapple/thread
frames are source/hash-linked; NPC journey proof is native server evidence,
not a new family-specific NPC visual claim. Later Adhesive Venom work and all
remaining full-family/Transcendence/Authority acceptance are outside this cohort.

## Native cleanse boundary and earned NPC follow-up

The Poison native cleanse repro also establishes a wording limitation for Chakra:
the current shared `PowerTargets.cleanse` does not retire generic root/tether
controls. Thread Net's description now promises separation, cover, actual owned
control loss and suppression only. A removed native control is never reasserted;
general cleanse admission/retirement remains PHY004 with the shared owner. No
parallel manager, potion marker or global root/tether removal is introduced.

The family-owned Chakra NPC journey is under verification. It starts fresh at
Beginner, retains native identity/rank/level, uses natural fatigue and casting
cadence, and checks actual Threads/Net/Lattice restraints and exactly one actual
Spiral Palm hit. A real hostile hit late in the original paid Chakra Guard is a
defensive combination opening. No earned stages, outcome events or cooldowns
are injected. Component setup and mastery earning are explicitly distinct;
this is not full Chakra or unique Transcendence acceptance.

The subsequent local build/all four source sets and all 486 full native cases
pass, including the new Chakra NPC journey and the earlier Ki/Nen/Poison NPC
journeys. Exact changed source, XML and log hashes were preserved in the local
`chakra-npc-development-proof` receipt before further authoring. Initial NPC
aptitude100 is fixture preparation; earned milestones are actual outcomes.
Optional absence and hosted combined verification of this follow-up remain
pending. The corrected wording adds no runtime cleanse support.
