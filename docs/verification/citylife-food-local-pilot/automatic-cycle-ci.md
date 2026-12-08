# Automatic local food cycle: published-source CI

**The published increment passed its food-cycle, optional-Society and main addon evidence gates.** This report qualifies commit `2cfb8d8a1a8f291a7e7c4fa227edf2446b386cdf`; it does **not** qualify the pending restart additions. The overall addon workflow still had two completed failed jobs and three active jobs at this snapshot.

Snapshot: **2026-12-08 09:18:50 EST** (14:18:50 UTC). IDs, hashes, exact native reports and the evidence bounds are retained in [automatic-cycle-ci.json](automatic-cycle-ci.json).

## Exact source

| Identity | Value |
|---|---|
| Published head | [2cfb8d8a1a8f291a7e7c4fa227edf2446b386cdf](https://github.com/anjo7778/Hunters-and-Gates/commit/2cfb8d8a1a8f291a7e7c4fa227edf2446b386cdf) |
| Tested PR merge | [262cbab413e29f5dbd4a8d02927a0a69bf787158](https://github.com/anjo7778/Hunters-and-Gates/commit/262cbab413e29f5dbd4a8d02927a0a69bf787158) |
| Both Git trees | `ac8b43a322c9d50a4a69c5827b6db68c06ff6b1a` |
| Addon workflow | [Run 48074766741](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48074766741) |

The merge artifact identifies the same source tree as the published head. [Compatibility run 48074766767](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48074766767) and [packaged parking run 48074766748](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48074766748) also passed.

## Completed food and optional-Society jobs

| Job | Profile | Result |
|---|---|---|
| [147506704976](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48074766741/job/147506704976) | food-economy / native-local-city-supply (pilot=true) | Passed |
| [147506705503](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48074766741/job/147506705503) | food-economy / native-local-city-supply (pilot=false) | Passed |
| [147506704339](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48074766741/job/147506704339) | food-economy / native-food (food-without-society-pilot-requested) | Passed |
| [147506704407](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48074766741/job/147506704407) | food-economy / native-food (food-without-society) | Passed |
| [147506704214](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48074766741/job/147506704214) | food-economy / native-food (all-food-mods) | Passed |
| [147506704259](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48074766741/job/147506704259) | food-economy / native-food (no-food-mods) | Passed |
| [147506705250](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48074766741/job/147506705250) | food-economy / rendered-food | Passed |
| [147506704464](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48074766741/job/147506704464) | currency-economy / native-credits (lightman-without-society) | Passed |

The [enabled-cycle artifact](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48074766741/artifacts/16174413653) contains one passing native case and records **two automatic eight-loaf deliveries**, source stock **16→0**, receiver stock **16→32**, and conserved total money **1,001,100→1,001,100**. The original driver walked approximately **92.804 blocks**, physically returned, and completed the observation in **2,227 world ticks**; fixture cleanup was verified.

The [disabled-cycle artifact](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48074766741/artifacts/16175040694) contains the same passing case with the flag off: **440 ticks**, no deliveries or movement, unchanged stock and money, and verified cleanup. Both use the original **200-tick scheduler interval**. Their checkpoint timestamps are first-observed world ticks, not filesystem-write timestamps. The pilot remains disabled by default. These cases qualify an explicitly commissioned local scene.

## Main build, native cases and complete benchmark evidence

[Main job 147506703826](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48074766741/job/147506703826) passed, including optional-Society absence, evidence collection, bounded retention, packaging and uploads. The [main artifact 16176216803](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48074766741/artifacts/16176216803) records:

| Evidence | Passed | Failed / skipped |
|---|---:|---:|
| Unit tests | 1,500 | 0 / 0 |
| Full native tests | 1,180 | 0 / 0 |
| Native tests without Society | 699 | 0 / 0 |
| Exact required Society cases | 193 / 193 | 0 / 0 |

Both benchmark profiles passed. The full and absent-Society native XML counts were also independently parsed.

The artifact retains the **complete 21,072,022-byte full native log**, beyond the previous 16 MiB bound. That actual CI source was read by the repaired benchmark reader, copied through complete bounded retention, verified byte-identical, and parsed again. Packaging's independent Society evidence check also passed using required-case Java sources read from the exact published head; the collector and packaging code used for this recheck matched that head.

- Full retained log SHA-256: `8930fefda0494fad8ffa782b03a29c8ea25d67875a354f2dbde7062b7e72dd60`.
- Main ZIP SHA-256: `ab3a760252e771826221ff5ce029c0d209747e39fd243c7e1dbd1f648c2a6c8c`.

Complete benchmark logs remain bounded at **128 MiB**. The **16 MiB XML/incidental-log bound**, **64 KiB payload bound**, exactly-one requirement, schema/profile/source checks and independent packaging re-read remain in force. A summary or truncated source cannot substitute for the complete log.

## Other observed workflow failures

[City job 147506704210](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48074766741/job/147506704210) retained **1,221 native cases: 1,220 passed and one failed**, with no errors or skips. The failed case was `NativeSocietyMonarchCombatGameTests.briefHeatAndExitBetweenWinterPulsesResetShatterBuildup`. Its six damage receipts were `[1.5, 1.5, 1.5, 1.5, 1.5, 9.5]` at ticks `[43560, 43580, 43600, 43620, 43640, 43680]`; the final **40-tick** gap violated its existing **20-tick** pulse assertion. The new city-food case passed in that same profile. The physical reason for the missing receipt remains unproven.

[Client job 147506704359](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48074766741/job/147506704359) logged `Timed out: actual native NPC caster gesture screenshot; screen=none` at `RenderedClientSmoke.java:4802`, the same observed boundary as the previous head. Gradle returned success; the following evidence step correctly rejected the failed native result with `Rendered client did not pass for the current source commit.` The timeout's physical cause remains unproven.

The cited winter/client sources, verifiers and workflows were unchanged from `d0811961` to `2cfb8d8a`. This establishes their file-change context, **not complete causal independence** from every change. No cross-lane fix was made. These remaining failures prevent treating the overall workflow or release as fully qualified.
