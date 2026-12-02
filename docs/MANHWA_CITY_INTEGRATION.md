# Manhwa immersion / city completion integration

This draft integration combines the exact source parents:

- Manhwa immersion PR #64: `30ca9a0a0ac34c449a5c2ed1a5e936b279a64365`
- Phase 4 PR #52: `e5c9575f2b0721eecfd25c4be5f287c915ee7b50`
- Common base: `0ee7d04ae382e763f98d4ac86c9cdd319c1bb141`

The integration tree preserves both development lanes without moving either source branch or main. It incorporates 111 disjoint immersion paths and reconciles six shared files: build.gradle, native Gate Rights tests, mod registration, SocietyPortal, asset manifest, and asset verifier. Both original asset families and Phase 4 isolated test profiles remain present.

Completion requires the combined build, native GameTests, rendered client/city suite, actual optional TaCZ candidate (independently verified binary), native workforce and city service integration, release and activation according to RELEASING.md. No passing gameplay result is implied by this merge. The source parents are frozen for this candidate; review later source changes before promotion.

## Combined implementation: city press services and physical display

- New professions are routed through the real Phase 4 workplace selector and physical institution scope. Public printing, press commissions and their claims are available at the existing shop/newsroom counters; professional actions and license collection are no longer filtered out.
- The existing shop's paid supplier restock now includes paper, books, ink, blank maps and frames (only shops; no change to restaurant/food stock). The existing native NPC work cursor can fund one public spotlight print using the real reporter wallet and shop stock, and consignment is an exact existing CommerceState item lot, not a new item ledger. The physical shop terminal sells an original lot, pays its owner through the existing payment escrow and removes the sold copy.
- One deterministic, native framed map display may be installed on a ready public shop's unchanged generated wall, only in loaded entity-ticking terrain and with a nearby player. It uses actual publicly funded map, ink and frame supplies and the reporter's existing daily work receipt. No frame duplicates across hidden entity sections, block replacement, free billboard inventory or extra worldgen owner.
- Civilian evacuation and the existing hospital, police, research, newsroom, Gate response, freight and workshop buildings are now present in the combined source. The existing incident relay supplies the city evacuation owner. This does not create a separate military installation or assume an unavailable third-party firearm runtime.
- Native acceptance remains mandatory. The actual TaCZ binary and native server-side autonomous mining/collection APIs require validation before armed NPC and full workforce admission. The combined source has not been released or activated.

### Follow-up acceptance fixtures

Native NPC collectors can also buy one existing local-city consignment if their ordinary daily auction cursor did not place another bid; the same collection limits and real wallet govern the transfer. NPC sales keep the actual item lot and start its existing retention clock. Patrols now recognize ready public annex footprints and yield to the city's existing travel journey. Added city-state funded material and wallet roundtrip tests, and a native physical-counter fixture that rejects remote/replayed requests and transfers one pre-existing exact consignment. These tests are committed, not executed here. Actual display spawning, autonomous production and integrated evacuation still need native and rendered verification.
