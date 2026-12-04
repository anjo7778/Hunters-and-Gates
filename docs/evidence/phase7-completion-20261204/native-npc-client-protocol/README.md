# Native NPC client protocol and acquisition replay — 2026-12-04

The fresh NPC acquisition passed locally after its fixture client began answering actual native keep-alive challenges. The successful run exercised one challenge through the original inbound connection, completed the full acquisition, and exited normally. The earlier local failure and the separate hosted initial-spawn failure remain distinct evidence.

## Observed outcomes

| Run | Actual outcome | What it establishes |
| --- | --- | --- |
| Hosted `bc1e157` NPC case | Failed the combined eight-part original boss assertion. Its artifact did not retain the individual operands. | The historical failing operand is unknown. See the sibling `original-npc-spawn-failure` evidence. |
| Local replay 1 | All eight spawn operands passed. The original native connection timed out after combat; native logout retired the original helper, and the unchanged connected-player assertion failed. Process exit 1, normal world save and shutdown. | This is a separate, observed client protocol omission. It does not explain the hosted spawn failure. |
| Local replay 2 | All eight spawn operands passed. One actual challenge was answered through the original native inbound pipeline; the full NPC acquisition passed. Process exit 0, normal world save and shutdown. | The protocol response was exercised and the complete original acquisition requirements passed locally. |

Both local runs used the originally failed ordinary runtime profile, `pack-no-cities-no-transport-society-no-tacz`, on base commit `90353711581da75f00e1190e3e03165cd63b75fd` with the precisely recorded uncommitted fixture changes. Both used the original 240-second fixture, 16,000-tick test limit and 20-minute process cap. The positive native case took 30.564 seconds; the XML suite took 44.097 seconds, and Gradle completed in 100 seconds. These are different measured scopes.

## Narrow fixture change

`TestHunters.respondToNativeKeepAlives()` is explicitly called only by the shared God acquisition fixture, immediately after the existing live registered-player/connection assertion. It removes only actual `ClientboundKeepAlivePacket` challenges from that fixture's outbound queue and sends matching `ServerboundKeepAlivePacket` responses through the original `EmbeddedChannel.writeInbound` pipeline. Other outbound packets and protocol-configuration objects retain their original queue order.

The original native connection, listener validation, challenge state, timeouts and logout behavior remain in control. The fixture does not synthesize a challenge, set keep-alive fields, disable a timeout, replace the listener, or insert a delay. The responder requires the actual live native listener and fails if the response is unhandled, the connection closes, or the listener changes.

Replay 2 observed challenge `6760228` and response `6760228` at world tick `812`. The native listener consumed the response (`unhandled_inbound=false`), remained the same listener and stayed connected. Both the positive acquisition evidence and the separately written diagnostic contain this exact exchange. Zero-challenge runs are explicitly reported as `exercised=false`; they do not demonstrate the protocol path.

## Preserved acquisition requirements

The original eight-part spawn assertion is byte-identical to the failed hosted source. Its SHA-256 is `d069ef6f26d44786fe099590160a1d803d407e193340b610d45d4dc299e92cd1`. The added observation records each operand and bounded native join/damage history immediately before that assertion. It does not change the original body, tags, health, position, AI, clocks or counters. Diagnostic write failures are caught so they cannot replace the original test outcome. History trimming preserves the current assertion operands.

Replay 2 completed the real boss death and original core pickup, native helper return, exact funded 20-gold frame purchase, full compressed native state reloads, NPC first ownership and actual ward use, native resale, final player transfer, saved unique lineage, cooldown checks and original-event replay refusals. The receipt records 107 NPC attacks, 88 native damage hits, one death and one drop, with 2,975 elapsed gameplay ticks. Both complete native checkpoints preserved 2,819 original profiles and stayed within the existing 8-MiB compressed/64-MiB NBT limits. The original movement, combat, inventory, ownership and post-discovery guards remain unchanged.

Replay 1's stage-5 wait was interrupted by its observed timeout. Replay 2 completed pickup and return within the original bounds; no separate stage-5 defect was reproduced or repaired. Neither local run reproduced the hosted initial-spawn failure, so the new spawn diagnostics remain useful for the exact-commit CI rerun.

## Retained evidence and verification scope

`receipt.json` binds both results, exact source and compiled class hashes, compressed-original hashes, file sizes and commands. The two XML files retain failure and pass status. Both full native logs and complete source manifests are compressed without truncation. The source patches are relative to the recorded base commit; replay 1 contained passive initial-spawn observations, and replay 2 additionally contains bounded-history retention, the protocol responder and receipt wiring. These observational differences are recorded, rather than described as an identical-source comparison.

The existing `verify_npc_aegis_acquisition.verify_run` function passed against the live source root after replay 2. It checked every original source/class manifest, custody, checkpoint and saved-byte requirement. This was an uncommitted local run: the command-line verifier's clean exact-commit gate is still required in CI and is not claimed here. The complete original worlds and native binary checkpoints remain at the scratch locations recorded in `receipt.json`; this compact repository record contains their original verified hashes and logs.

The passing replay is focused native evidence. It does not substitute for the final accepted source's complete CI, Windows workshop delivery, immutable release publication or pack activation gates.
