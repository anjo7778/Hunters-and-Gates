# Shared Monarch God readiness: development assessment

**2026-12-11; source review from `8b08366`. No completed readiness campaign is claimed.** Earned Divine qualifies the returned actor for the shared compatibility path. It does **not** automatically satisfy the separate native strength requirement for ordinary God gate entry. The current driver has no earned progression continuation between those stages. Its combined Authority/God result remains unqualified.

## Native admission and calculated gap

The unchanged [`NativeSharedMonarchGodContinuation.open`](../../addon/src/gameTest/java/com/huntersandgates/test/NativeSharedMonarchGodContinuation.java) requires the actual `GateEntryManager` snapshot to permit solo entry, gate rank 9 and hunter rank score 6, without a permit. In pinned SLHS, `assessSolo` requires S or National status and, with the normal solo-power rule enabled, `gateTeamPower(9) * 2.1 = 189,000` power for this non-National S actor. National status has a separate 139,500 threshold; it is not an input to this component.

`GateEntryManager.playerRating` passes five raw native stats to `HunterWorldLeaderboard.calculatePlayerPower`: Strength, Vitality, Intelligence, Speed and Perception. Durability is excluded. For S rank, level `L` and that stat sum `S`, the native formula is:

```text
round(4400 * (0.85 + 0.015*L + 0.9*(L/100)^1.35)
           * (1 + 0.55*log1p(S/250) + S/4000))
```

The [declared historical start](../../addon/src/gameTest/java/com/huntersandgates/test/NativeSharedMonarchJourneyGameTests.java) has `L=150`, `S=810` and 390 unspent points. Its calculated power is 40,910; spending those existing points yields only 46,437. Native `LevelUpProcedure` adds one to each counted stat and `LevelRewardRules` awards three points per earned level. Native investment costs one point per attribute. Under that model, spending all existing and newly earned points first reaches 189,448 power at level 412. Without investment, the first qualifying level is 463.

Level 150 to 412 costs **1,177,952 native XP** using `8*(412^2-150^2)`. This excludes any existing bank and separately earned quest rewards. The unchanged curve is also documented by [`UncappedProgressionRules.requiredBetween`](../../addon/src/main/java/com/huntersandgates/progression/UncappedProgressionRules.java). These calculations are planning estimates, not native admission or completed campaign evidence.

## Actual reward routes and finite bounds

The current [S Aetherium gallery](../../addon/src/main/resources/data/huntersgates/slr/dungeons/aetherium_vault_trial.json) has two level-70 demon knights and one Cerberus. Its pools provide no explicit XP; native `XPGainProcedure` uses the dungeon fallback: 14 + 14 + 140 base XP. At normal difficulty, player multiplier 1, default XP rule 10 and even the maximum native mob multiplier 3, that is at most 378 kill XP per clear. At least 3,117 clears would be needed for the calculated gap. Repeating this gallery is unsuitable within the existing 89,000-tick/35-minute journey, including entry, combat and physical return. [Authority chambers](../../addon/src/main/java/com/huntersandgates/monarch/MonarchAuthorityArena.java) explicitly supply `baseXp=0` and cannot supply that progression.

Genuine larger donor S raids pay more. Pinned `CorruptedCelestialCitadel.RANK` is actual S; its shipped dungeon has 9–12 rooms, weighted mean normal base XP 928.46 and boss base XP 6,000. A **hypothetical** 25-normal-kill clear at the same difficulty/multipliers yields approximately 21,909–65,726 XP across the native mob multiplier range 1–3, or 18–54 clears for the gap. Neither that roster nor its timing has been observed for this actor. `HunterKillXp.earns` excludes dungeon-spawned bodies, preventing a second payout from that handler. Genuine contract or consumed earned-stone rewards are separate inputs and are excluded from this model.

The current journey controller assumes one room, at most four encounters and eight original enemies. A multi-room raid controller and a measured complete raid would be needed before accepting a readiness loop within the existing limits. No such loop, start change, permit, reward adjustment, timer extension or admission bypass is introduced here.

## Native investment input and evidence

Pinned `PanelRework2ButtonMessage.handleButtonAction(player, buttonId, x, y, z, amount)` is the server action for stat investment. IDs 0–4 select Strength, Agility, Perception, Vitality and Intelligence. Explicit amounts 1, 5 or 10 reach the native `StatInvestmentHelper` debit. The adopted [`NativeWideStatInvestmentMixin`](../../addon/src/main/java/com/huntersandgates/mixin/NativeWideStatInvestmentMixin.java) preserves the existing point bank and 1:1 cost. Any future readiness pilot must observe native XP awards, level rewards and these real inputs on the same surviving returned actor, then read the original admission snapshot. It must not write levels, XP, HP, MP or admission state.

The [journey driver](../../addon/src/gameTest/java/com/huntersandgates/test/NativeSharedMonarchJourneyGameTests.java) now preserves previously verified return checkpoint references in a separate bounded failure diagnostic. The [host verifier](../../tools/run_alpha2_shared_monarch.py) still requires the complete passing journey, all five returns, original donor observations, exact passing XML and successful process. Completed Divine checkpoints in a failed run do not turn the combined case into a pass. Native exercise of the failure writer remains pending.

## Reproducible native source identities

The method and shipped-resource findings above were inspected in these pinned archives; no runtime process was launched for this assessment. The classes can be inspected with JDK 21 `javap -c -p -classpath ARCHIVE CLASS`. Pool/room JSON lives under `data/slrdungeons/slr/` in the Expansion archive.

| Archive | SHA-256 |
| --- | --- |
| `SLR1.3.3.jar` | `06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb` |
| `SLHS-1.0.11.jar` | `f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd` |
| `slrdungeons-0.34.1-beta.jar` | `e11c44be97e7461913a83a6223432a6bf7377db1b33e27e466540ad3fe21b197` |
