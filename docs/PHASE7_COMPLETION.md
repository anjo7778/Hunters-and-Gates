# Phase 7 — implemented scope and completion gates

Recorded checkpoint: 2026-12-03. The [completion candidate checks](https://github.com/anjo7778/Hunters-and-Gates/actions?query=branch%3Acheckpoint%2Fphase7-completion-20261203) are the authority for acceptance of the latest combined source. At this checkpoint, the final combined build, native, optional-Society-absent, rendered client, city, modern-world and save/rejoin gates remain pending. The focused results below certify only their named source and scope. This page records no release or pack activation.

The [roadmap](ROADMAP.md#7-smartphones-communications-and-modern-services--planned) remains the requirements authority. [PHASE7_SMARTPHONE.md](PHASE7_SMARTPHONE.md) preserves the development history; its older statements about missing features and pending tests describe those earlier checkpoints.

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
| [Earlier combined run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46984715768) | Merge checkout `a81e22de1b4db538dca25f83abb29150a4ee41aa`: 10/11 required jobs; 596 full-modern and 386 modern-without-Society native cases passed. | Rendered international rail journey failed. This is not the final combined revision. |
| [Phone preview diagnostic](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47000265914) | `7fbcc7a`: 2,592 client checks, 332 captures, focused market and original-item codec/purchase/reload checks. | Earlier phone source; later physical work and compatibility changes are outside this receipt. |
| [Paid wood](evidence/phase7-completion/native-paid-wood.json) and [Python regressions](evidence/phase7-completion/python-tests.json) | `51e9cffa35e8c1729de66069b7cb1abdb156e934`: two native supply/production cases, one custody unit case and 465 Python tests passed. | Controlled native decisions and actual recipes/currency/items; not natural multi-day play. |
| [Inherited regressions](evidence/phase7-completion/native-inherited-regressions.json) | `d4444b3037d82079fdb0db5098f0ff1fad638426`: four previously failing native cases passed. | Focused cases only. |
| [Native-hand forge receipt](evidence/phase7-completion/native-hand-forge-2907012.json) | `2907012e064fd0b13dbf439083cf30b0520a2be0`: one elapsed native walking case and 54 rendered checks passed; three forge frames inspected. | Walking uses ordinary AI in its separate fixture. Rendered frames use a controlled actor and demonstrate `native_humanoid/right_arm`; they are not the full client gate. |
| [Finite timber receipt](evidence/phase7-native-timber/manifest.json) | `4ce99d09cd5a7070263194d7324d971604bf0060`: one native case and three unit cases passed with full pack, city and transport enabled. The manifest hashes the tested files. | Actual axe payment, walking, extraction, wear, resale and callback controls; save-envelope round trip, without a process restart or rendered forestry-client claim. |

The [recorded native entry failure](evidence/phase7-completion/native-entry-race.json) belongs to source `c1c46011c8377f97e46b1fd50a4649939128f93d`, before the compatibility correction. `bed2ae44d` preserves only an already-prepared, exact native dungeon binding during its original queued entry window. It changes neither the native admission predicate nor its queue delay. Its focused boundary regression does not replace actual original gate entry, generation, extraction and return in the canonical client gate.

## Completion and promotion

Require the latest combined revision's canonical build/unit/full native suite, optional-Society absence, complete rendered client, city generation/order checks, modern native and rendered journeys, compatibility, and existing save/rejoin assertions. The original international train and coastal journey checks, native gate-entry checks, ownership/conservation assertions and accepted timing budgets remain required. Compilation, a focused diagnostic or an older green run cannot stand in for any of them.

Consult the [completion candidate checks](https://github.com/anjo7778/Hunters-and-Gates/actions?query=branch%3Acheckpoint%2Fphase7-completion-20261203) and their exact-source artifacts for results newer than this recorded checkpoint. Successful development acceptance does not publish or activate the pack; promotion remains governed by [RELEASING.md](RELEASING.md).
