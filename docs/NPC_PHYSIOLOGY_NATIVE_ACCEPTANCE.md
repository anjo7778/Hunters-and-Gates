# Prospective native physiology acceptance

This package adds a dedicated original-owner acceptance case and an independent original-file reader for the first IE-04 physiology slice. The production implementation has 31 new model/codec/maximum-shape controls; the separate acceptance reader has 47 synthetic corruption controls. Neither count is a native gameplay verdict. The fixture thin-compiles against the current full native dependencies, and its source-only owner/event review found no blocker. The fifth fresh transformed native run and its strict original-file reader now pass; an independent readback confirms the same result.

## Qualified fifth run

The source-bound `physiology-standalone-fifth` run exited 0 in 46.10 seconds. Its original GameTest XML contains exactly the required executed case, and the strict reader passes all nine original saved phases. A second agent independently verified all 93 archived members (18,020,357 original bytes), reran the unchanged reader against the original files, and obtained the same result. The captured source, compiled classes, processed resources, native JARs, classpath and argument files remained unchanged around the run and independent readback. The machine-readable record is [NPC_PHYSIOLOGY_NATIVE_EVIDENCE.json](expansions/infinite-evolution/NPC_PHYSIOLOGY_NATIVE_EVIDENCE.json).

| Original observation | Fifth-run result |
| --- | --- |
| Actual measured time | Three intervals of 1,200 native ticks; 3,600 total |
| First admitted wear | `6971/7008000` years; condition `0.9999950263984019` |
| Disabled interval | Wear and condition unchanged; the interval is consumed on resume |
| Final admitted wear | `641/350400` years; condition `0.9999908533105023` |
| Original native power | `972565 → 972560 → 972556`; exact counterfactual without wear remains `972565` |
| Younger native condition | `1.0` through the elapsed and reload measurements |
| Original factory reload | Same-process `HunterSocietySavedData.FACTORY`; exact saved Life and controlled profiles retained; stale owner refuses projection |
| Original damage | One disclosed hostile input `1`; positive native damage `0.09876543`, HP `2129.65 → 2129.551` |
| Original injury | Separate two-day MINOR input; native base factor `0.84`, composed condition `0.8399923167808219`, HP unchanged |

The accepted original world archive is `physiology-standalone-fifth-native-world.tar.gz`, SHA-256 `c951365091b2edc50fa6fc7c1d74dd173b04057510b9e65fa9f315a8e20bf9ba`. The exact source manifest is `8bd381f31eff439abc5bce76c68e20823a26fff814f62eb892f74ecb0c88f2f8`; the independent qualification receipt is `954bc0d4db36c2d99bd7515730fdd320798f074316e2c4ebaec6912bf8236aab`. The JSON binds the XML, original report, strict reader output, archive index, logs and all four preceding failed archives. Those failures retain their original verdicts; this new run supplies the acceptance result.

This qualifies the first prospective condition slice and same-process original-factory file reopening. It does not qualify a cold process restart, natural lifespan, age-related death, earned longevity or immortality, and does not complete all accepted IE-04 behavior.

## Actual case and runner boundary

The single case is `NativeSocietyPhysiologyGameTests.realElapsedConditionConsumesPauseAndReopensItsExactOriginalOwner`, in batch `huntersgates_physiology`, with the original 6,000-tick case bound. It belongs in its own fresh full-Society native task, `runNpcPhysiologyGameTest`, because it temporarily owns calendar settings and replaces the original SavedData instance during its disclosed reload check. It must not run concurrently with another calendar or Society fixture. The dedicated generator is enabled only by `huntersgates.npcPhysiology`; ordinary runs do not register this owner-replacement case. The dedicated workflow captures and rechecks the exact published source, production/test classes and processed resources around the native JVM before running its independent reader. The preceding original world must be archived before the preparation task accepts another run.

After the actual case passes, run:

```sh
python tools/verify_native_physiology.py addon/build/gametest-npc-physiology/world/physiology-evidence --xml addon/build/gametest-npc-physiology/gametest-results.xml --output physiology-verification.json
```

The source-bound runner must retain the original native world, XML, logs, source/class/resource/JAR manifest and all `physiology-evidence` members. The reader requires the exact case to have passed once. It does not infer success from an evidence filename, a helper return, or synthetic test data.

## Disclosed prerequisites and measured sequence

Before measurement, the fixture completes original Society bootstrap, creates two new ordinary noncanonical native S/Fighter profiles, and initializes the original dossier before setting valid controlled prerequisites. Their native level is 100, potential 60, awakening power 900,000 and ceiling 1,200,000; the original native power owner computes the actual baseline. These values are controlled representation prerequisites, not earned progression claims. Neither profile adopts continued growth. Their original biographies have known ages 60 and 40 before prospective adoption.

The actual world owner selects the already-supported one-minute duration for each solar phase, enables ordinary daylight progression, and uses the registered `hunterage adopt` and `hunterphysiology adopt` commands. No measured native day, game time, Society cycle, civil age or physiological wear is written by the fixture.

Three separate intervals of exactly 1,200 actual native ticks follow. The first runs with physiology enabled, then the real pause command settles its admitted future fraction. Civil time continues through the second interval with physiology paused. The real resume command consumes that disabled interval without banking it. The third interval runs enabled and ends with another actual pause. The younger person's native condition stays unchanged. The older person's exact wear must equal only the two enabled admitted civil fractions divided by 365.

The fixture records both the transformed private original condition function, read reflectively without changing its accessibility in production, and the resulting original native integer power. The reader independently applies the pinned original mastery and positive `Math.round` calculation to saved level, potential, awakening, ceiling and equipment inputs. It requires a representable power decrease after the first interval. A high controlled baseline alone is not treated as evidence that rounding changed.

## Original save and identity proof

There are nine ordered actual file snapshots: `adopted`, `first-paused`, `disabled-elapsed`, `resumed`, `second-paused`, `file-reopened`, `same-tick-replay`, `before-physical`, and `original-injury`. Each snapshot flushes the original server save and copies the original `level.dat`, Society SavedData, and living-time SavedData. The final two also retain original terrain and entity region files for the two managed bodies. Member hashes and the original Life JSON bytes are checked independently.

The second paused snapshot is loaded through `HunterSocietySavedData.FACTORY` into a distinct original `DimensionDataStorage`. Exact complete Life and controlled profile serialization must survive the original outer load. Before installation the loaded owner cannot supply a live physiology projection. Once installed in the actual overworld data storage, it alone supplies the worn condition; the stale prior owner returns the original condition and remains unchanged after a read/observe attempt. This is an actual original-file factory reopen in the same process. It is not a separate-JVM restart claim.

Repeated same-tick status and observation must preserve the complete Life and controlled profile bytes. Across real elapsed time the reader instead compares exact intrinsic identity, level, XP, awakening, equipment, wallet, training/raid and injury inputs; it does not prohibit legitimate unrelated native bookkeeping.

## Original physical and injury owners

After the clock/reload measurements, two actual original Hunter entities are registered and bound to those exact canonical profiles in a disclosed supported empty test arena. The fixture waits 40 actual native ticks, flushes their actual entity files, and submits one original `hurt(mobAttack(originalZombie), 1)` input. A bounded read-only `LivingDamageEvent.Post` observer must see the same target, attacker, source and tick, positive actual damage and nonlethal HP loss. The final original entity save must agree. No damage result or HP value is forced.

The fixture then independently invokes the original `HunterStateManager.injure` API with a disclosed two-day MINOR injury. It requires the original injury/status/counter changes, the native 0.84 injury multiplier composed once with existing wear, unchanged actual body HP, and unchanged physiological wear. This separate controlled injury input does not claim that the prior one-HP hit naturally produced an injury. It proves that the established native injury owner remains effective and distinct.

Failure observations are written before cleanup. Cleanup restores the prior calendar/service settings and removes only the controlled profiles/bodies while retaining the current canonical reloaded SavedData object and its actual background native progress.

## Scope and current evidence

The first thin compile preserved a test-only API error: the native condition method is private. The corrected fixture reads that exact method through a cached test-only reflection handle. The second one-class compile passed in 3.170 seconds at 256 MiB, with unchanged source and dependency hashes. The independent source review covers command/clock ordering, exact owner replacement, stale refusal, actual damage observation and the original injury input. The 47 reader controls cover malformed fractions, original-file corruption, chronology substitution, paused banking, same-tick replay, rounding provenance, copied damage observations and injury/HP attribution.

The fifth run and independent original-file readback establish prospective condition within the disclosed prerequisites. It does not claim natural lifespan, age-related death, earned longevity, immortality, historical catch-up, a real-world balanced aging rate, or a new combat/health/resource owner.

## First actual native diagnosis: retained original rank metadata

The first dedicated actual run failed before a measured interval, at the adoption conjunction. The preserved original failure file has both native conditions 1.0, zero wear, original power 972,000, level 100, XP 0 and unchanged controlled wallets. Both profiles contain the established schema-1 `huntersgates_growth` native-rank/counter record with no `evolution` payload. The existing bounded reconciliation owner enrolls that record after profile registration and Society initialization; it is independent of optional continued evolution.

The former fixture assumption that the entire growth carrier was absent was therefore false. The correction keeps full native profile equality at adoption, compares the exact previous legacy growth state, and requires continued evolution and growth quarantine to remain absent. It records each assertion constituent and any changed original native field before failure. The reader now validates and preserves this original schema-1 identity, rank, curve, power bases and counters; it does not delete or re-create that owner. Across elapsed native cycles only its original evaluation cursor may advance. Four additional independent controls accept the legitimate original baseline while rejecting continued evolution, foreign/modified metadata, deletion and an actual changed adoption profile. These are fixture/reader changes only; the production physiology implementation is unchanged.

## Second actual native diagnosis: original starting equipment

The second dedicated run passed every recorded adoption constituent for both identities, including full native profile equality and the exact existing rank record. After 1,200 actual native ticks, the older actor had positive prospective wear and original condition `0.9999950206430746`; the younger condition remained 1.0. The run then correctly refused a changed intrinsic baseline: the older actor’s `equipmentPowerBonus` was initially 0 and had become 603. The remaining compared intrinsic fields were unchanged. Its complete original failure world remains preserved.

The raw fixture profile had not initialized the original starting loadout. Pinned `HunterEquipmentManager.ensureLoadout` assigns native class-appropriate weapons, quality, tier and bonus, then invokes original power recalculation. Original integrity reconciliation, presence synchronization and market simulation can invoke it; the failed run did not observe which caller assigned this particular loadout, so no specific event source is attributed.

The narrow correction invokes that original initializer before registration and before the measured baseline. A second call must return false and preserve the complete native profile, together with the existing dossier idempotence check. All later equipment/resource/XP equality and original integer-power assertions remain unchanged. The independent reader already derives the counterfactual from the actual saved bonus; three new controls accept a nonzero starting bonus, reject a later bonus change, and reject omitting equipment from the native power baseline. No production source, equipment result, resource balance, or elapsed-clock owner is modified by this correction. That correction still required a fresh run and its original-file reader; the fifth result above supplies them.

## Third actual native diagnosis: original managed-peer protection

The third actual native run completed all three real 1,200-tick intervals, pause/resume, exact original factory reopening, same-tick replay and stale-owner refusal. It then correctly refused the fixture’s one-damage input from the younger managed Hunter to the older managed Hunter: `hurt` returned false, no post-damage event occurred, and HP stayed unchanged. Original `HunterThreatRules` treats another peaceful managed Hunter as a protected peer; `HunterSocietyEvents` cancels that source before damage settlement. This is a native eligibility rule, not physiological immunity.

The correction retains both measured Hunter bodies and introduces one original vanilla Zombie entity as a disclosed controlled hostile source. It receives no HP, attributes, faction, target or damage-result writes. Original `isHostile` and `mayTargetSocietyHunter`, exact entity-registry identity and the registered vanilla type must all pass before the same single `mobAttack(...), 1` input. Original entity files independently bind its UUID, type, positive health, position and absence of Society-peer identity; the report preserves the actual native admission predicates. The source is kept without autonomous AI for this one controlled API input, which does not claim an autonomous attack. Positive uncancelled post-damage evidence, nonlethal actual HP loss, independent original injury handling and every prior identity/clock/resource assertion remain mandatory. Four new reader controls reject missing hostility, another saved entity, copied Society identity and reuse of the peaceful younger Hunter as the damage source. That correction still required the fresh native run and original-file reader; the fifth result above supplies them.

## Fourth actual native diagnosis: success-reporting phase

The fourth actual native process exited successfully and its report completed all nine measured phases. The original hostile input settled positive nonlethal damage (`0.09876543` after native defenses), HP decreased from `2137.7` to `2137.601`, and the separate original injury composed its 0.84 multiplier with retained physiological wear. This was not final acceptance: the original XML contained no testcase, and the strict reader correctly rejected an unexecuted XML report. The failed XML and original world remain preserved.

The final fixture action ran in its one-shot `ServerTickEvent.Post` observer. Original `GameTestInfo.tick` delivers success listeners only when its own `tickInternal` observes the transition to completion; completing beforehand makes its next tick skip an already-done test. The correction schedules `helper.succeed()` with original `helper.runAfterDelay(1, ...)` after the unchanged final save/report. The elapsed observer unregisters and removes itself before invoking that action, so no additional measurement, repeated final phase, or elapsed interval is introduced during the reporting delay. Original test listeners then own cleanup and XML success reporting. No XML is synthesized, no reporter is invoked directly, and every strict native/reader predicate remains unchanged. That correction still required a fresh framework-complete run; the fifth result above supplies it.

## Exact original Float representation

An independent diagnostic read of the fourth run’s nine original saved phases passed chronology, resources, pause/reopen and native-power transitions: original power 972,597 became 972,592 after the first admitted interval and 972,588 after the second. The observation reader separately exposed a representation mismatch: Gson emits a Java `Float` using its round-trippable decimal spelling, while the NBT decoder returns the exact binary32 value as a Python float. Thus JSON `2137.7` and NBT `2137.699951171875` differ as binary64 Python values but both encode to original IEEE32 bits `45059b33`; JSON `2137.601` and NBT `2137.60107421875` both encode to `4505999e`. The post-damage and both injury HP observations share that same latter native value.

Only those original Float HP comparisons now require finite, exact IEEE32-bit equality. The decoded native value must itself be exactly representable as IEEE32; one bit of difference, a missing value, boolean, nonfinite number or overflow still rejects. No epsilon, decimal rounding allowance, native damage threshold, double-valued condition comparison or XML predicate changes. Five controls preserve these distinctions. The original fourth empty XML remains a failed final acceptance even though its saved-phase diagnostic read is useful; the fifth run subsequently completed through the original GameTest reporting phase and passed the entire strict reader.
