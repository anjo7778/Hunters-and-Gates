# Native D-S ranked resource gallery trials

Checkpoint aa83fc23e1e770d60fc4c597ea38c2806c18718d passed CI run 46746576452: 110 regression tests, 367 full-pack GameTests, 243 optional-society-absent GameTests and all rendered-client checks. The actual D generator, survival block break, live ordered normal and boss waves, species materials, native completion and return portal creation passed. Test-only teleportation, wounded mobs and no-AI flags did not constitute a full player portal interaction or difficulty playtest.

This update extends the explicitly approved singleton-rank native generation observer. All new trial definitions reuse the verified original 15 x 7 x 13 mining gallery for now, not four fully distinct environments. The native rank, dimension, template, two-wave sequence and exact loaded entity pools must match the allowlisted trial. Unknown IDs and ranks outside D-S remain untouched.

| Rank | Trial | Native enemies | Finite ore blocks | Prototype effective level |
|---|---|---|---|---:|
| D | Argentite Gallery | 2 Green Slimes, Orc Warrior | 6 Argentite | 2 |
| C | Mithril Crypt | 2 Skeleton Warriors, Skeleton Brute | 4 Argentite, 6 Mithril | 12 |
| B | Adamantite Vault | 2 Mini Gem Golems, Gem Golem | 6 Mithril, 8 Adamantite | 25 |
| A | Orichalcum Dragon Den | 2 Orc Warriors, Young Dragon | 6 Adamantite, 10 Orichalcum | 45 |
| S | Aetherium Infernal Vault | 2 Demon Knights, Cerberus | 8 Orichalcum, 10 Aetherium | 70 |

Effective levels and enemy selection are provisional balance values. Native SLR monsters retain native progression/material ownership (no new custom base XP override), while first-party species retain the existing zero native base XP and marker-limited material rules. Native entity names were checked against upstream entity registration; the exact locked registry, model fit and live native combat still require pinned CI and playtesting. No general overworld ore generation or new completion payout. SS/NATIONAL/GOD physical gate contracts remain separate and unimplemented. Existing D gallery identity and source geometry are preserved.

New GameTests validate native definition and pool acceptance, actual registry IDs and rank options; the expanded integrated-client generator probe now generates all five trial definitions in their actual ranked dimensions. It checks actual native ordered encounter records, exact per-metal counts (including absence of every out-of-rank custom ore), native block loot using the appropriate pickaxe, and no refill after removing one block of each assigned metal type. The probe prepares disposable chunks and restores its test site; it does not enter a gate, simulate player difficulty, or claim real live combat for the four new ranks. CI must verify these new assertions. No changes to the installed pack, main branch or published release.
