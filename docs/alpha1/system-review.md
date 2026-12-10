# Alpha 1 System Integration source review

Reviewed on 2026-12-10 before applying settlement changes. Release foundation:
`80602c7f5e57f26368f5ef12ce8fa8a9361ca50f`, containing accepted main
`65fd35aeec8200cf58aff5d9ad180e502e28e757`.

## Exact donor reviewed

System Integration PR #340:
`2b10e62dd99f9c91eed1b8c2199d42a1d05011d0`, tree
`ca97d5b378fc0adc760f600ff08c33bf9e011e28`.
The common ancestor with the release foundation is
`5268d8a08ac85061f4a5c690ba2f444fabfa9c5a`.

- [Addon run 48530211945](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48530211945)
  has twelve successful executed jobs, including native modern, rendered cities,
  rendered modern journeys and rendered client. Publication was skipped.
- [Compatibility run 48530211984](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48530211984)
  succeeded on the same exact head.

These results qualify their original source and full runtime, not this new
reduced release profile. The branches have diverged substantially: replacing the
release tree with the donor would remove already accepted currency, food,
intelligence and SLR changes. For example the release's authenticated
`NativeAegisDiscovery` requires `encounter.boss()`; the donor lacks that later
guard. Keep the accepted release owner and its stronger guard.

## Decisions before implementation

| Source/component | Alpha 1 decision |
| --- | --- |
| Existing `InfrastructurePlan`, `InfrastructureGeneration`, `ModernFacilityTemplates`, physical completion receipts | Reuse for a smaller, explicitly selected facility inventory. Preserve existing IDs, templates, generated-block protection and completion checks. |
| Existing `CityLifeState` property, treasury, civilian and finite supplier transactions | Reuse unchanged account ownership and idempotent scheduled restock. No cargo receipt or extra wallet is introduced. |
| Existing `CityInstitutionService`, `CityEquipmentCounter`, training and medical service boundaries | Reuse existing scoped native services at actual reachable counters. |
| Existing `TransportService` WALK routes and nearby-body/offscreen handoff guards | Reuse as bounded walking records for NPCs, with physical arrival near players and abstract elapsed travel only outside observation. No vehicle result is fabricated. |
| PR #340 precise builder movement, material custody, municipal providers, development/reconstruction, passenger/vehicle fixes | Defer. They have no enabled owner in the reduced profile and importing them would expand Alpha 1. |
| PR #340 safe NPC waiting, persistent test dungeon tickets and delayed fixture isolation | Available for selective test-harness reconciliation by the release owner when those unchanged acceptance cases require them. Not represented as new gameplay fixes. |
| PR #340 authored indoor receptions | Defer as a required dependency. The existing generated outdoor lectern counters remain physical, reachable and server-authoritative. |

The reduced settlement implementation adds a versioned modern-world policy for
Alpha 1. Legacy modern-world checkpoints continue to require their original
physical providers. New Alpha 1 worlds enable the existing Lost Cities terrain
and street integration plus a limited set of functional facilities, without
rail, vehicles, municipal utilities, freight or reconstruction. The release
profile's separate marker rejects unsupported old-save conversion before load.

All new source, native and rendered acceptance remains pending until actual
receipts are recorded for the reduced profile. No older green result is reused
as release acceptance.
