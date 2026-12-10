# Local Monarch NPC scheduling and summon alliances — December 8, 2026

Implemented source: `429321441ee87f61b0452b11e65a8e87c17067cb`. **116 JVM cases and 16 selected native controls pass. The required Plague two-objective prefix still fails. No Partial or Complete Authority was earned.**

## Behavior

The current paid objective of a validated, active original NPC trial can compete in the native offensive slot when its actual native/global/ability gates permit. The additional custom/native yield delay applies to unrelated custom casts. A failed preferred cast returns control to the native decision path.

The existing capacity reserve now also covers native offensive skills. The mixin calls the donor's own `finalFatigueCost` after the failed custom offer, preserving its rank, level and injury adjustments. The next accessible paid ability's actual custom cost remains reserved. Native support, healing, guard, taunt, buff, stealth and escape behavior remains intact. Empty, inactive, player and passive-goal plans create no reserve. Costs, cooldowns, movement expenditure, targets, deadlines and proof floors remain unchanged.

Native Hunter hostility now extends an authenticated summon owner's alliance to its loaded live summons. The guard resolves the original loaded owner, checks native alliance, and requires the exact body in the valid live runtime ownership view. Copied tags do not qualify. The donor's target selection and native skill damage use this same hostility predicate. Enemy Hunters retain hostility and can damage the summon. This guard does not cancel general incoming damage.

The native control uses a real paid Brood, two genuine managed Hunters, native group membership and the donor's transformed private damage method. It verifies allied protection, enemy damage and a forged-tag hostile control. This is a controlled boundary test, not autonomous trial earning.

## Source-specific executions

| Local execution | Source | JVM | Native addon report |
| --- | --- | --- | --- |
| [baseline-local](baseline-local/summary.json.gz) | `8d9a0db5` | 114 passed | 1 case(s), 1 failure(s) |
| [candidate-local](candidate-local/summary.json.gz) | `0ff80c5d` | 114 passed | 1 case(s), 1 failure(s) |
| [candidate-controls](candidate-controls/summary.json) | `0ff80c5d` | Not run | 1 case(s), 0 failure(s) |
| [candidate-controls-explicit](candidate-controls-explicit/summary.json) | `29f4893a` | Not run | 15 case(s), 0 failure(s) |
| [diagnostic-local](diagnostic-local/summary.json.gz) | `29f4893a` | Not run | 1 case(s), 1 failure(s) |
| [native-reserve-local](native-reserve-local/summary.json.gz) | `b8deb364` | 116 passed | 1 case(s), 1 failure(s) |
| [native-reserve-repeat](native-reserve-repeat/summary.json.gz) | `b8deb364` | Not run | 1 case(s), 1 failure(s) |
| [friendly-summon-local](friendly-summon-local/summary.json.gz) | `42932144` | 116 passed | 1 case(s), 1 failure(s) |
| [final-controls](final-controls/summary.json) | `42932144` | Not run | 16 case(s), 0 failure(s) |

Every prefix ran in its preparation task's new disposable world. Ordinary controls used the separate disposable development test world and a newly written report. The first `candidate-controls` filter selected only the crowded-hostile query; the explicit follow-up selected the intended 15 cases. No JVM results are attributed to invocations that did not run `test`. Unqualified earlier generic runs additionally ran the Wukong provider's five cases; those are incidental and excluded from the addon case counts.

## Retained native observations

- Baseline `8d9a0db5`: Domain paid 21 at 189; the first colony was recorded at 200. At 216, Slash Fury spent the capacity Brood needed. No Brood followed.
- Yield candidate `0ff80c5d`: Domain paid at 501 and established its colony at 520. Brood paid the full 21 at 528, the actual ready tick, before the old extra yield threshold of 555. Two bodies joined and were removed before a summon-path hit. This establishes the observed scheduling improvement inside a failed required test.
- Trace-only `29f4893a`: a different original encounter never paid for Domain and exhausted its 512-record diagnostic budget. The later trace limits planner snapshots to 320, retaining the existing overall 512 ceiling for death/removal and final events. This earlier failure is retained without attributing later behavior to it.
- Reservation source `b8deb364`, first execution: Domain paid at 152 and 1989, but no qualifying colony was recorded. Its observed damage targets did not satisfy original tracked-hostile membership. The trace does not establish whether those bodies were never tracked or lost tracking. The attempt expired at 2529.
- Same reservation source, fresh repeat: Domain paid 21 at 125; colony recorded at 140; Brood paid 21 at 152. Both 16-health spiders died at 152 from native `sololeveling:hunter` actor `bc32428b-ec0b-414a-be03-6d35f589d692`. The bounded removal stacks pass through `HunterCombatAIManager.dealDamage` and normal defeated-summon cleanup. The attacker's saved alliance was not retained, so this observation alone does not prove it was an ally. The subsequent authenticated-alliance control establishes the new guard's exact scope.
- Final production source `42932144`: Manifestation paid at 148; Domain at 175 and 537. The first qualifying colony was recorded at 540. Fatigue was 95 after the second Domain payment, leaving only five capacity for a 21-cost Brood. No Brood was paid in this final prefix; the attempt expired at 757. No assertion, payment, journal or deadline was bypassed.

The fresh worlds use distinct original actors and encounters. These observations are not a paired causal comparison or a reliability rate. The final friendly-fire guard is proven by its controlled native case; it has not yet been observed carrying a new Brood through this full prefix.

## Remaining work

The next native gate is reliable colony-to-Brood combat under the existing shared resource budget. A late paid colony can leave too little fatigue for its follow-up, even when unrelated offense preserves a one-action reserve. Emergency/support spending, movement and native target/encounter eligibility still matter. Two-action lookahead, actual Brood survival, target focus and its single-hit proof floor require further native evidence. Do not infer a need to weaken original raid provenance, grant free casts or adjust deadlines from these failures.

Full Partial/Complete earning, player Authority, Complete spread, autonomous earning across nine identities, Void revalidation, rendering and balance remain open. The fixture retains supplied earlier mastery/fragment prerequisites and controlled timing, survival and routes. The earlier Void result remains tied to its original failed source.

## Evidence boundaries

`retention.json` records stored and original byte sizes and SHA-256 values. Gzip files preserve original bytes. Original Gradle logs, XML, native source/class manifests, fresh-world markers, saved Authority journals and actual launches are retained alongside derived summaries. No complete world or runtime JAR is included. Runtime hashes and the actual local Java version are in `runtime.json`.

The tooling folder contains the final local helper revisions. Earlier launches used earlier helper revisions; their actual command, source identity, initial tracked-source diff and original outputs remain in each run directory. Work tooling was outside compiled source inputs. These Windows local results use the pinned baseline profile `pack-no-cities-no-transport-society-no-food-mods-no-currency-mod-preserve-baseline-no-tacz`; they establish neither installed-pack nor GitHub Actions acceptance.

Keep draft PR #318 unmerged. No release, installed-pack activation or user-save change is authorized by this checkpoint.
