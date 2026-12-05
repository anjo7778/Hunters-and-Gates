# Windows67576: actual pickup precedes the first escrow poll

The original NPC acquisition failed again. This episode directly records the original player picking up the physical core at item tick10/body2357, followed by its discard. The first recorded production escrow invocation is body2360, when that exact item is already removed. The newly tested outboard candidate filter therefore did not prevent ordinary player pickup. There is no basis for attributing this episode's missing lot to a live-target guard, changing escrow priority, or relaxing the original cadence or deadlines.

## Exact source and custody

- Executed source67576bde56cdad99d6653fc2a381e1e422b69bcf; tree78aa3dc38d8ac1043460e18a2d6c6c772b31ecc9; sole parentfdd40ab7f0aa90de1e4deb5d190e5e27c6b88263.
- NPC fixture64d51c6247e8d9c8aa1d693a2ba38b1505bb3107 and public drop witnessb212dbacd6ddb971b5d91521b9dd4ec0ca058619.
- Push run47468941168, job145512535831, attempt1; terminal failure9d8eb72b9e4ab7e4edb8c7ed8f896da5957e5327.
- Root's single original logc6c77a0848723f812e8c8273ffd7670d41306f97,603065bytes,SHA25619b8bdd080b77e17f8f224c221816780027eeded1f5eb8dfeca8817cee911a3a. Custody0818e43eccd72e0c067e9d4c7f6e1e69c2075d3b records exact decoded UTF8/BOM preservation before analysis and no retry.
- Independent full literal/JSON bundle6a8ce0af243c82651692259f44e662572ff1c7e3; literal source bindings2d02f4270c0cd1c690fa8d5e74a63e73ac362b61; proof1b66ec83927d4a7b82b9c2699955bead4f2d409e; checker70ec2b2d4aa628a4a2933123b1fff082ffef9c88.

The saved full log was independently rehashed. All five complete observer values, the original lair-retention and workshop qualification JSON, and bounded source/command/failure/upload ranges retain original line numbers, timestamped CRLF bytes and UTF8 offsets. The proof's89 checks validate those exact saved bytes and observed joins; they are not a runtime simulation.

## Original job outcome

Original steps7 compilation and8 Windows lock/save/restart tests passed. Step9 fresh NPC acquisition failed; step10 unchanged strict NPC verifier also failed with “Native NPC acquisition did not pass.” Step11 bounded custody collection, step12 ordinary workshop execution, step13 exact workshop/unit verification and step14 artifact upload passed. The original qualification JSON reports9/9 unit cases and55/55 native workshop cases, no missing/unexpected/failed/duplicate cases, and release_acceptance=false. These passes do not turn the failed NPC acquisition or overall job into acceptance.

The native failure is the original4,000-tick post-discovery bound in afterDrops, stage5/phase0. The boss was dead, with100 fixture attacks,91 observed native hits and recorded damage5171.930416107178. The original death/drop/provenance assertions had already been passed before the stage5 transition. Original lair retention held six authored chunks, below the unchanged16-ticket bound. The original gate remained unloaded; its same-body/party negative controls passed.

The upload log reports11 files,309427bytes, artifact15910054828, SHA256dccb7ec86c577b7af420ff2abd8e9693ca59f9155271c0155ec30a5871c20b73. This analysis did not acquire that ZIP and makes no independent archive-content claim.

## Actual identities and ordered lifecycle

Original body:a60d7a57-fab0-44e6-bdd4-32c2fa6c452d.
Original physical item:17b09e5a-9c2a-4c11-8f06-492cb53e222b.
Original player:2971f4c7-e277-4547-b727-9f4dd2c08d80.
Original boss:9bacf9a8-65e7-4693-b880-2ab6f665a5ad.
The death marker's coreb40ac812-f83a-4856-a56e-de263030c1f1 is the discovery identity; it is not the physical ItemEntity UUID.

| Retained event | Body/item tick | Exact observation |
| --- | --- | --- |
| First phase0 wait | body2349; item tick not in this row | The same original body is at the original item after the existing one-time initial placement; no lot exists. |
| First retained Pre |2355/8 | Same player object/UUID; count1, alive, not removed, delay=true, target=none, Pre stateDEFAULT. |
| Latest retained Pre |2357/10 | Same player object/UUID; count1, alive, not removed, delay=false, target=none, Pre stateDEFAULT. |
| Post |2357/10 | Same original player reference/UUID; original_count1/current_count0; item still alive/not removed at this callback. |
| Leave |2357/10 | Same original item; empty, removed, not alive, reasonDISCARDED. |
| First escrow tick |2360/10 | Same item already removed; actual filtered-drop count0; no collect call and no lot. |
| Last captured escrow tick |6340/10 | Same removed item and empty filtered list; no lot. |
| Original bound failure | home6413 | Stage tick2413, elapsed4000, phase0, corePickupTick0. |

The exact monotonic callback timestamps order latest Pre1568476556700, Post1568476941400, then Leave1568477167800. The full24-frame first-leave stack contains ItemEntity.playerTouch:387 → Entity.discard:339 → Entity.remove/setRemoved → entity tracking removal. Deeper frames were omitted by the declared stack limit.

Pre matched3, Post1, Leave1; all per-event over-cap omissions, listener errors, wrong-thread and wrong-world counts are zero. Pre stores only first/latest snapshots: zero over-cap omissions does not mean all three Pre payloads were retained. Three listeners registered and unregistered successfully.

The pinned NeoForge public posting source places Post after Inventory.add returned true and before player.take/discard. Thus actual recipient and pickup path are directly supported. The1→0 callback counts are original/current item-stack values, not an independently measured net player-inventory balance. DEFAULT was the state at this LOWEST listener, not a guarantee against every later same-priority listener. The subsequent Post and playerTouch discard establish that pickup actually proceeded.

## Escrow and combat are separate observations

All200 native escrow invocations are inside the256 capture budget, with zero capture errors/uncaptured calls. The recorder retains first/latest details, and counts every original collect return. It saw zero collect calls/returns and zero true returns. Both retained tick details reach filtered_drop_count0 and return normally, with matching original discovery/party/body/service/profile facts and no lot.

Production discovery runs escrow from the native Hunter tick only when tickCount%20==0. Body2360 is the first captured poll after arming. Its actual item filter has already lost the removed original. The original target predicate comes after the list-size test, so LIVE_TARGET captured=false/capture_attempted=false is expected here; it is not evidence that the NPC had no target. The target setter observer recorded2001 calls, including2 null arguments, with32 stack requests and1967 uncaptured setter details under its separate budget.

The damage observer recorded3999 combat contexts,95 actual execute entries/returns, all95 true;187 original hurt/base calls,170 true,187 incoming callbacks,170 Post callbacks, no GodDominion refusals and no capture omissions/errors. The positive Post scalar sum4375.662617683411 is accepted damage reported by the event API, not a measured aggregate health change. The first retained hurt is to slrdungeons:first_draft at body2388, after item pickup; the last is slrdungeons:unnamed_thing at body6336 with original hurt=false and no associated Post. These records show continuing ordinary combat, not why a particular refusal occurred and not a live-target blockage of a collect invocation that never happened.

Phase0 records3999 missing_core_lot returns, zero portal-query and movement-wait returns. The inventory-zero, original-custody and later-return assertions after a real lot are unreached. They must not be reported as independently passed or directly failed.

## Why the outboard edit was insufficient

The changed fixture filters only existing authored pre-melee pairs by a positive horizontal dot product, then chooses the nearest prior-player candidate. It preserves the original candidate coordinates, room/collision/reach/admission checks and native attack. That construction-time orientation does not hold the generated boss, later native body, or physical item at that geometry.

The first phase0 observation has item/body[4010.7913618531006,97.3782,4169.755474029556] and player[4008.6964905166624,97.75,4167.883990516662]. At the last observation the removed item remains[4009.392432482529,97,4168.698677298917], while the first/last player coordinates are identical. Their horizontal separation falls from2.8090810695 to1.0714708456; the item's endpoint displacement is1.7532320764. These are arithmetic on retained coordinates, not a full movement path, native pickup envelope, or causal attribution for the motion.

The fixture does not move the participant in the missing-lot branch. Its existing moveWithinOriginalParty is not ordinary walking: it calls player connection.teleport through super.move, stops/teleports the NPC, and clears velocity. Calling it after death would add a forced pose and is not an acceptable substitute for the missing motion evidence. Tightening the outboard filter or choosing a larger arbitrary separation would also not establish behavior under actual item motion.

Production creation constructs an ordinary ItemEntity at the dead boss position plus0.2Y, sets the default pickup delay, and attaches custom NPC provenance. The inspected creation path has no physical pickup reservation. The escrow/discovery gates authenticate later original NPC ownership; possession by the player does not authenticate the NPC lot or awakening. No production-exclusive physical player pickup policy was established by these sources.

## Comparison and next evidence boundary

Earlier fdd40 separately proved player pickup at item433/body3227, after one collect returnfalse on the pickup-delay guard and a later live-target predicate. Current67576 instead proves pickup at item10 before any recorded collect invocation. Different original item/player/body identities and distinct event timelines are retained; this current result is not transferred into olddb6, whose tick10 removal lacked a direct recipient event.

The concrete unresolved fact is how the original item moves from its early stage5 position into this player's pickup encounter before the first escrow poll, including the actual native motion/push/collision/readiness rules. The existing first/latest phase0 observations and Pre callbacks do not record its earlier complete motion or velocity history. Full ItemEntity and Player implementation bodies are absent from the previously recovered31-member source set; the exact public pickup patch is available. A separate fixed retained-copy reader is being prepared by the native peer to recover contemporary pinned-version source, explicitly without claiming historical whole-archive identity.

No behavior change is authored here. The next supported step is to read those exact motion/pickup bodies and determine whether a bounded passive item-motion observation is needed. Preserve actual actors, native damage/AI, default delay, item identity/count,20-tick escrow cadence,4,000-tick bound, native guards and existing custody assertions. No forced post-death position, pickup-event cancellation, reservation mutation, forced collection, culling, immunity or arbitrary geometry tightening is supported by this analysis.
