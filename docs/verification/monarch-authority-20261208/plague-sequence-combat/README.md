# Plague paid sequence and native combat — December 8, 2026

Final executed source: `1291b500e8fd5e8cbdcb30f89164d40681f0d638`. **117 JVM cases and 17 selected native controls pass. One fresh two-objective prefix execution passed an independent journal/provenance audit; other fresh executions failed. The latest prefix fails. No Partial or Complete Authority was earned.**

## Implemented behavior

The NPC trial plan reserves the actual adjusted fatigue costs of the current paid ability and its immediate independently paid follow-up when the next objective has a short window (at most 240 ticks). It does not skip passive or incoming objectives, reserve unavailable actions, or wait for an impossible combination larger than the native pool. Native offensive skills use the donor's exact adjusted cost. Native support, taunt, healing, defense, buff, stealth, escape and movement still operate normally and can consume capacity.

The first Domain seed prefers a genuine original tracked enemy from the NPC's valid ongoing combat. A field retains that initial target through its delayed first pulse, revalidates it, and falls back when invalid. Infection eligibility is filtered before the nearest-eight cutoff; the radius remains 7. NPC Brood retains its cast target while respecting the existing loaded-body, hostility, line-of-sight, actor range, summon range and bounded eight-candidate checks. This creates target preference, not an automatic hit or outcome.

The dungeon's purity sweeper previously discarded healthy paid cave spiders as vanilla intruders. A narrow optional mixin exempts only an exact loaded body authenticated through a valid owner's live runtime summon lease. Copied tags still fail the real donor predicate. Expiry, owner/source invalidation, restart cleanup, normal damage and defeated-summon removal remain active. No original raid provenance tags are assigned to summons.

Brood's authored base damage changes **2.5 → 12** and health **16 → 64** (the existing shared runtime cap). These are ordinary player and NPC balance changes, not trial-only bonuses. Two bodies, high native cost, 220-tick lifetime and 380-tick cooldown remain unchanged. Armour/resistance and actual single-hit proof requirements remain active. Earlier native armour reduced a raw 6.4 hit to approximately 0.57, below the original minimum of 1. Legitimate enemies and ground hazards can still kill the strengthened bodies.

The controlled prefix now tries at most eight nearest eligible original hostiles with supported, collision-validated participant and NPC routes before its first colony. Failed searches retry after 20 ticks. Once the first outcome exists, the exact original target is retained and cannot be substituted. This changes only the diagnostic fixture, not production navigation or trial proof. It still supplies earlier mastery/fragment prerequisites, survival assistance and bounded local positioning; it does not prove autonomous discovery or earning.

## Source-specific executions

| Execution | Source | JVM | Native addon result |
| --- | --- | --- | --- |
| [sequence-reserve-1](sequence-reserve-1/summary.json.gz) | `af1d3fab` | 117 passed | 1 case, 1 failure |
| [sequence-focus-1](sequence-focus-1/summary.json.gz) | `ddf3605d` | 117 passed | 1 case, 1 failure |
| [plague-controls-2](plague-controls-2/summary.json) | `097eb0c9` | Not run | Not executed: generated-catalogue preflight failed |
| [plague-controls-3](plague-controls-3/summary.json) | `b3c68b87` | Not run | 17 cases, 2 failures |
| [sequence-tuned-1](sequence-tuned-1/summary.json.gz) | `b3c68b87` | 117 passed | 1 case, 1 failure |
| [plague-controls-4](plague-controls-4/summary.json) | `5301dfff` | Not run | 17 cases, 0 failures |
| [sequence-final-1](sequence-final-1/summary.json.gz) | `5301dfff` | 117 passed | 1 case, 1 failure |
| [sequence-purity-1](sequence-purity-1/summary.json.gz) | `62c31d88` | 117 passed | 1 case, 1 failure |
| [sequence-durable-1](sequence-durable-1/summary.json.gz) | `98bedadb` | 117 passed | 1 case, 0 failures |
| [plague-controls-final](plague-controls-final/summary.json) | `98bedadb` | Not run | 17 cases, 0 failures |
| [sequence-durable-repeat](sequence-durable-repeat/summary.json.gz) | `98bedadb` | Not run | 1 case, 1 failure |
| [sequence-reachable-1](sequence-reachable-1/summary.json.gz) | `26ad2418` | 117 passed | 1 case, 1 failure |
| [sequence-reachable-repeat](sequence-reachable-repeat/summary.json.gz) | `26ad2418` | Not run | 1 case, 1 failure |
| [sequence-catalogue-final](sequence-catalogue-final/summary.json.gz) | `1291b500` | 117 passed | 1 case, 1 failure |
| [plague-controls-release](plague-controls-release/summary.json) | `1291b500` | Not run | 17 cases, 0 failures |

Each prefix uses a newly prepared disposable world, with a unique fresh-world marker and original actor/encounter. Ordinary controls use their separate development test world and a newly written report. Results from different worlds are source-specific observations, not paired comparisons or a reliability rate. No JVM result is attributed to an invocation that omitted `test`. The failed generated-catalogue preflight has no native result attributed to it.

## Independently audited positive evidence

- `sequence-durable-1` at `98bedadbafcd61def03b961d9fbd1d8d23f5c67f`: Domain paid 21 at 133, colony at 180; Brood independently paid 21 at 210, hit at 280. The paired health-plus-absorption loss was **1.7558594**, above the unchanged one-hit minimum of 1. Both outcomes use original tracked enemy `52dabf6c-0b80-46e6-8b07-b28a1338ec57` and distinct paid cast IDs. Audit: `3169` source files and `3612` compiled files matched the retained manifest.

The audit independently checks the fresh marker, launch, receipt, single passing XML case, source and compiled hashes, original body/instance, saved journal, matching positive unborrowed native payments, distinct cast IDs, ordered outcomes on one original enemy within 200 ticks, and actual paired damage from the paid summon source. It also checks that no terminal or qualifying fact, Partial progress ID or Complete progress ID was created. The fixture abandons the attempt during cleanup after a successful prefix. That is expected and is not an Authority award. Source manifests were checked while matching compiled outputs remained present; the retained original manifests and audit results preserve those observations.

## Retained failures and remaining work

- The first reserve candidate did not establish a qualifying colony. Target eligibility, delayed seed intent and incidental targets were separate problems from fatigue.
- `sequence-focus-1` observed an approximately 0.569-damage Brood hit and healthy-body removal by the dungeon purity sweep. `sequence-final-1` exposed the same sweep after the target-intent correction. Complete removal stacks are retained.
- The first 17-control run failed both a test's assumption that every native loadout contains STRIKE and the intended seed regression. The fixture now selects an actual available offensive skill; the production field retains initial seed intent. Later 17-control runs pass.
- `sequence-purity-1` retained the authentic summons through the sweep, then both 16-health bodies were killed by a genuine Last Experiment before their next attack. This is normal enemy damage, not evidence of an allied-Hunter targeting failure.
- `sequence-durable-repeat` at the same production source as the audited pass never paid Domain: the early controlled approach lacked a supported route to its nearest chosen enemy, while native spending and movement consumed capacity. Native Provoking Quake remained eligible under the deliberately preserved taunt priority.
- `sequence-reachable-1` paid Domain at 134, established the colony at 140 and paid Brood at 161, then both 64-health spiders died by tick 170 to a genuine Last Experiment's ground hazard. The repeat exhausted capacity before Domain. Bounded route selection does not remove combat counters or guarantee acquisition.
- Final `sequence-catalogue-final` paid Domain at 177 (colony 180) and Brood at 204. One body was admitted; the original colony target, a First Draft, killed it at 208 before its first attack pulse. The latest prefix remains a genuine failure with no second outcome.

The trace's old `nominal_brood_damage` field used a hardcoded 2.5 base through `26ad241`; it is not the actual applied hit and must not be used to infer tuned damage. Actual incoming/post-damage events and paired health/absorption snapshots remain authoritative. Final source `1291b500` reads both nominal values from the executed catalogue.

The remaining gate is consistent acquisition under legitimate native support/movement pressure, geometry and enemy counterplay. The complete original boss defeat and terminal award are not exercised: this probe intentionally stops after the two combat objectives. Full Partial/Complete trials, player Authority, Complete spread, all-nine autonomous earning, Void revalidation, rendered evidence and broader balance remain open. No proof floor, objective window, raid provenance requirement, free resource grant or direct selected-ability call was introduced.

## Retention and scope

`retention.json` records original and stored byte sizes and SHA-256 values. Logs, journals, binary results and large JSON files are losslessly gzipped. The original launches, logs, XML, source/class manifests, world markers and saved journals are retained alongside clearly derived summaries and independent audit results. No whole world or runtime JAR is copied. `runtime.json` identifies the exact 25 pinned local runtime archives and Java version. The tooling folder is the final local helper revision; individual launches preserve actual historical commands, source identities and tracked-source diffs. Work scripts were outside the compiled inputs.

These Windows local results use the pinned baseline profile `pack-no-cities-no-transport-society-no-food-mods-no-currency-mod-preserve-baseline-no-tacz`; they do not establish full installed-pack or GitHub Actions acceptance. Keep draft PR #318 unmerged. No release, installed-pack activation or user-save change was performed.
