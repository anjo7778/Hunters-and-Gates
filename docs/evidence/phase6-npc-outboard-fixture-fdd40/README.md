# Fixture-only outboard supporting-player selection

The actual fdd40 original drop was picked up by the exact fixture player through native ItemEntity.playerTouch. The watched item's Post callback followed Inventory.add success, then the same item left tracking DISCARDED. The NPC escrow lot never appeared, and the original phase0 custody deadline failed.

This candidate changes only the fixture's existing melee candidate selection. It does not reserve production loot or alter collection authority.

## Exact source

| Artifact | Git blob |
| --- | --- |
| Baseline fixture | `986d661a0b758f5a9c7f1a160f7838e8338827db` |
| Frozen candidate | `64d51c6247e8d9c8aa1d693a2ba38b1505bb3107` |
| One-file source map | `01382cf15a8364402a50fe648aa4930d57d06708` |
| Manifest | `9b29e0b085ab4944d0b01a57949d888238643d95` |
| Unified patch | `ffcbfb8a0f379203d17cf87aa1876e86bac24a25` |
| Indexed derivation | `65ec199e1186c386afab8ae774764c9a11e716f2` |
| Author checker / proof | `237d2dc9be552b22e8ed9f9278de210b51758a1d` / `d01425da9e1f4fc3859655646265592cd1dfcb53` |
| Actual failure and ownership analysis | `d739ea7bfbfb12ce54a78c2131db105935c85027` |
| Exact current source binding | `7e034973acee324033bc29e058eb6625e010fd40` |

Intended sole parent: `fdd40ab7f0aa90de1e4deb5d190e5e27c6b88263`.
Source path: `addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyNpcAegisAcquisitionGameTests.java`.

## Predicate and preserved behavior

The original method already constructs:

```java
Vec3 npc = boss.position().add(offset).add(0, height, 0);
var player = npc.add(playerOffset);
```

The new filter retains only an existing candidate for which:

```java
playerOffset.x * offset.x + playerOffset.z * offset.z > 0
```

This is the outward horizontal half-space relative to that authored NPC/boss pair. It runs after the original candidate-player room check and before the original player collision query. Newly refused candidates intentionally skip that later collision query; retained candidates keep the original checks and order. The original nearest-to-prior-player ranking remains unchanged over the smaller candidate set.

Only three literal changes occur inside npcMeleeApproach: the diagnostic counter array extends to eight entries, the scalar filter is added, and player_not_outboard is reported. Every byte outside the method is identical. No coordinate, height, actor, geometry query, new placement/movement call, target clear, item/owner/pickup-delay mutation, culling, native guard or deadline change is introduced.

The source-derived construction has 192 raw offset/height combinations and retains 72 before real world checks. Its NPC horizontal displacement is at least 2.192 metres; the retained player's is at least 2.984 metres. These are only algebra on the authored candidate literals. They do not establish a native pickup envelope or guarantee positions after movement, boss death or item drift. Empty geometry still follows the original finite wait/failure path.

## Actual evidence and ownership scope

Saved original log `4bf5adb97ec187c35bedfafcf4d833ba3f1038d7`, custody `ffa116cfedf457011da6ee562fc0fb2e1c20a5dd`, and complete five records `16029592d59ae80108a278e4a20370900dcf817e` bind this episode. Five matching Pre events retain first/latest rows; one Post and one Leave are retained with no over-cap or observer error. Post uses the expected original player reference and UUID at drop tick433/body3227; the leave stack contains the actual playerTouch-to-discard path.

The first NPC collection call had the actual original item/body and no target but refused the existing pickup delay at drop tick5. The later retained live-target predicate was a real first_draft mob, not the original boss/player/retained helpers. Actual accepted Post damage is observed, but its sum does not establish remaining health or guaranteed combat completion.

The phase0 missing-lot return ran3999 times. The later inventory-zero assertion and portal query were never reached. This evidence establishes current fixture-player pickup; it does not establish an independently measured inventory delta or the cause of historical db6 item-tick10 removal.

The inspected discovery source creates ordinary delayed loot and custom NPC provenance. Ledger/service authentication controls later issuance and escrow. Those methods do not establish exclusive physical ground pickup. The selected correction therefore changes fixture participant placement choice while preserving production ownership and native collection.

## Independent review and remaining gate

Native geometry/actor/lifecycle peer: `09b5eea845e07ecd2b2e4432b9163cc45485632d`, proof `4e1b322bd10b5a01b124519b7f6123a9e4e7e3d0`.
CI preservation/current-evidence peer: `7b34b8db4e8dfde6ecc64778dcc46fb67f8202e8`, proof `12485726941fe67a9b525ee5ca5d514bcd581c72`.
Both are clear with no requested edit. Exact whole-file indexed and unified reconstruction passes in both directions.

No compilation, native execution, synthetic behavior test, original endpoint, ref update or launch was performed. Root must verify the complete candidate tree and run the unchanged full Windows preflight/native/strict qualification. The original drop, native live-target combat, custody, portal return and funded later operations must all satisfy their existing checks. Runtime efficacy remains pending.
