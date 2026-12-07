# Frost and Iron Body refinement verification

This package records the completed local refinement gates for code qualification
`6fede8a7a3b60368d599f739a60d00b248c9e9d6` (tree `fe5fb72eea8ecfbeb3b2eac9bb807b0f4b21fddf`). Every execution keeps its original commit.
The final publication adds documentation and archived evidence; it does not turn
earlier runs into tests executed at the publication commit.

## Implemented scope

Four existing casts gain five earned specializations. Frost earns one temporary,
attackable guardian through paid Winter combat, then three breakable ice pillars
through actual guardian assistance. Pillars protect only hostile lines crossing
their native hitboxes and spend actual health. Iron earns a same-aggressor
counter, positioned ally protection, and a bounded secondary Breach. Those
responses derive from the original finite 36-point Rebuke reserve.

Authentic Monarch ownership, earned/effective Master, native payment, original
cooldowns, saved family evidence, targeting and construct budgets remain active.
The catalogue remains **74 preserved families / 343 abilities / 21 Monarch
techniques**. These refinements add no ability IDs or separate XP/resource store.

## Passing gates and exact execution scopes

| Gate | Actual source | Result |
| --- | --- | --- |
| [JVM and compilation](gates/compile/summary.json) | `1c26771c` | **1,116 JVM cases**, zero failures/errors/skips; main, native-test and client-test compilation passed. |
| [Selected native gameplay](gates/native/summary.json) | `3930a211` | **18/18**: 11 refinement cases, four Ice/Strength player/NPC matrices and three existing Monarch cases. |
| [Society absent](gates/absence/summary.json) | `516c33a8` | **9/9**: seven player refinement cases and two player matrices; no NPC-cast claim. |
| [Targeted Python](python/summary.json) | `6fede8a7` | **134/134**: 13 family-probe, 113 client-evidence and eight Monarch-gallery cases. |
| [Focused rendered gallery](gates/gallery/summary.json) | `6fede8a7` | **172 checks, 14 PNGs**, four actual paid player casts and three verified development frames; 749 rendered / 473 world frames. |
| [Final build](gates/build/summary.json) | `6fede8a7` | Build and client compilation passed. `:test` was up to date: its 1,116 reports are byte-identical to Compile49, with **zero additional JVM executions**. |

The [native family receipt](gates/native/selected-family-validation.json) records
five positive player and five NPC casts for each of Ice and Super Strength.
These matrices do not seed advanced certificates and cover only the two selected
families. The absence profile records ten actual player casts. This is not a
fresh full 74-family gate or rerun of the historical 1,049-case core suite.

Python verifies catalogue/evidence contracts, not live Java behavior. The earlier
[133-case run](python-prior/summary.json) remains attached to `0479184f`; it is not
added to the final 134-case total. Three validator/fixture files were subsequently
changed to require exact native forward-input evidence and reject malformed
records. The final 134-case execution verifies that stricter contract.

## Earned progression and controlled fixtures

The first Guardian journey starts with explicit native Monarch/Master
prerequisites and no Frost development certificate. Three genuinely paid Winter
casts across three real encounter windows yield nine accepted outcomes against
three eligible opponents. The original portfolio survives its save codec, and
a later paid manifestation deploys the newly earned guardian.

The Tempered Counter journey starts without its certificate and earns it through
six real paid guard outcomes across genuine encounters. Original cooldowns,
payments and native immunity remain active. These are refinement journeys after
explicit qualification, not new-character awakening/job-quest playthroughs.

Later benefit and rendered scenarios explicitly supply completed certificates.
They exercise actual paid bodies, protection, native damage, bounded Breach,
save behavior and cleanup. They do not establish natural completion of every
later certificate. The successful advanced NPC Breach scenario charges through
confirmed ally protection; it does not prove the earlier failing NPC self-hit
charging route.

The Iron capture uses a controlled hostile with native physics and zero initial
approach speed. After genuine guard/reflection, the connected player uses normal
forward KeyMapping input, releases it, and must regain actual native melee reach.
Both readiness and attack recheck the original five-block/60-tick boundary,
visibility, immunity, attack strength and action-lock conditions. The actual
native attack must deal positive damage, change velocity and emit exactly one
owned production counter burst. No post-guard position, velocity, time, immunity
or resource reset supplies that result. This is automated input, not human
playtesting. The [visual review](visual-review.json) records only the inspected
screenshots' specific readability; full human-visual acceptance remains false.

## Artifact

`huntersgates-0.6.0-alpha.4.jar` — **21,342,679 bytes**.

```text
SHA-256 056ca6c26dffa53a0c1ec0e6bdd15a181e3ce2f48f3a9d91d8eb629dcefeb292
```

The production JAR is a separate development artifact. Its inspection receipt
under `gates/build/` verifies the new production classes/catalogue and excludes
the explicit test fixtures. No runtime worlds or third-party dependency JARs are
stored in this evidence package. No release pin or installed pack was changed.

## Preserved unsuccessful attempts

| Attempt | Actual finding and disposition |
| --- | --- |
| 47 / 59 | Disk-reserve preflights did not start gameplay. |
| 48 | Three catalogue descriptions exceeded the existing 600-character bound and one negative fixture used the wrong temporary-target flag. Text/test inputs were fixed; the limits were retained. |
| 50 | Native startup stopped before discovery on duplicate `fml_loader` module identities. Canonical equivalent dependency paths fixed startup without changing pinned bytes or guards. The precise alias reinsertion remains an inference where the failed log lacks both layer paths. |
| 51–53, Frost | Initial second-cast pacing lacked readiness detail. Later observation proved denial at age 35 and actual payment at age 97. An intermediate 300-tick observer violated the existing 200-tick cap and was corrected. |
| 52–54, Iron | The embedded player lacked normal native maintenance and struck at 0.1 strength for 0.31809974 damage, below the unchanged 0.5 research floor. A floating aggressor also escaped counter range. Grounded fixtures and normal player ticking corrected those observations; a later fixture floor height was corrected. Attempt54's zero self-hit prevention still has an unestablished native cancellation/admission cause. The separate ally-protection route passed. |
| 58 | Iron timed out before payment because NoAI also disabled the travel needed for real ground contact. Frost's camera showed guardian/player overlap. Controlled native physics and a bounded camera-only angle addressed those issues. Static review also removed a circular screenshot wait before the next run. |
| 60 / 61 | With no follow-up movement, genuine recoil exceeded the five-block counter boundary at seven and 17 ticks respectively, before native immunity expired. Both are failed runs despite Gradle exit zero. The later scene uses real forward input and native melee reach; it does not weaken the production boundary. |
| 62 | The client exited 137 during world settings, before any Monarch cast. The result remained running; no Java heap OOME appeared, and the termination cause remains unproven. Its incomplete result and process/GC observations are retained separately. |

Original failed logs, partial captures and source identities remain under
`attempts/`. None of their partial successes are added to passing totals. XML
report presence and fresh execution are recorded separately in
[completed-gates.json](completed-gates.json). Build XML keeps its verified
Compile49 origin when reused. Logs/source maps are losslessly compressed and JUnit files are
packed with verified original byte hashes.

## Source and environment provenance

Production Java/resources, JVM tests and catalogue inputs are unchanged after
Compile49's source. Later corrections affect three native GameTest fixtures,
four client-test files, and the three explicitly recorded Python validator/test
files. The individual transition receipts under `provenance/` give exact Git
blobs, SHA-256 hashes and patches. The incremental Git bundle preserves the local
execution commits, with published `928a78eb` as its prerequisite.

Local invocations used a **2 GiB native/client heap**, 512 MiB Gradle heap, two
reported native processors and one worker. New builds/worlds/receipts used owned
`/tmp` output paths with a 1.5 GiB output reserve and 512 MiB workspace metadata
reserve; build caching was disabled. Byte-verified immutable cache moves and
canonical classpath substitutions have separate receipts. The older helper's
workspace-floor field retains its original meaning and is not substituted for
the routed preflight. These scoped runs do not prove that the historical full
core workload fits a 2 GiB heap.

Later Authorities, larger army development, world wars/succession, measured
Shadow parity, full client/reconnect, audio audition, performance, every optional
combination and installed-pack acceptance remain outside this qualification.
The earlier nine-Monarch checkpoint retains its own evidence and source IDs.
