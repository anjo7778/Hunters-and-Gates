# Native intelligence workload: failure-only observation

The hosted city profile failed one native body-invariant assertion. One focused run with the unchanged workload and a failure-only XML diagnostic passed; the hosted cause remains unknown. No movement, AI, attribute, terrain or production behavior was changed.

## Hosted evidence

[Powers job 146972127594](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47917725329/job/146972127594) ran PR #275 head `f1da3c97f5654db0fe3d074263a22a08d420732b`, synthetic source `a02ad9f2d08c226729fe9a104ad409bc385e3271`, tree `e2063fb7f05b69accbfc84d0006022ccfe236a56`. The original `-PfullPackRuntime=true -PcityRuntime=true` native suite reported **1,202 cases and one failure** in `monsterIntelligenceMeasuresEveryPresetAndFairNativeBacklog`:

> Measurement keeps ordinary native AI and native movement statistics

That assertion requires the body to be alive, ordinary AI to remain enabled, and its effective movement speed to exactly equal its initial value. The original XML does not identify the failed conjunct or body. Artifact `16108281340` is 51,745 bytes, SHA-256 `a1b351026e85cdf8144d64c4e9f874ec84a00d4771b55b7a1605b3d946ed0d31`. Subsequent city rendering and save/rejoin were skipped.

## Diagnostic scope

The diagnostic preserves the exact short-circuit predicate and only augments its first failing XML message. It records the actual body/sample, health/removal/AI, expected/current/base speed, bounded modifier/effect lists, position, velocity, ground/fall state, arena center and a floor probe read only from an already loaded chunk. The message is capped at 4,000 characters, with omission counts and an exception-safe fallback to the original assertion.

All 16 bodies, 2,048 stored identities, four-decision budget, 16 profile pairs, original 40-tick samples, 10-tick warm-up and 12,000-tick deadline are unchanged. No additional success-path observations or retention workflow were added. Removing the diagnostic hunks recovers the complete original source bytes. Root and the independent integration reviewer cleared the exact patch.

## Focused result and limits

The single original case ran under the same city runtime flags at source `6578e48bcdfc09ec09ecfba1a47e09319f378334`, tree `51f2128b8155116ca6bcb5e8d521fa563b69527f`, from **22:06:58.941353 to 22:10:17.857194 UTC on December 7, 2026**. The process exited zero with clean, unchanged source; the XML contains exactly one case and no failures, errors or skips. Whole-process time was 198.915841 seconds; the native framework reported 50.33 seconds and the XML case reported 48.815 seconds.

The completed benchmark contains all 16 sophistication/retention pairs. Every pair served all 16 bodies, retained 2,048 stored identities, observed a maximum of four decisions and a nonempty deferred queue. Sample observations were 39 or 40 ticks, within the original requirement; first service was at most three ticks.

The failure-only helper was **not invoked** because the original body assertion passed. This run establishes compilation and one unchanged workload execution; it does not reproduce the hosted failure, demonstrate the new failure message being emitted, establish a repair, qualify the full city suite, or support a performance claim. The exact failed hosted condition still needs the retained state from a future occurrence.

Execution, native XML and log hashes, source identities and the authenticated hosted artifact are recorded in `native-budget-workload-observation.json`.
