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

## Native acceptance checkpoint and packaging correction

The PR #92 merge-test checkout `d595dcf32fcd59aa518f5f4f477189056510c68e` (head `f3d5a0e7884b7079a471cc5eff67d8f557fa70ac`) reported 431 unit, 506 native and 316 Society-absent tests, all with zero failed/skipped tests in [job 143839168618](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46985836558/job/143839168618). The subsequent packaging step failed with "Production JAR contains an unexpected bundled file." The immersion project's exact bundled original license was omitted from the strict archive allowlist. Admit that one name and retain the separate byte-for-byte manifest/notice checks; no wildcard license or foreign file admission. Added archive regression coverage. Do not carry earlier evidence over to a new tree as release approval.

The isolated Manhwa native trial workflow obtains only the chosen published TaCZ version, verifies exact filename, primary file, project, platform, publisher SHA-512/SHA-1 and size, records its SHA-256, and runs the existing actual native optional event fixture. It also records public signatures from the pinned SLHS artifact to support a real mining API integration rather than guessed method names. No modpack pin, production dependency, third-party artifact distribution or publishing permission is introduced. Its result remains pending until the actual job completes.

## Dedicated military and resource logistics annexes

Adds two optional, original furnished facility kinds (32×32 two-floor military base and 32×32 resource depot). Their fresh-world reservations use a third pass after all original Phase 4 sites, one of each in the admitted national hub or a recorded no-site omission. Previous frozen plan identities, templates and saved facilities are not regenerated. Military bases include briefing, equipment storage and barracks; resource depots include sorting and dispatch work areas. Every generated storage container is empty until the existing inventory owners acquire items. Their roles are real existing city businesses and career/workplace assignments; ordinary civilian soldiers join the existing Gate-break shelter response and paid civilian work path without becoming awakened raid Hunters. Dedicated public career assignment prefers the admitted building, falling back to prior facilities when the frozen plan has none. This is not an automatic firearm grant, a new faction, or independent dungeon extraction owner. Updated deterministic facility accounting and retained the earlier original-site requirements, including explicit omissions; existing construction GameTests enumerate all facility kinds and their reachable rooms. Full combined generation and rendered validation remains outstanding for the new tree.

## Native dependency proof and autonomous resource collection

The immutable candidate at `415f54400cd199d7183365325bace29c5eea8c66` completed [the real optional TaCZ trial](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46990443723) with all 506 required tests passing. Actual pre-hit registration was recorded and the selected binary was independently checked against publisher hashes. The candidate is now pinned to those exact bytes in the isolated trial; it is still not a distributable pack dependency.

The native API report confirms `GateMiningOperation.reserve`, `stored`, `crewIds`, `active`, `GateOperationsManager.tickPersistentMining`, and `GuildStorageManager.insert/countCrystals/crystalRank`. The new autonomous porter invokes the existing professional daily cursor and requires an actual available, disclosed, physically present member of a native NPC-owned guild, a nearby unrestricted owned Gate and no pending/active raid. It transfers at most one existing stack of extracted stock to the real native guild warehouse, measuring the before/after native balance and debiting exactly the accepted quantity. The native reserve, mining activity, crew, costs and accidents are not rewritten; no second extraction tick or simulated player authority is introduced. Player-owned guilds retain their explicit collection permission. The status screen now distinguishes remaining reserve and collected stock from the base reserve table.

A native fixture exercises actual NPC ownership, controlled pre-existing extracted stock, exact warehouse debit/credit, replay and concealment. It is new and has not yet run. Physical hauling, material collection from actual monster remains and assignment of workers to mining crews remain separate acceptance work.
