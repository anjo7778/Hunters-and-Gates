# Shared Monarch God readiness: development assessment

**Iron Body completed five trials and was denied solo GOD entry.** The [original Linux campaign](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/49031918297/job/150817671096) confirms two distinct requirements. Returned Divine opens the compatibility path. Native Society still requires sufficient power for the actual gate. The shared controller has no earned leveling route between those steps.

## Native admission and calculated gap

The unchanged [`NativeSharedMonarchGodContinuation.open`](../../addon/src/gameTest/java/com/huntersandgates/test/NativeSharedMonarchGodContinuation.java) requires the actual `GateEntryManager` snapshot to permit solo entry, gate rank 9 and hunter rank score 6, without a permit. It does not require `nationalLevel=false`. In pinned SLHS, both `buildSnapshot` and `handleAction("solo")` call `assessSolo` with the actor's actual native Society recognition flag. With the normal solo-power rule enabled, its GOD-rank branch uses `gateTeamPower(9)=90,000` and these multipliers:

| Actual native recognition | GOD solo multiplier | Required power |
| --- | --- | --- |
| National | 1.55 | 139,500 |
| Not National | 2.1 | 189,000 |

The earlier statement that National status was not an input to this component was incorrect. The original `c4bba877` run retained genuine National recognition for the positive Plague actor and for the distinct-source negative. Pinned `PlayerNationalRecognition.tick` evaluates online actors every 200 Overworld ticks; S rank, level at least 100, power at least 8,500 and world rank 1–10 qualify. The failed distinct-source actor's saved profile records world rank 6 and power 40,910. This was legitimate native recognition, rather than a supplied exemption. The original ordinary-S fixture separately retains its pre-recognition `!nationalLevel` guard; its bounded construction cadence leaves later native recognition active. The [source-bound correction](../verification/alpha2-shared-god-national-threshold-20261212.json) records the exact native owners and evidence.

## First measured post-Divine solo check

The level-150 historical component ran at commit `465311fbf5d02a7b605f865880db6c40984ea2f0`, tree `9094adcfd1878e20ef358ad6dd4381c1ae0d05e6`. The [original archive](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/49031918297/artifacts/16643566292) has SHA-256 `de91743f3cce2a6bb2515c4a7fdbb5cfe272d9f3964febfa84541d83021e34be`. The [read-only return inspector](../../tools/inspect_alpha2_shared_returns.py) checked all five original player/world hash pairs and actor identity. The journey ended with a rejection after 30 paid casts at age 7,285.

| Returned stage | HP | Food | Level | Unspent points | XP bank |
| --- | ---: | ---: | ---: | ---: | ---: |
| Discovery | 97.56 | 16 | 150 | 310 | 157.31 |
| Attunement | 97.56 | 16 | 150 | 310 | 157.31 |
| Partial | 95.36 | 16 | 150 | 310 | 157.31 |
| Complete | 94.70 | 15 | 150 | 310 | 157.31 |
| Divine | 65.08 | 14 | 150 | 310 | 157.31 |

The original server reported National recognition and personal power 42,140. The solo requirement was 139,500, a gap of 97,360. The offer of a permit does not qualify this route. No GOD entry, fight or combined campaign passed. The next progression run needs genuine XP and measured native investments, with the same actor, unchanged admission rules and deadlines. Replaying the original five stages alone provides no evidence of closing that gap. Recheck recognition from each new actor's own snapshot.

`GateEntryManager.playerRating` passes five raw native stats to `HunterWorldLeaderboard.calculatePlayerPower`: Strength, Vitality, Intelligence, Speed and Perception. Durability is excluded. For S rank, level `L` and that stat sum `S`, the native formula is:

```text
round(4400 * (0.85 + 0.015*L + 0.9*(L/100)^1.35)
           * (1 + 0.55*log1p(S/250) + S/4000))
```

The [declared historical start](../../addon/src/gameTest/java/com/huntersandgates/test/NativeSharedMonarchJourneyGameTests.java) has `L=150`, `S=810` and 390 unspent points. Its calculated power is 40,910; spending all those existing points yields 46,437. Native `LevelUpProcedure` adds one to each counted stat and `LevelRewardRules` awards three points per earned level. Native investment costs one point per attribute. Under that previously documented model, investing all existing and newly earned points gives `S(L)=1200+8*(L-150)`. The corrected projections are:

| Projection from level 150 | First level at 139,500 | Power there | Native XP from level 150 | First level at 189,000 |
| --- | --- | --- | --- | --- |
| Invest all original and newly earned points | 336 | 140,013 | 723,168 | 412 |
| Keep the actual 80 S-entry points invested; invest no further points | 372 | 139,819 | 927,072 | 459 |
| Invest no points from the historical start | 376 | 139,893 | 951,008 | 463 |

The second row uses `S(L)=890+5*(L-150)`; the third uses `S(L)=810+5*(L-150)` and is a comparison model, since the current ordinary-S route actually spends 80 points. In the fully invested National model, level 335 gives 139,405 power and level 336 gives 140,013. The fully invested non-National model still first reaches 189,448 at level 412.

Level 150 to 336 costs **723,168 native XP** using `8*(336^2-150^2)`; the non-National level-412 projection costs 1,177,952 XP. This excludes any existing XP bank and separately earned quest rewards. The unchanged curve is also documented by [`UncappedProgressionRules.requiredBetween`](../../addon/src/main/java/com/huntersandgates/progression/UncappedProgressionRules.java). These are conditional arithmetic projections, not fixed required levels, granted levels or points, an implemented progression route, native admission, or completed campaign evidence. Every modeled award and investment would have to occur through its real native owner.

## Actual reward routes and finite bounds

The current [S Aetherium gallery](../../addon/src/main/resources/data/huntersgates/slr/dungeons/aetherium_vault_trial.json) has two level-70 demon knights and one Cerberus. Its pools provide no explicit XP; native `XPGainProcedure` uses the dungeon fallback: 14 + 14 + 140 base XP. At normal difficulty, player multiplier 1, default XP rule 10 and even the maximum native mob multiplier 3, that is at most 378 kill XP per clear. The fully invested arithmetic model would need at least 1,914 clears for the National projection, or 3,117 for the non-National projection. No such repeat route has been demonstrated within the existing 89,000-tick/35-minute journey, including entry, combat and physical return. [Authority chambers](../../addon/src/main/java/com/huntersandgates/monarch/MonarchAuthorityArena.java) explicitly supply `baseXp=0` and cannot supply that progression.

Genuine larger donor S raids pay more. Pinned `CorruptedCelestialCitadel.RANK` is actual S; its shipped dungeon has 9–12 rooms, weighted mean normal base XP 928.46 and boss base XP 6,000. A **hypothetical** 25-normal-kill clear at the same difficulty/multipliers yields approximately 21,909–65,726 XP across the native mob multiplier range 1–3: approximately 12–34 clears for the fully invested National projection, or 18–54 for the non-National projection. Neither that roster nor its timing has been observed for this actor. `HunterKillXp.earns` excludes dungeon-spawned bodies, preventing a second payout from that handler. Genuine contract or consumed earned-stone rewards are separate inputs and are excluded from this model.

The current journey controller assumes one room, at most four encounters and eight original enemies. A multi-room raid controller and a measured complete raid would be needed before accepting a readiness loop within the existing limits. No such loop, start change, permit, reward adjustment, timer extension or admission bypass is introduced here.

The original four-case Plague replay at `011c998037258a9abdfec9386b41f839f15cb948` found an earlier entry gap: its actual S snapshot reported 40,910 power against the unchanged 42,000 pre-recognition solo threshold. The native-Job admission negative passed; the journey and both reentrant negatives failed at that S gate, with zero completed returns. The follow-up driver uses real Strength-button inputs from the unchanged 390 available points until that original snapshot permits entry. The completed `c4bba877` replay observed the predicted eight ten-point inputs, 310 remaining points and 42,140 power for the positive and reused-source-negative actors. That run still finished with one pass and three failures; its positive timed out in the first original encounter. The distinct-source negative instead reached its initial assessment after legitimate native National recognition. None of these results supplies a later Divine power snapshot or qualifies the GOD continuation.

## Native investment input and evidence

Pinned `PanelRework2ButtonMessage.handleButtonAction(player, buttonId, x, y, z, amount)` is the server action for stat investment. IDs 0–4 select Strength, Agility, Perception, Vitality and Intelligence. Explicit amounts 1, 5 or 10 reach the native `StatInvestmentHelper` debit. The adopted [`NativeWideStatInvestmentMixin`](../../addon/src/main/java/com/huntersandgates/mixin/NativeWideStatInvestmentMixin.java) preserves the existing point bank and 1:1 cost. Any future readiness pilot must observe native XP awards, level rewards and these real inputs on the same surviving returned actor, then read the original admission snapshot. It must not write levels, XP, HP, MP or admission state.

The [journey driver](../../addon/src/gameTest/java/com/huntersandgates/test/NativeSharedMonarchJourneyGameTests.java) preserves previously verified return checkpoint references in a separate bounded failure diagnostic. The [host verifier](../../tools/run_alpha2_shared_monarch.py) still requires the complete passing journey, exact original S-investment inputs, all five returns, original donor observations, exact passing XML and successful process. Completed Divine checkpoints in a failed run do not turn the combined case into a pass. The `011c998` replay exercised the failure writer with no returns; it provides no earned-stage qualification.

## Reproducible native source identities

The method and shipped-resource findings above were inspected in these pinned archives; no runtime process was launched for this assessment. The classes can be inspected with JDK 21 `javap -c -p -classpath ARCHIVE CLASS`. Pool/room JSON lives under `data/slrdungeons/slr/` in the Expansion archive.

| Archive | SHA-256 |
| --- | --- |
| `SLR1.3.3.jar` | `06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb` |
| `SLHS-1.0.11.jar` | `f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd` |
| `slrdungeons-0.34.1-beta.jar` | `e11c44be97e7461913a83a6223432a6bf7377db1b33e27e466540ad3fe21b197` |
