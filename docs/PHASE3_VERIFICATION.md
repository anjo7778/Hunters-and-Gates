# Phase 3 verification — expanded Hunter society

Expanded **Phase 3.1–3.15 is complete in 0.5.0-alpha.1** within the acceptance boundaries below. The [acceptance matrix](PHASE3_ACCEPTANCE.md) remains the regression contract; the [society guide](SOCIETY_GUIDE.md) explains the controls. The current main branch’s [manifest](../manifest.json) and [lock](../pack.lock.json) select this release for managed installation.

## Release and evidence identity

| Record | Verified identity |
| --- | --- |
| Release source commit | `9f6438f03cecf3b840c045e798e0ac918b2d03f9` |
| Reviewed source head | `8c74f990d09b60772dbbe6719d15ef04f3759cc7` |
| Tested PR integration commit | `a2a3eea6b2018d2c4a1d3f81efe30e20083ad3b4` |
| Matching source tree | `4b520d4ae2ef166fedc0d438d75821f16cb84223` |
| Source/native/rendered CI | [Exact-source run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46647121540) |
| Release build and packaging | [Release workflow](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46648400992) |
| Immutable release | [huntersgates-v0.5.0-alpha.1](https://github.com/anjo7778/Hunters-and-Gates/releases/tag/huntersgates-v0.5.0-alpha.1) |
| Published addon | `huntersgates-0.5.0-alpha.1.jar` |
| Exact artifact size / SHA-256 | `1893961` / `41a12668bcfef7f5d4945c4d1dc99c33443b53d499a097ccf12d4d808f64b90c` |
| Active-pack compatibility | [Activation branch compatibility checks](https://github.com/anjo7778/Hunters-and-Gates/actions/workflows/compatibility.yml?query=branch%3Achore%2Factivate-phase3-0.5.0-alpha.1) |

Publication, repository activation and local installation are separate steps. Studio installs the current pin after **Get latest build** synchronizes it. This record does not claim an unobserved installation on a particular computer.

## Completed behavior

| Subphase | Delivered behavior |
| --- | --- |
| 3.1 Identity | Stable native UUID biographies, original traits and ambitions, and bounded memories of actual events. |
| 3.2 Careers and licenses | Combat/noncombat careers, native staff protection, voluntary awakened-player registration, reassessment and actual solo/party gate authorization. |
| 3.3 Academies | Compatible instructors and mentors, residence eligibility, real tuition and one earned native training session per day. |
| 3.4 Routines and generations | Work, retirement, funded dependent care and grown dependents filling existing native replacement vacancies. |
| 3.5 Relationships and families | Reciprocal adult partnerships, friendship/rivalry, shared-event memories, adoptive households, guardianship and bereavement. |
| 3.6 Associations and law | Nine departments, national policies, international recognition, investigations and evidence-supported warrants. |
| 3.7 Guilds | Native operations plus stable succession/votes, treasury-funded regional offices and actual native recruitment offers. |
| 3.8 Public knowledge | Public titles and recorded standings, anonymous news and paid public-record intelligence; hidden potential and the unique System remain private. |
| 3.9 Crime | Optional real wallet/item transactions, bounded groups and secret research, investigation escrow, witnessed corruption and supported existing-guild sanctions. |
| 3.10 Teams and rescue | Native party decisions and emergency response, career/rivalry/escort eligibility and legal checks before entry costs. |
| 3.11 Economy | Exact-component escrow, actual NPC bids, native crafting/repair/enchantment/brewing commissions, refunds and finite funded sponsorships. |
| 3.12 Services and events | Actual-event news, case-prioritizing councils, local escorts, managers paid for observed work, funded death insurance, memorials and future-raid challenges. |
| 3.13 Persistence | Native-cycle work, bounded resumable queues, capacity reporting, replay protection and unreadable-record preservation/quarantine. |
| 3.14 Countries | Stable country/government/Association records, national policy and public registered rankings. |
| 3.15 International society | Retained nationality, lawful migration, emergency cooperation, license recognition, residence-aware tuition and regional recruitment. |

Hunter Society remains authoritative for native identities, population, guilds, teams, equipment, wallets, training, XP, injuries and daily activity. Additional life, civic and commerce records persist inside its save. No competing population or duplicate personal balance is introduced; earned native progression is applied once. Crime intensity defaults to zero, and voluntary raid challenges default to disabled. The parallel 74-family power implementation is retained; further accepted Phase 2.5 depth remains separate.

## Verification gates

| Gate | Passing evidence |
| --- | --- |
| Java unit tests | 137 |
| Full native Minecraft GameTests | 346 |
| Hunter Society absent | 222 |
| Expanded society, included in native total | 49: services 3, portal 4, life 7, lineage 2, civic 11, commerce 14, guild 5, wire 3 |
| Common protocol without Hunter Society | All 3 wire cases also pass |
| Python/release/evidence tests | 82 |
| Actual singleplayer rendered client | 2,157 recorded checks and 275 screenshot records |

Required cases pass without failures, errors or skips. The collector derives society test names from the eight current source classes. Packaging independently rechecks actual XML and rejects missing, duplicate, skipped, failed or errored required cases and inconsistent summaries. Rendered evidence covers all eight society pages, authenticated actions, screenshot hashes and a real world reconnect. The insurance description wraps within the supported panel size.

### Actual transaction and save/rejoin

The test fixture supplies one marked damaged sword and 10,000 native gold. Registration, escrow, insurance and claims then use authenticated UI packets. Insurance review leaves the wallet unchanged; accepting one seven-day policy charges exactly **350 gold**, changing the native wallet from **10,000 to 9,650**. A stale owner edit is rejected. Policy revision **2** survives closing and reopening the world. Cancelling and claiming the saved auction returns **exactly one original item**. The report preserves actual auction/contract identities and records the save/rejoin, claim and revision checks.

## Measured workload

Benchmark source: `a2a3eea6b2018d2c4a1d3f81efe30e20083ad3b4`. After a bounded preparation step verifies that the arena has loaded and its entities are query-visible, the fixture runs **48 loaded native Hunters, up to 24 replenished hostiles and 1,024 offscreen native profiles**, with 120 warm-up ticks and 1,200 measured active ticks.

| Measurement | Observed result |
| --- | --- |
| Active server tick median | 8.744 ms |
| Active server tick p95 | 21.273 ms |
| Active server tick maximum | 105.937 ms |
| Separate native whole-day simulation | 173.743 ms |

The upstream whole-day simulation remains unbudgeted. These measurements do not imply every tick fits 50 ms. The fixture checks stable loaded identities, actual guards/casts, duplicate presences, forced chunks, resources and offscreen outcomes. Enrollment is bounded at 32 profiles per tick and country registration at 16.

## Acceptance boundaries

The full development/native/rendered fixture has **nine pack mods**, including WoM 2.0.178. The active managed pack has **eight**, excluding WoM. Its separate compatibility run above uses the exact published addon and current lock.

Countries, academies and offices are functional organizations and services. Physical cities/buildings, roads, rail, vehicles and infrastructure remain **Phase 4**. Family continuity is adoptive and bounded: it neither invents biological parentage nor copies parent combat stats or creates an independent combat population. Escorts operate locally in loaded areas.

Normal save/rejoin is verified; separate vanilla player, guild and country files are not one cross-file crash transaction. Corrupt/future records are preserved and affected services stop. The automated workload and rendered checks establish neither a months-long soak nor universal FPS, physical combat feel, controller/input comfort or subjective visual polish.
