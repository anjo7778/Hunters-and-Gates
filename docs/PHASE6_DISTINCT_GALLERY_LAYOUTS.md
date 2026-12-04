# Original distinct resource galleries

The D gallery remains byte-for-byte unchanged. The higher-rank trials now use original authored templates instead of sharing its small room. Each room retains 32 reviewed substrate cells, two normal and one boss markers, a continuous solid floor and ceiling, protected native bedrock shell, and the same finite rank budget. The trial definition must match its exact registered structure ID and dimensions before any ore allocation.

| Rank | Structure | Dimensions | Original architectural treatment |
|---|---|---|---|
| C | Mithril Crypt | 19 x 9 x 19 | Mossy stone masonry, chiseled arches, side tomb slabs, soul lanterns |
| B | Adamantite Vault | 23 x 11 x 21 | Deepslate tile masonry, basalt buttresses, lit side benches |
| A | Orichalcum Dragon Den | 27 x 15 x 25 | Tall tuff cavern, basalt ribs, dripstone formations, warm froglights |
| S | Aetherium Infernal Vault | 29 x 13 x 27 | Blackstone architecture, red nether brick supports, shroomlight, basalt benches |

These are distinct single-room combat/mining prototypes, not complete multi-room procedural dungeons. Their structure NBT is original first-party block geometry, not imported donor art. tools/create_phase6_ranked_galleries.py reproduces the entire decompressed NBT deterministically. The Python regression compares every decompressed block/metadata byte against that source and checks ore faces, markers, floors and roofs. The new Java layout registry is bounded to explicit IDs and coordinates; the integrated-client generation probe adapts its disposable site and loaded test chunks to each approved room size, verifies the exact template, per-metal quota and no-refill behavior. Higher-rank encounter difficulty and actual rendered appearance remain subject to playtesting.

The previous same-layout ranked server run (46751052869) passed 368 full-pack and 244 optional-society-absent native tests. Its initial client workflow did not launch Minecraft due to an HTTP 500 fetching the Gradle distribution; a failed-job retry was requested. The new layout update requires its own CI. No new gate threat mapping, currency or native progression owner, and no main merge or installed-pack change.
