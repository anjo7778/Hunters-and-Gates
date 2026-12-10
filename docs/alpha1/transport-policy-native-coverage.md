# Alpha service and transport-policy native coverage

This is an executable component specification, **not an executed native result**.
The four cases in `Alpha1TransportPolicyGameTests` supplement the unchanged
original 68 cases and two native Waystone cold-load cases. The runner and exact
versioned inventory require all **74**; no case, failure, timeout, batch hook or
historical full-runtime requirement is removed.

The review of source `1a4731c47e7a2a53da4f263cee2190c49198c45d` identified three
enabled Alpha boundaries not asserted by its 68 selected cases or its rendered
12 frames / 16 attestations: walking-only request/custody, refusal of stale
physical transport controls, and physical invalidation of a completed service.
These tests address those boundaries without changing any gameplay owner.

| Case | Native boundary and required observation |
| --- | --- |
| `nativeWalkingKeepsObservedAndDistantCivilianCustody` | The original city travel owner invokes Alpha `TransportService.requestTrip` using a declared pre-existing local WALK route. A real Villager retains its original civilian UUID. While a real nearby player observes a physically caged walker, elapsed scheduling cannot complete its ticket. Removing the cage permits native navigation and the original physical arrival predicate. After explicit observer logout and view retirement, that same civilian's return ticket uses the existing bounded distant scheduling owner. There is no vehicle, fare, forced arrival, or second identity. |
| `retiredTransportAndPhoneActionsPreserveNativeRecords` | Actual Alpha quote, booking, boarding, freight, ambulance, ownership/rental/configuration and phone action handlers refuse. The fixture retains a declared historical funded ticket and stored vehicle record to prove refusal cannot erase prior ownership. Native service NBT, wallet, private Gold and inventory remain identical. Explicit Alpha refusal messages distinguish these checks from generic expired-lease failures. |
| `retiredTerminalVerbsRefuseWhileFiniteLocalTradeStillWorks` | Each of the 22 retired terminal verbs reaches the real portal action boundary and refuses without saved-state or payment changes. The same native terminal then buys one real bread item through its original finite stock and wallet transaction. |
| `brokenNativeServiceBlocksRevokeAlphaReadinessWithoutErasingReceipts` | Removing a real lectern or foundation, obstructing either doorway block, or removing the original native evaluator makes the loaded service unavailable despite its historical completion receipt. The real terminal admission and WALK quote refuse; the damaged shop cannot sell. Restoring the original block restores readiness, with original receipts and money unchanged. |

## Declared setup and bounds

The fixture reuses the existing scoped native Society-services fixture and its
cleanup/restore contract. The pure Alpha plan still contains its original 24
facility kinds and two sites. Only one full-size Association and one full-size
shop are translated into already-prepared arena columns; the other reservations
remain data only and are never loaded or completed. An original house record
provides the original finite civilian identity and treasury funding. No test
requests another chunk, region, city or provider, and no production profile is
changed. Every block mutation first checks the native loaded-column predicate.

The civilian begins in an explicitly retained retired/sheltered routine so an
unrelated work or shopping schedule does not replace the component's journey.
Local floor, service blocks, construction receipts, two finite WALK routes and
the historical paid-ticket/vehicle records are **explicit component setup**.
They are not generated-road evidence, a fresh-world compatibility claim, or
natural earned progression. The WALK case uses the production admission and
native ticking/custody owners after that setup; it never writes an arrived
status, advances a clock, replaces an actor's position at completion, or calls a
successful arrival on its behalf. The only direct arrival call is the required
wrong-position negative control. Observer departure and removal of the visible
body are disclosed transitions into the existing distant abstraction.

The WALK component explicitly invokes `TransportService.advance` on each native
test tick, with the unchanged real transport clock and a declared budget of 32.
Its offscreen and physical-arrival predicates remain the production owners,
and no elapsed time is supplied by the fixture. Production instead enters
through `SocietyBridgeEvents` on each `ServerTickEvent.Post`, then
`SocietyServices.tick`: native bootstrap and world-age readiness must pass, city
life runs before transport, and the shared domain budget is 8. This case does
not qualify that event registration, those startup prerequisites, contention
under the shared budget, or scheduling interactions between domains. The
explicit component call could hide failures in those surrounding conditions;
a passing result establishes the tested custody boundary only.

Cleanup restores the previous native Society-services owner and infrastructure
map, removes the fixture actors, and restores every changed block and original
block-entity data on pass, failure or timeout. The existing 16 arena and 49
city-life support columns (40 footprint plus 9 neighbor columns) are unchanged:
65 distinct columns use one non-resetting six-minute total preparation deadline.
This deliberately relaxes the earlier individual three-minute region caps while
preserving their combined maximum. The 16-column arena still completes before
the 49-column service-support region begins; both diagnostic durations must sum
to the same total. Request limits, native watchdog and case deadlines are unchanged.
These additions introduce no vehicle bodies, freight process, municipal
simulation or new native runtime.

Direct Java compilation and evidence-reader tests cannot qualify these cases.
All four require exact-source native execution with the original terminal XML
and strict inventory reader. Natural gathering/mission/combat/reward/return,
death/recovery, extended earned progression, actual rendered evidence and
human Windows acceptance remain separate requirements.
