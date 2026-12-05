# Native player level arithmetic: compatibility boundary

Status: integrated source reviewed against the pinned original bytecode. All 20 focused JVM cases and all five actual native components pass, including the later full 778-unit/88-native checkpoint. The native cases use controlled already-owned balances; they qualify original arithmetic and settlement, not newly earned quest or combat rewards. The initial administrator fixture failure and exact permission-path correction remain retained.

## Original authority and observed defects

The pinned SLR 1.3.3 JAR is SHA-256 `06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb`. The original class and disassembly hashes are retained in `build-support/shared-progression-audit/manifest.json`. This audit additionally retains the original item, administrator command, and maximum-XP producers under `build-support/player-level-arithmetic-audit/`.

The player owner charges `16L + 8` SLR XP to leave integer level L. Hunter Society uses a different original NPC curve, `100 + 35L + 2L²`, and its continued NPC progression representation is not a player XP unit or migration source. This correction must not connect those balances.

Original `LevelUpProcedure.lambda$execute$0` casts the player's double level to an int, resolves the original world cap, then repeats a local cost/subtraction loop. At bytecode offsets 65–73, it calculates `16 * level + 8` as signed int before converting to double. At level 134,217,728, the required positive cost 2,147,483,656 becomes -2,147,483,640, so zero XP can incorrectly satisfy the next cost. The existing local loop also processes a large valid backlog one level at a time.

The original settlement already uses the final level delta once: it writes native Level and residual Xp, resets original Fatigue, applies each original stat increment, calls the original skill/rank producers, syncs the original capability, displays the original notifications/sound, and applies the original level-up effects. `grantRankSkills` repeats only the bounded rank delta, not every level. Those paths should remain original code.

At settlement offsets 295–303, `LevelRewardRules.skillPointsForLevels` returns an int computed as `max(0, n) * 3`. For 715,827,883 gained levels, this produces -2,147,483,647 instead of +2,147,483,649. The final native SkillPoints field is a double and can exactly represent the intended reward throughout the existing integer-level envelope.

The only pinned callers of that int helper are LevelUpProcedure, LevelItemRightclickedProcedure, and SLRSetLevelProcedure. The item path passes the literal one and is safe. The private administrator increasing-level helper has the same narrow reward expression, but the genuine registered `/slr <players> level <amount>` grammar accepts only 0 through 500. Its wide writer correction is source/model coverage beyond that grammar, not evidence of an administrator command currently reaching the overflow. Its separate decreasing-level behavior, permissions, and explicit administrative authority remain unchanged. No reflection, fabricated command context, or new public command bypass is introduced.

`MaxXPProcedure` already computes the displayed threshold using double multiplication. `LevelCapRules.requiredXpFor` is also wide and correct. Neither needs modification.

## Narrow integration

1. Add a pure arithmetic helper for the original player curve. It has no persistence, reward authority, world policy, clock, NPC profile, or alternate XP balance.
2. In the exact pinned `LevelUpProcedure.lambda$execute$0(LevelAccessor, Entity, double, double, double, PlayerVariables)` descriptor, wrap only the first `LevelCapRules.isCapped(int, int)` invocation. Its original result still owns immediate cap refusal. If progression is eligible, calculate the final local level and residual local XP, write only locals 15 and 16 through MixinExtras local references, and end the original loop. The original code after offset 107 remains the sole settlement owner. The later real cap check and peak announcement remain untouched.
3. Wrap only that method's native `PlayerVariables.SkillPoints` write. Preserve the existing native balance and add the exact wide `3.0 * gainedLevels` amount. Do not clamp, replace, or normalize an existing balance. The original surrounding stat, rank, sync, and notification calls still execute once.
4. Wrap the equivalent SkillPoints write in the original administrator `SLRSetLevelProcedure.lambda$setLevel$0`, using its existing nonnegative integer level-floor delta and wide multiplication. A head guard preflights only the increasing branch before any native writes. The requested level, XP, original five-stat delta, decrease branch, command registration, and permissions remain original. The public int helper's signature is not changed, and no claim is made that arbitrary external calls to that int API can represent a larger result.

Each transformed seam uses its complete descriptor, exact invocation/field opcode and ordinal, `remap=false`, and `require = expect = allow = 1`. No optional Society class appears in this integration. Native source lock hashes and transformed native tests are required before acceptance.

Before replacing the progression locals, the native bridge verifies that HunterRank is finite and that all six original stat additions and the wide SkillPoints addition have finite inputs and finite results. A failure rejects the entire advance before the original settlement can partially write fields. The administrator guard similarly checks the five stats that its increasing branch actually modifies and its original skill balance. It does not repair, clamp, or normalize a prior balance. Explicit native decreases and no-op branches are not preflighted or rewritten.

## Exact affordability and existing limits

The exact cost from integer level L to T is `8 * (T² - L²)`. Search the current native envelope, ending at 2,147,483,646, or an earlier original resolved world cap. Use integer arithmetic for this cost and at most 31 binary-search comparisons. Do not convert the cumulative cost to double before deciding whether it is affordable: a rounded threshold can grant an unearned level.

Represent the already stored finite XP double exactly during comparison (`new BigDecimal(xp)`, not `BigDecimal.valueOf(xp)`). Compute the mathematical residual against the exact integer cost. An advance is supported only when converting that residual to the existing native double and back reproduces it exactly. Otherwise reject the entire advance: retain the original level, XP, stats, and pending earned balance. Do not grant a smaller speculative subset of levels or round away a debit.

For example, the affordable mathematical cost to the native ceiling is approximately 3.69 × 10¹⁹ XP. Subtracting it from Double.MAX_VALUE rounds back to Double.MAX_VALUE in the native double field. That case is refused with no level gain. A finite world cap can also leave an unrepresentable residual; it receives the same whole-advance refusal. Exact fractional residuals such as 0.5 remain supported. There is no new precision-bearing saved balance or claim of arbitrary-precision player progression.

Preserve original cap behavior: configured values <=0 are unlimited; positive values resolve through the existing LevelCapRules and at most 300. A player already above a lowered cap is not demoted and keeps XP. Reaching the native finite envelope does not expand it or consume additional XP on subsequent ticks. Valid fractional native levels retain the existing cast-to-int semantics; no-progress ticks do not rewrite their raw value. Nonfinite/negative progression inputs must not be turned into rewards or silently reset; the correction ends that arithmetic attempt with no level gain and leaves the original stored values intact.

## Unsupported-limit observation

The actual original consumer reports a short private status to the exact canonical connected ServerPlayer when it observes an unsupported input, finite level limit, unrepresentable XP debit, or unsupported native balance. The report uses the original overworld gameTime solely to bound feedback to once per 1,200 native ticks. A weak per-session entry contains only the last report time; it is not persisted and owns no progression, XP, cooldown, or recovery receipt. A supported observation clears the entry. The read-only `NativePlayerLevelRuntime.status` recomputes the current status from the real owner and original world cap.

No global broadcast, per-tick log spam, numeric-state rewrite, new balance, or NPC conversion is involved. The genuine administrator increasing branch gives its actual target a similarly bounded refusal if the requested original additions would create a nonfinite balance.

## Required controls

The drafted pure JVM suite has 20 controls: low-level parity against 1,000 independent wide iterative examples, exact threshold and one-ULP neighbors, fractional earned residuals, the first int-overflow frontier, zero-XP refusal, finite caps and above-cap retention, the existing finite envelope, exact refusal at maximum finite XP, invalid numbers and raw-bit preservation, wide positive skill rewards, administrator floor arithmetic, and finite-addition admission. A million-level backlog has a bounded timeout and retains exactly 0.5 XP. All 20 focused JVM controls pass in the frozen thin run; the isolated unit runtime uses only these compiled classes and JUnit.

Independent Python Fraction examples are retained as source-analysis evidence, not JVM or runtime qualification. The original `build-support/player-level-arithmetic-audit/counterexamples.json` records the earlier mathematical proposal; the frozen review's `exact_contract_reference.json` explicitly applies the subsequently approved exact-double residual refusal and retains the earlier file's hash rather than overwriting it. Examples include:

- From level 134,217,728 with zero XP: no advancement and zero residual.
- From level 134,217,727 with exactly 2,147,483,640 XP: level 134,217,728, zero residual, then no replay gain.
- From level one with 8,000,016,000,000.5 XP: level 1,000,001 and exactly 0.5 residual.
- From level two, the rounded double cost to level 134,217,729 is eight XP short of its exact cost. The correct result is level 134,217,728 with 2,147,483,648 XP, not the unaffordable next level.
- At cap 300, a level-299 balance of 4,809.25 spends the original 4,792 and retains 17.25.
- The original skill reward for 715,827,883 gained levels must remain positive 2,147,483,649; no negative balance or saturation can replace it.
- From level one with stored XP `0x1.c71c71e38e38fp+61`, the exact native result is level 715,827,884, residual 392, and skill reward 2,147,483,649. An existing skill balance of 12.5 becomes 2,147,483,661.5.
- From level one with Double.MAX_VALUE XP, the entire advance is refused because its exact residual is not representable. Level one and every original XP bit remain unchanged.

## Native acceptance plan

Five drafted native cases run in distinct batches so their original gamerule scopes cannot race. Each restores the original level cap, story-mode and mob-spawning rules, fixture blocks, listeners, and actual player connections even on failure. Controlled starting balances are disclosed prerequisites, not newly observed quest or combat earnings.

| Native case | Actual owner and required observations |
| --- | --- |
| Frontier | Real canonical login and connection-owned ServerPlayer.doTick; the last safe cost crosses level 134,217,728 once, zero XP at that level does not advance, and ordinary level 6 reaches 9 with residual 7.25. |
| Unsupported limits | The actual player tick refuses Double.MAX_VALUE's unrepresentable debit and an invalid native SkillPoints balance, preserves the measured original balances, and delivers one real private refusal across three native posts. |
| Large delta and ceiling | The native player owner consumes the disclosed large exact budget, applies a positive 2,147,483,649 skill reward and all six aggregate stat rewards once, and preserves its original effects. A second actor pays the exact last cost to the original ceiling. |
| World cap | A real cap of 300 leaves exact excess XP, executes the original later peak announcement, and does not demote or consume XP from an existing level-500 actor. |
| Administrator | The actual registered permission predicate rejects an unprivileged source; the genuine parser refuses 501; the authorized 500 increase and level-5 decrease retain their original distinct five-stat/XP/skill behavior. A separate disclosed prior-state control rejects an authorized increase that would create an infinite stat. |

Player-tick cases observe three actual PlayerTickEvent.Post callbacks and assert that the original ServerPlayer.doTick is on the live stack; they do not invoke a tick manually or post synthetic events. The administrator component case uses only the original registered dispatcher and claims no elapsed player-tick evidence. Original maximum-XP, rank/cap announcement, stat/reward settlement, sync, sound, and level-up effect producers remain enabled. The fixture writes the controlled before state, actual post observations, native private messages, and command outcomes under `native-player-level-proof/` for diagnosis. All five native components pass in the full 88-case native checkpoint. The administrator fixture records permission predicates for every actual `slr/name/level/amount` node because two original SLR builders can install the permission requirement at different nodes; it retains the actual unauthorized dispatch, parser and balance checks.

## Paths and qualification boundary

- `addon/src/main/java/com/huntersandgates/progression/NativePlayerLevelArithmetic.java`
- `addon/src/main/java/com/huntersandgates/progression/NativePlayerLevelRuntime.java`
- `addon/src/main/java/com/huntersandgates/mixin/NativePlayerLevelArithmeticMixin.java`
- `addon/src/main/java/com/huntersandgates/mixin/NativePlayerSetLevelRewardMixin.java`
- Append-only registration in `addon/src/main/resources/huntersgates.mixins.json`, rebased on the current main preimage before integration.
- `addon/src/test/java/com/huntersandgates/progression/NativePlayerLevelArithmeticTest.java`
- `addon/src/gameTest/java/com/huntersandgates/test/NativePlayerLevelArithmeticGameTests.java`
- This documentation, refined to distinguish source, JVM, and native qualification results.

The integrated implementation and append-only registration pass actual transformed native qualification in the combined checkpoint, after the focused JVM suite. No player SavedData, original capability schema, EvolutionPolicy schema, or NPC continuation file changes. The genuine command grammar remains 0..500, while the large-delta native proof belongs exclusively to original player-tick progression.
