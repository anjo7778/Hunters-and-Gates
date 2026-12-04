# Native D-S ranked resource gallery trials

The five explicitly approved native trials have separate rank, dimension, structure, enemy-pool and finite ore contracts. Unknown dungeon IDs and ranks outside D-S cannot use this observer. Native SLR still owns generation, encounters, progression, completion and return portals.

The original D gallery is retained. C-S now have distinct authored templates; [the layout record](PHASE6_DISTINCT_GALLERY_LAYOUTS.md) describes their architecture. These are single-room combat/mining prototypes.

| Rank | Trial | Dimensions | Native enemies | Finite ore blocks | Prototype effective level |
|---|---|---|---|---|---:|
| D | Argentite Gallery | 15 x 7 x 13 | 2 Green Slimes, Orc Warrior | 6 Argentite | 2 |
| C | Mithril Crypt | 19 x 9 x 19 | 2 Skeleton Warriors, Skeleton Brute | 4 Argentite, 6 Mithril | 12 |
| B | Adamantite Vault | 23 x 11 x 21 | 2 Mini Gem Golems, Gem Golem | 6 Mithril, 8 Adamantite | 25 |
| A | Orichalcum Dragon Den | 27 x 15 x 25 | 2 Orc Warriors, Young Dragon | 6 Adamantite, 10 Orichalcum | 45 |
| S | Aetherium Infernal Vault | 29 x 13 x 27 | 2 Demon Knights, Cerberus | 8 Orichalcum, 10 Aetherium | 70 |

## Verified checkpoint

Head `52d662e3b1d7fa4e4f5b94bdb3cfbb46aba711af`, tested as PR merge `26bf469bde951331b1d6425321cd3502a7abf88d`, passed [addon run 46757464953](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46757464953) and [compatibility run 46757465077](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46757465077). The addon run passed 168 Java unit tests, 368 full-pack GameTests and 244 GameTests with Hunter Society absent.

Its rendered-client artifact verified all five structures and exact budgets above, native loaded registry/pool/encounter records, one correct raw drop for each present metal type, and no refill. That version deliberately preloaded test chunks and supplied the expected effective level to the generator. It did not prove generation at an unloaded site or the native definition's level selection.

The D live probe separately verified actual survival block breaking, naturally activated ordered waves, two normal deaths and one boss death, two Slime Residues, one Orc War Sigil, native completion and return-portal creation. Test-only teleportation, wounded mobs and no-AI flags isolate acquisition from difficulty tuning. Every trial explicitly records that actual portal entry was not exercised.

## Verification hardening and Cerberus repair

The pinned SLR 1.3.3 binary (`06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb`) overrides Cerberus's registered 3 x 3.5 dimensions with a factor of three. Its actual body is 9 x 10.5. The old S boss marker at `[14, 1, 22]` intersected the rear wall and arch. The marker now sits at `[14, 1, 8]`, in the clear bay between arches. A geometry regression checks the full body of every normal and boss against authored blocks, including the Gem Golem's 1.5 x 4.5 override and Demon Knight's maximum 0.875 x 3.25 body.

The generator probe now claims a genuinely unloaded native site before any test block reads or chunk preparation. It holds rejected site leases during a bounded search, checks chunk availability without loading, and calls native generation with a null level override, matching the native gate handler. Its existing exact budget, loot, ledger and replay checks then run before any spawn fixture. Cleanup is restricted to the freshly recreated smoke world's pinned flat-air dimensions and the owned template/shell volume.

That cold-site check exposed a production failure in [run 46759596381](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46759596381): the actual D generator completed but automatic allocation returned `DEFERRED`, leaving zero of its six ores. The addon had required a 3 x 3 neighborhood of FULL chunks around every cell, beyond the native room preparation. Placement now requires only each approved cell's own chunk to be already loaded. The server-thread transaction retains its existing `UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE` flags, so it does not request chunks or propagate neighbor/shape updates to an outer ring. Fresh native instance, exact room, substrate, bounds, quota and reserve-before-mutation checks are unchanged. The cold-site test remains mandatory to prevent a warmed fixture from hiding this regression again.

An additional test-only probe calls the real native mob adapter at all three saved encounter markers, refreshes entity dimensions and checks collision clearance. It cleans up those entities without deaths or rewards and leaves encounter activation/completion unchanged. This proves native spawn initialization and physical fit when successful; it does not exercise naturally activated C-S waves or their combat difficulty.

The external evidence verifier now rejects missing, duplicate or partial rank records, wrong structures or dimensions, wrong per-metal quotas even when their total matches, altered numeric/boolean fields, and missing execution steps. It also requires the complete existing D live-acquisition proof. All cold-site, exact native level, spawn-fit and evidence-verifier checks subsequently passed at branch head `2f097d2fe140b5385475c21f02a4406f8bf1195f` in [run 46761351325](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46761351325): 120 regression tests, 368 full-pack native tests, 244 optional-society-absent native tests, 2245 rendered-client steps. The actual logged allocations were D=6, C=10, B=14, A=16 and S=18, with REPLAY=0 for every instance. This establishes cold native generation and spawn fit, not portal entry or live C-S combat. The new live ranked probe is documented separately in PHASE6_RANKED_LIVE_ACQUISITION.md and still needs CI.

## Scope

Effective levels and enemy selection remain provisional balance values. Native SLR monsters retain native XP and material ownership; first-party species retain their existing zero native base XP and marker-limited material rules. General overworld ore generation, additional completion payouts and SS/NATIONAL/GOD physical gate contracts remain outside this implementation. Actual portal interaction, naturally activated C-S waves, combat balancing and player review of the layouts remain outstanding.
