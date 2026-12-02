# Ki — implementation status

Owner: `physical-energy`. Stable family ID: `ki`.

Full-family acceptance: **pending**. Preserved registration, starter or component
evidence does not establish complete moveset, mastery, Transcendence, Authority,
fusion, balance or performance acceptance. Keep unverified content explicit.

## Preserved checkpoint row

| Ki | Ki Volley; Focused Wave; Ki Authority | ki_authority — signature | Passed locally | Passed locally | Pending |

## Lane evidence

Record source SHA, commands, native outcomes, rendered artifact links, counters,
cleanup/save checks and remaining shared-interface requests here. Do not commit
runtime worlds, private logs, credentials or third-party mod JARs.

## Physical and energy lane — first contribution

Branch point: `09715a8d83e702d53210b8a11a768352b99ec642` (verified READY).
Branch: `power/physical-energy`; PR target: `feature/complete-power-families`.

Family asset research is **in progress**, recorded in `research.json`. Matching mod candidates, permission exclusions, retained licensed sprites and missing visual components are explicit. No new donor assets or gameplay dependency were imported. In-game visual completion is not claimed.

First implementation wave adds Ki Sense, Ki Screen, Ki Dash, Focused Lance, Pressure Ring and Spiral Wave. The lance and travelling helix use one canonical interruptible controller, finite target/exposure budgets, current terrain clipping and original production geometry. Native and rendered verification results will be recorded after execution.

Energy Circulation, Wave Clash, Ki Bastion, Perfect Circulation, full mastery playthroughs and crowded acceptance remain pending. The legacy three skills and saved names are retained. This is **not a complete Ki family**.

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

## First-wave component verification — 2026-12-01

Six new techniques are implemented and have native player/NPC component proof:
Ki Sense, Ki Screen, Ki Dash, Focused Lance, Pressure Ring and Spiral Wave.
All 36 inherited lane ability definitions compare exactly with READY.

- Java 21 build and 194 JVM tests pass on the initial contribution.
- Full native suite: 400/400 pass, including the three dedicated Ki trajectory tests.
- Without optional Society: 202/202 pass, with a fresh build/JVM run.
- Local repository suite: 175 collected, zero failures, one Windows skip.
- Generation passes at 74 families / 283 abilities; source and production-JAR asset checks verify all 67 existing records and notices.
- The hosted rendered-client job passes 3,299 assertions with 410 captured frames. Its 12 inherited formation cases are diagnostics, not dedicated crowded Ki acceptance.

Rendered source: `2670ad1901b324f15b1f6d92d90ff81c2981f551`; [successful rendered job](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46687938811/job/142787005344); [captured artifact](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46687938811/artifacts/15510944300). The artifact contains the five `probe_ki_*` PNGs listed in `research.json`. Their relative `test-results/physical-energy/rendered-2670ad1/` references are exact local mirrors of the artifact basenames, with the actual image SHA-256 and source commit recorded. Focused Lance release, Spiral Wave release and pressure impact were visually inspected; they use production geometry after real native hotbar input.

Two local full-gallery attempts timed out on unchanged Earth/Fire capstone screenshots before reaching Ki. No local rendered pass is claimed. The complete hosted rendered pass is the visual receipt.

The lead integration/source-only ownership fix is consumed unchanged. Combined CI on the synced integration source is recorded on PR #22; earlier component counts do not certify new shared code. No independent edits to shared runtime, tests, renderer, ownership or release pins were made.

Commands: root `python tools/family_content.py generate --write`, `generate --check`, `owners --lane physical-energy --base <integration-sha> --head HEAD`, `python tools/verify_asset_library.py`, `python tools/verify_asset_library.py --jar addon/build/libs/huntersgates-0.6.0-alpha.1.jar`, `python -m unittest discover -s tests -q`; `addon` Java 21 `gradlew.bat --no-daemon -PfullPackRuntime=true build compileGameTestJava compileClientTestJava`, `runGameTestServer`, `-PwithoutSociety=true build runGameTestServer`, `runClientSmoke`; actual-client evidence is required by `python tools/verify_client_smoke.py`. All runtime worlds are disposable and isolated.

**Full Ki and 12-family acceptance remains pending.** Energy Circulation, Wave Clash, Ki Bastion, Perfect Circulation, all mastery playthroughs, dedicated crowded/balance/counter checks and final integration are unfinished. PHY-001 through PHY-008 remain lead-reviewed shared requests; PHY-009 was resolved by the consumed lead fix. The historical Authority ID remains a signature and does not grant true Authority.

## Continued native progression verification

The family-owned `KiMasteryGameTests` entry point now exercises all five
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

## Earned native NPC journey — local component proof

`KiNpcMasteryGameTests` starts an actual managed E-rank, level-1 native NPC at
Beginner with no completed milestones. Initial native aptitude 100 is explicit
fixture setup, matching the approved native matrix pattern; the existing policy
must admit Transcendent. All five stable milestones are then earned from real
native casts, hostile damage and useful defensive combinations. Every cast must
commit native fatigue and cooldowns. Real quiet 650-tick intervals provide
natural recovery and distinct encounters. No resource/deadline resets, fabricated
mastery events, seeded earned stages or world-clock changes occur in the journey.

An E-rank NPC's native 110-tick cadence prevents two immediate skills from fitting
the 80-tick combination window. The journey instead pays for the existing
80-tick Ki Screen and observes a late real guarded hit, then the actual wave.
Bounded real incoming attacks preserve ordinary native defenses. The saved
progress record must still advance from the useful source; the observer cannot
award an outcome. Native codec, identity, rank and level invariants pass at each
earned stage and completion. The event observer is removed on cleanup.

The new Ki NPC case passes in the local 446-case development run. That complete
run remains failed because the lead-owned `family_npc_sans` fixture rejects
`sans_chain_shortcut` at approximately 3.45 blocks despite readiness/ownership.
The lead received the bounded diagnostic; no Sans/shared edits were made. The
source, XML and log hashes are preserved independently before any shared merge.
Exact published combined verification and optional-Society absence remain
pending for this new test. Earlier a91f9d0 hosted evidence remains immutable and
does not include this later NPC journey. Unique Living Ki and full Ki acceptance
remain separate work.

## Reviewed shared follow-up consumption

The lane checkpoint `1fa8312d88aa4dac7d3fd0c911b3794fd9b8ae4a` preserves the
NPC proof and immutable Gyo receipt. Exact lead-tested source
`dbf6e1c9dc45f8b7da6e7c64f02e26e927f88630` and documentation attestation
`318a39ae5aeaba1ba2f408b951884978bf6556fd` are consumed unchanged. They add
confirmed outgoing charged-melee credit after actual native HP settlement,
native-image farming/accounting protection and narrower revocable controller
sources. The lead-reviewed Earth contribution is inherited from that checkpoint;
this lane did not author or modify Earth/Sans/shared files. Local generation is
74 families / 294 abilities, with aggregates unstaged. New combined verification
is in progress. Recovery/status, general interception, channels/profiles and
Authority remain separate pending lead contracts.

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
