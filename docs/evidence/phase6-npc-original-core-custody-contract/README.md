# NPC ground-core custody: current contract and proposed eligibility boundary

## Finding

The current NPC acquisition contract does reserve the **physical original** for the authentic helper during its valid native party session. It does more than reserve later awakening. The explicit requirement is in `docs/PHASE6_NPC_UNIQUE_ACQUISITION.md` (Git blob `06a8ee1122f4a5d49fdee4687b5714e27f70edfe`), lines 11–17 and 49–53: the physical ItemEntity records its original identity and helper party; only that helper may collect it locally after the ordinary pickup delay with the same valid party proof; acceptance requires original NPC pickup before player acquisition.

The current source enforces that requirement at **NPC escrow entry**, but ordinary player pickup is not covered by that entry predicate. The saved 67576 episode proves the actual original participant picked up the core through ItemEntity.playerTouch before the first periodic NPC escrow attempt. The independent episode analysis is `6de13446755546bc60b66cac5dc3ac9e3962f392`, with its complete literal/source bundle in map `4d6b6611430d8a9928c6a449db3d53cbdbe93581`. That episode supports a concrete custody gap during a witnessed session; it does not establish all possible loss, invalid-session or historical pickup causes.

**No production patch, item reservation, event mutation, fixture change, native execution or original acquisition was performed for this review.** The predicate below is a reviewable design only.

## Exact contract and distinctions

| Source | Literal requirement and consequence |
|---|---|
| NPC acquisition 06a8ee, lines 7–17 | A genuine player-first discovery keeps the existing player route. An NPC discovery requires the original admitted body/profile/player/gate/party/instance, not copied tags or an arbitrary body. The helper-only sentence explicitly refers to the physical original and its normal delayed collection. |
| NPC acquisition 06a8ee, lines 49–53 | Copied ground drops and missing helper records are negative controls. NPC pickup precedes player acquisition; the NPC's sole core, funded frame, NPC-first ledger ownership and later paid player claim are distinct checkpoints. |
| Economy policy a6e9bc, lines 20–28 and 34–36 | Exact native ownership is authoritative. A unique lineage's transfer/loss/destruction/inheritance is ledger-backed. Ordinary unique appraisal is unavailable; the dormant core is non-auctionable. |
| Unique Aegis 034d97, lines 18–24 | Discovery-only restoration supersedes the older frame-only prototype. The dormant core is bound to its original finder; loss cannot mint another. Core transfers are not an ordinary inventory handoff. |
| Unique NPC custody be6c63, lines 3–7 | Audited unique auctions transfer an **issued** authentic relic through saved ownership/token changes. This older document's absence of NPC first discovery is superseded by the later specific NPC acquisition route, not evidence that current NPC discovery is forbidden. |
| Native player acquisition a2079a, lines 59–68 | A genuine player-attributed discovery must enter the real level and pass normal inventory pickup after its native delay. A new NPC guard must leave that route intact. |
| Completion acceptance 2a1c13, lines 1–12 | Historical component passes are not current exact-source qualification. Current failed Windows episodes remain failures. |

These documents support enforcing the existing live-session NPC original's custody. They do **not** specify an ItemEntity owner/target setter, a timeout for ground ownership, a new transferable pre-issuance claim, event cancellation for every unique item, or a permanent reservation after the witnessed helper/session is gone. Those are separate implementation/policy decisions.

## Current production authority

All referenced repository leaves were rehashed against the complete immutable 67576 tree `78aa3dc38d8ac1043460e18a2d6c6c772b31ecc9`.

1. `NativeAegisDiscovery` `5417125541833abf18c2217062576a75a232580b`, lines 68–85 and 242–270, distinguishes an actual player killer from the admitted HunterEntity killer. The NPC path uses the stable helper finder, not the participant's UUID. The original physical entity receives seven proof UUIDs: original, finder, body, player, gate, party and instance.
2. Its `addDrop`, lines 294–297, creates an ordinary ItemEntity and sets the default pickup delay. `ArtifactContent` `5a8123fab5027afd952942e366b1ec4f552b49fb`, lines 24–25, registers the core as an ordinary Item. Neither selected creation path implements player pickup authorization.
3. `npcCoreOwner`, lines 299–311, is the existing full original-drop authority. It requires the exact loaded live item object, authentic one-count core/world discovery token, valid original helper body/session party, and equality of all seven proof UUIDs. The party check uses a private original-body witness, current profile type, actual participant object, current native rosters and gate/session validation. Reading a body UUID from the item is only a lookup hint; that tag alone is not authority.
4. `NpcAegisEscrow` `c678f5e3497408cb8939f076c4404ebe3dd35dad`, lines 80–106 and 147–169, preserves normal pickup delay, native idle-target condition, two-block distance, line of sight and exact original authentication. It runs through the unchanged actual Hunter tick cadence in discovery lines 313–316. Only successful collection empties/discards the original and creates the owned original lot.
5. `UniqueAegisLedger` `d48a7ba4b2916a7e6e3f739e5b4b3ca30ea98fe6`, lines 27–57, stores finder UUID but **no finder-type field**. Issuance requires owner == original finder. A UUID by itself cannot classify an NPC discovery.
6. `UniqueAegisService` `bdb719e3863f136f8d6c98200c6b21b9983a40d6`, lines 60–121, rejects player awakening of a core whose original finder is someone else. Its token-rotating issued-relic handoff (216–248) and `CommerceService` `f0ad1caf3ef15ccce6bcde4b4f8336661ad0208f` (304–343, 458–473, 1321–1337) are later explicit transactions. Ordinary physical pickup performs none of those transitions.
7. `EquipmentMarketValue` `6647e143699eed324f4f967f8c3f90cbe9dd4fb9`, lines 292 and 421–429, marks the dormant core unique and returns zero ordinary appraisal for unique profiles. This does not grant physical appropriation or implement pickup denial.

There is therefore no supported inference that possession by the participant is a valid transfer of this unissued NPC core. There is also no source-wide claim that no other hook exists: the finding is the exact current creation/authority/issuance/market paths plus the observed accepted player pickup.

## Concrete narrow eligibility design for review

Use the pinned public `ItemEntityPickupEvent.Pre` result boundary, not a native targetUUID/owner setter and not a Post rollback. The saved official NeoForge 21.1.259 source is `70c69ac5a34f132214b5bf6fefd389af4f8f7629`; its ItemEntity patch is `71d2564a7f6dd67dea58bdc981b3ad1658bee539`. Pre.FALSE returns before Inventory.add; Pre.TRUE can bypass ordinary delay/target rules and must never be used by this guard. Post is after Inventory.add and cannot establish the proposed denial.

A sufficient condition for refusing one actual player pickup attempt is:

1. The callback is on the actual logical-server thread, with the actual player and the exact live item in the same ServerLevel; the world's lookup of the item's UUID returns that same item object.
2. The healthy authoritative unique ledger is unissued and has its current Discovery; the one-count item is an authentic core for that discovery's finder/token/identity.
3. The item contains the original NPC proof and a well-formed body UUID. Look up only that already-loaded body in the same level; require its actual HunterEntity type and exact object/level.
4. Reuse the **entire existing `npcCoreOwner(body,item)` predicate**. Require its non-null stable finder to equal the current Discovery finder. This supplies the original private body witness, current NPC-vs-player profile distinction, actual participant/session, all seven original proof identities and complete current party validation. No raw UUID or copied tag substitutes for it.
5. Only after all those conditions are true, set this Pre result to FALSE. Never set TRUE, change the stack, inventory, ItemEntity owner/target, pickup delay, lifetime, motion, health, targets, escrow, clocks, navigation, or world/chunk state. Do not use live combat target as an exception permitting a player to take the original.
6. Leave NPC collection's original delay, 20-tick cadence, native live-target/LOS/distance checks, owned-lot transaction, original clocks and fixture bounds unchanged.

This matches the currently demonstrated valid-session gap while leaving ordinary player-first cores, unrelated items and issued relics outside the predicate. Existing copied/missing-helper checks cannot gain NPC authority. The callback priority and final observed result must be reviewed in the concrete implementation: another same/later-priority handler must not be assumed unable to change a result merely from this API contract.

The reused party predicate can revoke its existing private admission witness on a contradictory current session/gate/body; the design retains that existing invalidation behavior. It is not described as a side-effect-free predicate, and it must not create or restore a witness during pickup.

### Explicit lifecycle limit

This sufficient-condition design does **not** invent a durable claim when the original private admission/body/session is absent. It must not fall back to tag-only, finder-UUID-only, item-targetUUID-only or profile-only authorization. A failed classifier is not proof that a dormant core was player-discovered, nor authority to grant pickup with TRUE. The physical pickup policy after genuine session loss remains outside this live-session correction; extending protection there would require an explicitly reviewed durable NPC-origin classification and recovery policy. Current loss handling must not remint, transfer the discovery to a player, or reinterpret an issued relic.

## Required actual acceptance

A new source would need a real player collision/pickup attempt **after the native delay** on the authentic NPC original, actual refused result and unchanged original item/stack plus independently checked player core count. It must then observe the same original helper naturally collect that same physical entity into the exact owned original lot within the unchanged cadence, live-target guards and original deadline. Absence of a player Post event alone is insufficient proof of an attempted denial; a fabricated callback or direct forced collect is insufficient.

Preserve the genuine player-first normal delayed pickup case, copied/missing-body/session negative controls, issued-relic transfer/cooldown/token tests and complete original Windows job. The actual 67576 pickup proves the missing physical boundary, not that the proposed enforcement will resolve every remaining combat or collection issue. No negative or positive result for a changed source has yet been observed.

## Evidence

Exact literal source/doc/API ranges, full source identities and UTF-8 byte offsets: `30e63d32b514dbb1c1c8e84fdc29249126c5cdaf`. This report separates current repository policy, current source, official event semantics, actual saved episode evidence and a still-unimplemented design.
