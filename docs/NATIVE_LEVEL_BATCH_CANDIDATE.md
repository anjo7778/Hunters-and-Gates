# Uncapped progression — native level-up candidate, continuation

## Exact scope

Base H&G commit `65fd35aeec8200cf58aff5d9ad180e502e28e757`, tree `7ce7a2055e5ebff4b95214e387e30564715f8d9d`. The GitHub main ref was rechecked and still matched this base during the continuation. No existing remote uncapped branch was returned. Source basis: SLR `00e55db6758ab9b573a25d6cfac4adb1d0f69051`, `src/main/java/net/solocraft/procedures/LevelUpProcedure.java` blob `0ab6cd44362e0bd2ecfb7e5aac1227741904ac4d`. See the previous `UNCAPPED_PROGRESSION_CANDIDATE.md` and `SANS_NATIVE_ABILITY_INVENTORY.tsv` for the retained source audit.

This is an original addon-side development candidate. It is not a published branch, an installed JAR, a full Minecraft build or a completed native runtime integration. The pinned SLR1.3.3 JAR (42,573,194 bytes, SHA-256 `06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb`) could not be obtained in this environment, including a fresh attempt at the official locked URL. Direct repository cloning also failed on this host's network. The actual Mixin target and local capture are source-derived and must be validated against that exact binary, compiled with the pinned MixinExtras dependency and executed in the actual native server. Nothing has been uploaded to GitHub or installed in the active pack.

## Implemented component and staged adapter

- `UncappedProgressionRules.advanceLimited` retains native `16L+8` next-level XP and cumulative `8L²`. It computes the number of affordable levels in at most 31 binary-search steps, with wide exact arithmetic. It does not lower existing levels or erase banked XP when a configured cap is applied.
- `NativeLevelBatchPlan` reads a snapshot of the actual native double level, XP bank, rank, six automatic attributes and spendable point balance. It projects the next transaction without changing a capability, world, reward owner or save. It rejects invalid inputs, unrepresentable XP debits and unrepresentable rewards. It uses exact binary-double XP values, not a rounded decimal conversion. Ordinary legacy fractional stat arithmetic is tolerated only within the documented tiny rounding allowance; whole-point grants must be exact. A no-gain tick avoids the expensive BigDecimal search.
- The native skill-point method returns an `int`; a whole-level batch must not make `3 * gained` overflow. The selected technical batch limit is 536,870,912 levels, a power of two. This is not a character cap or a balancing threshold. It preserves exactly representable very large native XP debits more reliably than `Integer.MAX_VALUE/3`; excess XP remains banked for later native ticks. The planner pauses on an unrepresentable debit rather than granting free levels or discarding XP. Native storage still has technical limits. Native stat spending at extremely large balances and other direct consumers remain a separate required audit.
- The development-only `NativeLevelBatchMixin` is under `native-staging/`, not the normal addon tree or an active mixin registry. It targets the first `LevelCapRules.isCapped` invocation in the source-derived `LevelUpProcedure.lambda$execute$0`. It sets the two native loop locals from the checked plan and breaks the original loop before the overflowing multiplication. The later native cap check, peak notification, rank promotion, skill awards, original `LevelRewardRules` call, six field additions, fatigue reset, effects and synchronization remain in the original procedure. The adapter is designed to be server-authoritative; clients wait for native sync. Malformed state is not rewarded; a weak, server-thread-local diagnostic map reports the blocked reason once until it changes. These are properties of the written candidate, not an observed transformed runtime.
- The candidate does not change the live XP reward economy, native mana balance, combat attributes, abilities, mastery or trials. In particular, the still-pending adaptive stat balance must be explicitly adopted through a versioned world policy rather than silently reducing previously earned strength. The batch repair is separate from that rebalance.

## Evidence obtained in this environment

| Evidence | Result |
|---|---|
| Original Java 21 numerical probe | 46,129 assertions passed (fresh execution) |
| New Java 21 native-storage/award planner probe | 56,038 assertions passed (fresh execution) |
| Python preflight parser and rejection tests | 9 passed |
| Mixin compile/transformation against pinned SLR | Not executed |
| Five native GameTests | Authored, not executed |
| Full Gradle, native, rendered, restart, multiplayer and balance acceptance | Not executed |

The first extreme-tranche probe failed with the initial `Integer.MAX_VALUE/3` batch choice because an exact XP remainder was not representable in the native double bank. That failed attempt is not counted as a pass. The candidate now uses the power-of-two tranche; the corrected probe passes two successive exact billion-level cumulative-award transactions and checks the original point grant and exact XP conservation. Level-one-million testing, native integer overflow boundary 134,217,728, invalid state, over-cap preservation, and 8,000 seeded normal-level comparisons are included. No pure-rule assertion is counted as a native test or gameplay claim.

The nine Python tests use synthetic javap output for the parser and missing/wrong-size/wrong-hash binary controls. They do not establish the real JAR's method names, local-variable table or MixinExtras injection success.

## Native fixture gates (prepared; run on a disposable development instance)

`native-staging/addon/src/gameTest/java/com/huntersandgates/test/NativeUncappedLevelBatchGameTests.java` uses the repository's actual `TestHunters` real survival ServerPlayer fixture and invokes the installed `LevelUpProcedure.execute`. Fixture state is expressly synthetic, not evidence of naturally earned System qualification or level 1,000,000. The five cases require original reward/effect retention, configured cap and bank reactivation, atomic rejection, million-level and overflowing XP boundary, and two native commits for a wide reward. Before any extreme award, a safe discriminator verifies that fractional malformed Level=.5 with XP=8 is denied; without the intended behavior the native test must fail before entering an overflowing loop. Do not enable an extreme test in an untransformed baseline. Compare ordinary baseline behavior separately. These fixtures are source-derived and may require narrowly scoped changes once compiled/run against the pinned JAR. No weakening, replacement of real native calls, or mock substitution for native acceptance is allowed.

## Stage on the user's local Codex development checkout

1. Verify current clean worktrees and the integration branch. Keep this candidate separate. Start a disposable branch/worktree at the exact reviewed base, not main, and keep existing active packs/saves untouched. If newer base work must be included, reconcile the exact changed files and source assumptions first; the staging script intentionally rejects other commits.
2. Obtain the installed dependency from the existing verified pack cache. Use Python 3.11+ and Java 21. From the extracted package, run the following **read-only preflight** (replace paths with actual paths):

```
python tools/stage_native_level_batch.py --checkout <clean-development-checkout> --jar <verified-path-to-SLR1.3.3.jar>
```

The preflight checks exact base, clean separate branch, pinned JAR size and SHA-256, unique synthetic method and descriptor, both expected call sites, integer multiply order, live named loop locals, and existing mixin config. If the binary lacks the expected debug local names or differs in shape, stop and inspect exact bytecode; choose a verified local-index injection or another reviewed adapter. Do not bypass the check or guess slots. Review all captured variables and control flow, including local-reference writeback. Only after review, repeat with `--apply` to copy the Java sources and insert the one native Mixin registration into the development checkout. The script never commits, pushes, changes modpack pins, runs a world or claims qualification.

3. Run the original compile and unit tasks (`test`, `compileGameTestJava`, with the repository's existing profile flags). Then use the established `runGameTestServer` and `gameTestFilter` support in `addon/build.gradle`; choose an exact filter matching all five actual discovered native test IDs. A filter finding zero or fewer than five is a failure. Run native ordinary and extreme tests with full original dependency isolation; require actual native result XML and source-bound evidence. Run full original native profiles with and without Society, original rendered profiles, dedicated server/reopen and compatibility suites. Update exact coverage accounting for added tests without removing or weakening any prior acceptance requirement. Retain failures and verify no client authority or duplicate awards.
4. Exercise real native XP earning and native saved-state/rejoin after ordinary level gains. Verify native rank promotion, class-specific skills and notifications, fractional XP, cap changes, fixed quest rewards, and a legitimate non-System denial. Record performance from real server ticks; the pure planner's bounded complexity alone is not a measured TPS result. Do not attach a synthetic level fixture to a user save.
5. Do not merge/publish/activate before acceptance. Separately continue the channel-specific effective-stat policy (native strength, direct raw vitality/armor, mana basis/regen/stored maximum, SLS point investment/UI, equipment and damage paths), including the Perception 100-point restriction. Verify all actual native equipment and existing tournament/Sans modifiers. Extend the existing native cast transaction only after selected output controls actual delivered damage and effects; never underprice an unchanged max-output ability. Reconcile independent NPC Monarch growth and fatigue on the current accepted Monarch branch. Then perform the nine-Monarch balance/performance and the agreed ranged Sans redesign. Do not create another XP or mana pool, alter rank/career ownership or auto-scale NPCs to the player.

## Reproduction

```
bash tools/verify_uncapped_progression_candidate.sh
python tools/test_stage_native_level_batch.py
```

These commands only verify the component and the staging guards. The prior candidate's original source audit, rules and test fixtures are retained in the archive. The public soundtrack is not included.
