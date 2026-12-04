# Sans V2 development acceptance

This branch is a draft and has not passed release acceptance.

## Source lineage

- Authority/God PR #196 baseline: `e0115e0efe2bd53c6899655f4cf84148a2888292`.
- Accepted main in that ancestry: `86bfb6838065cc5703cf5fb989d1bc70b76e7c15`.
- Merged playable Sans PR #165 is already an ancestor. Native Agony, reviewed
  original JinGuBang and Moonless movesets remain their original providers.
- Shared animation contract: first published at `4a5ab0c0`.
- Complete baseline native rerun: `d1297514db023e1dfc98ae9041e2a01a38c3f206`.
- Broader bounded scaling implementation: `09a69435838b2f4783946cf9a2c78057276c97ec`.
- Actual lifecycle fixtures: `6037f5205e716b43f0101a9500dadb74a0cfa3b1`.

Runtime is Minecraft1.21.1, NeoForge21.1.259, Java21.0.7. The original staff
provider is built from pinned upstream `8fabccd3e2753907cbb102a8c0d6e84aa150f65c`.

## Executed checks

| Check | Exact tested source | Result and scope |
|---|---|---|
| Required Gradle `check` | 6037f520 runtime/test sources | Passed, including runtime isolation and native city watchdog/support-column checks |
| Java unit suite | 09a69435 runtime, later fixture-only compilation | 981 cases; zero failures, errors or skips |
| Full native server, Society present | d1297514 | All 1,425 required cases passed, plus all 5 original staff-provider cases |
| Full native server, Society + city + transport | 6037f520 | All 1,533 required cases passed, plus all 5 original staff-provider cases |
| Full native server, Society absent | 6037f520 | All 1,016 required cases passed, plus all 5 original staff-provider cases |
| Strict player-family collector, Society absent | 6037f520 | All 74 families,315 player outcomes,3 retirement and5 native qualification denials passed |
| Strict all-family collector | d1297514 and6037f520 full city/transport | 74 families;315 player ability outcomes;273 NPC ability outcomes; exact3 player-retirement refusals;5 separate native qualification denials;16 NPC Authority denials |
| Expanded focused native V2 | 09a69435 | All30 cases passed, plus5 original staff-provider cases |
| Actual native death/respawn and disk logout/reconnect | 6037f520 | Both cases passed; exact V2 attachment copy, real PlayerList lifecycle, original paid mana and inventory, no revived paid sources |
| Same-world separate-JVM restart | 6037f520 | Write/read passed across processes39836ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬Ãƒâ€šÃ‚Â ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â‚¬Å¡Ã‚Â¬ÃƒÂ¢Ã¢â‚¬Å¾Ã‚Â¢57520; same original UUID, exact native playerdata, resumed saved world clock, no revived paid source |
| Focused rendered addon client | 6037f520 |186 actual checks,20 screenshots; paid Constellation, remote cues, menu matrix/bones/presets and live server controls; result `focused_passed` |
| Original staff rendered parity | 6037f520 |216 checks,29 frames; original four stances, native combos, charged heavy, Focus consumption and dodge stamina |
| Visual packaging Python suite | Current source |28/28 passed, zero skips/errors |
| Content generation | Current runtime |74 families,323 technical IDs, no generated drift |
| Licensed assets | Current runtime |739 assets/notices; exact17 V2 translation additions, original628 keys preserved |

The full native suite includes all 384 formation/firing/targeting combinations
through actual native casts. Every current matrix case checks finite geometry,
positive native payment, warnings, real target intersections, aggregate damage
limits and cleanup. A separate24-node rapid-fire case prevents staggered skulls
from copying the original damage package into extra per-victim windows.
Native V2 also covers manual convergence, concurrently paid independent sources,
three-target resisted soul input with separate payment and shared displacement,
presets, physical Wall collision, actual sustained healing interruption, Last
Corridor, retired save/slot/entity/packet rejection and personal certificates.

The five high-level native cases use100,1000,10000,1000000 and1e100. They observe
the full native finite level, cast through the original registry, require one
positive payment and cooldown, verify captured geometry/timing after a level
change, and deny automatic Authority/God/evolution. Pure numerical checks also
include Double.MAX_VALUE. This does not certify every profile at every level.

Seeded earlier mastery/Transcendence in component fixtures is disclosed. The
personal certificate, Blasters room and Authority Coordination use actual paid
combat outcomes and native clocks for the room/objective under test; earlier
rooms or qualification prerequisites can be synthetic. These results do not
claim a naturally earned Awakening-to-Boundless playthrough.

## Failures found and resolved without lowering acceptance limits

Earlier full native runs were retained as development diagnostics. They exposed
obsolete positive Colossus/Drain/Causality expectations, a shared-recovery-clock
fixture conflict, duplicated target/encounter evidence, progression-room
reachability and persisted disposable-world state. Retired positive cases now
require actual native refusal, no payment/cooldown/effect or progression credit.
Shared/hostile rig coverage remains. The all-family collector still enumerates
all 70 Sans IDs and requires negative runtime proof for the exact three retired
ones; it does not silently omit them.

The original48-Hunter/24-hostile/1024-offscreen cohort found a real production
country reconciliation defect:16 background registrations plus a separate civic
registration could exceed the unchanged16-per-tick limit. Both paths now share
the same server-tick quota. Original isolated cohort acceptance passed:1200
active ticks; maximum16 registrations,20 constructs,25 effects and22 runtime
objects; zero offscreen unearned work/refills/extra forced chunks. Measured
active server time was p50=11.7432ms,p95=26.0258ms,max292.1807ms, with an
unbudgeted daily-cycle sample181.8796ms. The caps pass; the hitches mean this
is not proof of smooth crowded multiplayer.

Full runs also exposed asynchronous entity-file IO not catching up with
accelerated GameTest ticks:2000 preparation ticks elapsed in about2.7 wall
seconds. Only the cohort and cold-signal fixtures' unmeasured entity-IO
preparation now yield one ordinary50ms Minecraft frame while native readiness
is false. Actual entity-loaded/entity-ticking predicates, original tick
limits, cold/live intervals and every gameplay/performance assertion remain.
The subsequent full1425-case run passed. No manual ready flag or forced
chunk-status replacement is used.

The first new lifecycle fixture failed on the mock transport's unconfigured
login-pipeline output before reaching gameplay. It now acknowledges the exact
server-issued pending teleport identity through the existing native helper;
the real persistence/death assertions then passed.

The maximum-country full-profile road-planning case also passed unchanged. Its
32-country/288-city synthetic layout had 8,128 facilities and 9,416 signs; recorded
plan creation was 201.0654 seconds, including 13.7607 seconds of actual native
terrain sampling. Two thread dumps showed the server progressing through the
existing immutable road lookup maps during creation/replay. This is a serious
planning-speed limitation, not a smooth-startup certification; road code and
its original workload/assertions were not changed.

## Environment-limited and remaining acceptance

The final full Python run completed 856 cases in 860.226 seconds:850 passes,
no assertion failures,5 existing Windows platform skips and one real-symlink
error, Windows privilege1314. The unchanged strict symlink test also failed
with that same privilege error outside the filesystem sandbox. No skip, relaxed
symlink rule or OS privilege change was added. The strict family-retirement
collector is included in this final run.

Required before release:

- Complete natural earned God-to-Supreme/Primordial/Cosmic/Origin/Boundless and
  repeat-refinement journeys. All 13 growth axes now have runtime hooks, but
  every high-level profile's balance and natural reachability need playthroughs.
- Complete visual acceptance for every retained technique/profile, all matrix
  combinations/variants/placement modes, both dominant hands, supported rigs,
  cameras and interruption. Focused rendered evidence is narrower.
- Extend lifecycle acceptance to power-loss recovery at every possible cast
  phase. Actual death, native respawn, disk logout/reconnect and separate-process
  normal restart passed. The full locked Society/city/transport profile passed
 1533 native cases; Society absence passed 1,016. These do not cover every possible
  third-party mod/version combination.
- Exercise crowded player SansV2 battles and resolve material performance
  concerns; the native mixed-NPC cohort is a bounded component workload.
- Integrate and verify the separate animation worker's exports. At the latest
  remote check no `feature/sans-v2-animations` branch was available. The actual
  existing runtime clip IDs and proposed `sans_v2` exports remain distinct.
- Obtain source-matched CI acceptance. A queued job is not a pass. The pushed
  dfa101e2 compatibility workflow passed; its addon workflow remained queued.

No existing CI workflow, suite selector, budget, native payment rule or asset
integrity threshold was disabled. Main, release/pack pins and Test Studio
activation are unchanged. The licensed asset manifest changes only as required
for the exact V2 translation asset digest; it is not a release-pin update.

The final report commit changes documentation/receipts only. Runtime, unit and
native/client fixture source remains exactly the tested 6037f520 candidate.
Raw XML, strict family receipts, logs and unedited rendered captures are bundled
in the accompanying `Sans-V2-acceptance.zip` workspace deliverable.
