# Phase 7 — implemented scope and completion gates

**Latest continuation:** [4 December completion follow-up](evidence/phase7-completion-20261204/README.md)
records PR 204's original 9/12 result, exact failed taxi/ferry/payment evidence,
bounded follow-up fixes and the additional inherited Windows/restart gates.
Current source and authorization are recorded in
[the continuation](../WORK_CONTINUATION.md). The current review is
[PR 204](https://github.com/anjo7778/Hunters-and-Gates/pull/204).
Acceptance remains open; the
historical checkpoints below retain their original source and runtime boundaries.

Recorded checkpoint: 2026-12-03. The required [PR 182 checks](https://github.com/anjo7778/Hunters-and-Gates/pull/182/checks) and their exact-source artifacts are the authority for final combined acceptance. The table below records passed gates, failed candidates and narrower follow-up results on their named sources and runtime profiles. A result does not certify later changes or another profile; every required gate must pass on the final combined revision. This page records no release or pack activation.

The [roadmap](ROADMAP.md#7-smartphones-communications-and-modern-services--implemented-acceptance-tracked-in-pr-182) remains the requirements authority. [PHASE7_SMARTPHONE.md](PHASE7_SMARTPHONE.md) preserves the development history; its older statements about missing features and pending tests describe those earlier checkpoints.

## Recorded acceptance checkpoint — 2026-12-03

Implementation is complete within the Phase 7 scope documented below. This
dated checkpoint records incomplete combined acceptance on the following
sources; the current exact-source PR checks determine acceptance of later
revisions. The [completed canonical run, 47101146169](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47101146169),
checked PR head `ebfe3a72c3ae1c6ea1d69ee0f4fc52e6b3f4e51d` through actual merge
`159160a3edd2928cfd28da425a2a2082cf5001e0`, tree
`f610952e87e2af6e55ecf41988c20bccd7c112f1`. **Nine of eleven required jobs passed.**
The original failures remain part of this candidate's record:

- [Normal rendered journeys](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47101146169/job/144234939876)
  failed during NeoForge early-display initialization with a
  `FileSystemNotFoundException`, before the journey fixture produced a result.
  Its original artifact contains the startup crash and log, with no journey
  result or flight observations.
- [Full-modern native acceptance](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47101146169/job/144234939917)
  failed during the Lost Cities isolation batch with
  `Modern generation has no initialized failure boundary`. Source review found
  fixture-wide partial activation visible to generation workers. The failed job
  produced no final native XML and did not reach its Society-absence stage.

The other nine required jobs passed, including the
[canonical coastal ferry](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47101146169/job/144234939948):
both paid native legs, the original 24-second native-clock pause, and same-world
reopen passed the unchanged strict verifier. The separate
[compatibility run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47101146185)
validated the currently locked `0.5.0-alpha.5` pack; it does not certify the
unpublished candidate JAR or activate a new pack.

A subsequent test-only correction scopes the affected fixtures' activation and
road-hook inputs to their owning server-thread calls. It preserves the original
assertions, production failure boundary, native clocks and acceptance budgets.
A fresh, unfiltered full-modern native run of author commit
`2caf12a744ab891aab7a2576066dbac01281c2d9` passed **746/746 cases**, with zero
failures, errors or skips, in a 7m 18s Gradle run. Root integration commit
`f8d1d494def48c84264753647eaec6bbb4bd78f6` has the identical tree
`341282e043c5b89c8b7d851ba66d012cd2a64a37`. This local result does not replace
a later combined revision's complete canonical matrix. The linked PR checks
and their actual checkout identities remain the acceptance authority.

## Current feature scope

| Area | Implemented source |
|---|---|
| Phone and communications | Owner-bound smartphone; public news, rankings and reported gate alerts; owner-scoped service/guild notices and disclosed contacts; bounded structured messages, conditional in-person appointments and guild interviews; saved notification categories. These communications do not grant guild membership or disclose the private System, hidden powers or potential. |
| Native transactions | Existing wallet/proceeds collection, reserved savings principal, funded transfers to eligible registered accounts, and actual finite merchant stock. Market supports auctions, player/NPC fixed-price originals, claims, search/category/native-rarity filters and bounded enchantment previews. Authenticated one-use quotes bind the displayed native terms and are revalidated before settlement. |
| Property, transport and safety | Native property purchase/rent, named guests and keycard replacement; registered tickets and multi-leg travel, charter/aircraft management, dealership/garage/rental operations, authorized vehicle tracking/locking and paid recovery. Emergency observations, local medical attendance, ambulance pickup/treatment and Hunter SOS delegate to existing physical services and incident owners. Their readiness, proximity, staffing, route, access and payment conditions remain in force. |
| Devices | Original smartphone, smartwatch, Hunter license, passport, bank card, vehicle key/controller, Hunter scanner and gate detector presentation. The watch has an opt-in personal HUD; credentials revalidate persistent native rights; local instruments retain public-disclosure and loaded-world limits. Existing property keycards remain native items. Security controls reuse generated physical facility terminals: property guest permissions and garage vehicle locks/keys. |
| Ordinary workshop supply | Blacksmiths buy original sticks, oak logs or planks through funded commerce. Exact registered oak-plank/stick recipes convert owned stock before ordinary equipment production. Recipe preflight, component/count checks, capacity and separate custody owners prevent speculative purchasing or consumption of in-transit, equipped or reserved stock. Existing finite funded municipal supply remains an economic delivery abstraction. |
| Physical work | An eligible native blacksmith can walk to an adjacent actual workstation and perform timed strikes with a cosmetic mallet attached to the rendered native hand. Separate finite timber commissions let an existing material collector acquire/reuse a genuine paid axe, walk, chop original oak blocks and offer their native loot through the same marketplace. Presentation creates no equipment, materials or payment. |

## Authority and operating limits

Phase 3/native Society owns identities, disclosure, wallets and commerce. Phase 4 owns countries, property, ready infrastructure, transport, vehicles and emergency services. Phase 6 owns equipment appraisal/progression, dungeon materials, refining and physical workshop custody. The phone and work presentation use those authorities; neither creates a parallel ownership ledger, equipment catalogue or currency. Existing private System, Hunter Tablet, combat, travel and workstation activity exclusions remain authoritative.

Hunter Society remains optional for the supported addon absence profile. Society-dependent transactions and work are unavailable when their owner is absent or unreadable; independent services retain their existing availability rules. Pack/dependency locks remain the runtime authority. The separate Lightman's Currency candidate supplies read-only holdings only: native gold still funds these services, with no exchange, LC spending or automatic dependency promotion.

Timber is explicitly commissioned by the existing world-owner authority:

```text
/huntertimber commission <collector entity or UUID> <root x> <root y> <root z>
/huntertimber cancel <job UUID>
```

See [Native timber commissioning](PHASE7_TIMBER_COMMISSIONING.md) for exact authority, distance, tool, protection and capacity rules. Each grant covers two to four inspected original oak logs, with one active grant per collector and 4,096 retained jobs. There is no automatic forest discovery, regrowth or unloaded-region harvesting. Native navigation and elapsed ticks govern work. Completed wood remains with its real owner after cancellation.

Timber's world blocks and Society save remain separate persistence owners. A destructive callback can force conservative output loss or skipped tool wear; retired source cells cannot replay. The native save-envelope tests do not establish process-kill/restart atomicity. Likewise, the forge images establish the native humanoid hand attachment; they do not establish a rendered Epic Fight joint attachment or autonomous production in those images.

## Retained evidence and exact boundaries

| Evidence | Tested source and result | Boundary |
|---|---|---|
| [Original coastal gameplay reproduced successfully](evidence/phase7-coastal-gameplay-39470a45/README.md) | Diagnostic source `39470a45e54ddbc775f0dee30365ed2bf05c5043`, with all 3,117 original files identical to `e7145eadc`: both paid ferry legs, native clock-pause continuity and same-world reopen passed the original strict verifier. Endpoint exploration was observed at 201.625 seconds within the original 240-second limit. | The diagnostic job failed afterward while exporting JFR; no recordings survived and no CPU attribution or production performance fix is claimed. The existing noncombat customer guard recorded zero cancelled damage events and was removed before save/reopen. This diagnostic does not certify later combined sources; their results are recorded separately above. |
| [Combined local build and optional-Society absence](evidence/phase7-runtime-boundaries/combined-preflight-778e430da.json) | `778e430daf3029be5524b34523d84ed6aade6d93`: complete build, 648 unit tests and actual fresh-world 398/398 ordinary Society-absent native cases passed. This source includes both the forge movement owner and ordinary-input platform waiting correction. | City and transport runtimes were disabled. Original reports and compressed logs are retained; this preflight does not replace the final canonical matrix or rendered boarding. |
| [Native forge movement ownership](evidence/phase7-forge-idle-preemption/README.md) | `735bcf6ccce34ac303f797bd1af84891a673b2a4`: city prefix/control 9/9, ordinary 3/3 and full-modern 3/3 passed. The original smith reached its actual timed impact, released movement back to native wandering, and yielded to the original Society tactical combat goal and its distinct live route. | These are focused native cases with original 240/200/160-tick test/walk/approach limits. The receipt retains the observed idle preemption and the failed initial combat-control assumption. Complete profiles and rendered acceptance remain separate. |
| [Canonical combined candidate — failed](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47063435945) | Merge source `e7145eadc212f66037f95d459cfdb7bb1977ca48`: 7/11 required jobs passed. [Rendered client](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47063435945/job/144104326565) passed 2,922 checks with 336 captures; [modern native](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47063435945/job/144104326605) passed 744/744 full-modern and 473/473 modern-without-Society cases. Independent city orders (seeds 3/23), city-disabled control and independent modern orders (seeds 24/29) passed. | Four jobs failed: [build-and-test](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47063435945/job/144104326245), [rendered-cities, at its native prerequisite](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47063435945/job/144104326678), [rendered journeys](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47063435945/job/144104326618), and [rendered coastal ferry](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47063435945/job/144104326679). The candidate remains failed; its successful client, modern-native and order jobs do not establish the failed jobs' physical travel or save/rejoin requirements. |
| [Ordinary native follow-up](evidence/phase7-runtime-boundaries/ordinary-native-e0dde0cef.json) and [ordinary Society-absence follow-up](evidence/phase7-runtime-boundaries/ordinary-without-society-79e2c76.json) | Fresh ordinary-world full-pack native suite: `e0dde0cef3c0c8ec52517dd2258ac2a0888d1a1d`, 655/655 passed. Fresh ordinary-world full-pack suite without Society: `79e2c76c5190018095b67c4af73cfee2d119d2cd`, 398/398 passed. Both original receipts retain exact source/tree and native XML hashes. | City and transport runtimes were disabled in both runs. These are distinct local source/profile proofs after the canonical candidate, not a rerun of its entire workflow or proof for later combined changes. |
| [Rail waiting-controller diagnosis and narrow proof](evidence/phase7-native-rail-wait-e7145/README.md) | Original `e7145eadc` evidence records zero-input platform drift before international train boarding. Integrated controller source `e1de02fef927189b678a3ba7862227c522a59d92` passed full-modern client compilation and five focused decision tests; the receipt binds its source hashes and preserves the original failure. | The controller requests ordinary key movement toward the existing waiting point only across loaded platform footing. This does not prove successful physical boarding or recover a fall. Native doors, server admission, physics and the accepted 45/48/60-minute fixture/process/job limits remain unchanged; canonical rendered journey acceptance is still required. |
| [Earlier combined run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46984715768) | Merge checkout `a81e22de1b4db538dca25f83abb29150a4ee41aa`: 10/11 required jobs; 596 full-modern and 386 modern-without-Society native cases passed. | Rendered international rail journey failed. This is not the final combined revision. |
| [Phone preview diagnostic](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47000265914) | `7fbcc7a`: 2,592 client checks, 332 captures, focused market and original-item codec/purchase/reload checks. | Earlier phone source; later physical work and compatibility changes are outside this receipt. |
| [Paid wood](evidence/phase7-completion/native-paid-wood.json) and [Python regressions](evidence/phase7-completion/python-tests.json) | `51e9cffa35e8c1729de66069b7cb1abdb156e934`: two native supply/production cases, one custody unit case and 465 Python tests passed. | Controlled native decisions and actual recipes/currency/items; not natural multi-day play. |
| [Inherited regressions](evidence/phase7-completion/native-inherited-regressions.json) | `d4444b3037d82079fdb0db5098f0ff1fad638426`: four previously failing native cases passed. | Focused cases only. |
| [Native-hand forge receipt](evidence/phase7-completion/native-hand-forge-2907012.json) | `2907012e064fd0b13dbf439083cf30b0520a2be0`: one elapsed native walking case and 54 rendered checks passed; three forge frames inspected. | Walking uses ordinary AI in its separate fixture. Rendered frames use a controlled actor and demonstrate `native_humanoid/right_arm`; they are not the full client gate. |
| [Finite timber receipt](evidence/phase7-native-timber/manifest.json) | `4ce99d09cd5a7070263194d7324d971604bf0060`: one native case and three unit cases passed with full pack, city and transport enabled. The manifest hashes the tested files. | Actual axe payment, walking, extraction, wear, resale and callback controls; save-envelope round trip, without a process restart or rendered forestry-client claim. |

The [recorded native entry failure](evidence/phase7-completion/native-entry-race.json) belongs to source `c1c46011c8377f97e46b1fd50a4649939128f93d`, before the compatibility correction. `bed2ae44d` preserves only an already-prepared, exact native dungeon binding during its original queued entry window. It changes neither the native admission predicate nor its queue delay. Its focused boundary regression does not replace actual original gate entry, generation, extraction and return in the canonical client gate.

## Completion and promotion

Require the latest combined revision's canonical build/unit/full native suite, optional-Society absence, complete rendered client, city generation/order checks, modern native and rendered journeys, compatibility, and existing save/rejoin assertions. The original international train and coastal journey checks, native gate-entry checks, ownership/conservation assertions and accepted timing budgets remain required. Compilation, a focused diagnostic or an older green run cannot stand in for any of them.

Consult the current [PR 204 checks](https://github.com/anjo7778/Hunters-and-Gates/pull/204/checks), [continuation](../WORK_CONTINUATION.md) and their exact-source artifacts for results newer than the historical checkpoints above. Successful development acceptance does not publish or activate the pack; promotion remains governed by [RELEASING.md](RELEASING.md).
