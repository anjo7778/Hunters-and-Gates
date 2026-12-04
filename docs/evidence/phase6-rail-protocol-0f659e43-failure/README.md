# Native rail protocol diagnostic: preserved failure 0f659e43

The original push run **47310854524**, attempt 1, job **144965520608**, executed exact source **0f659e43d14039fa69ce98bfdcc2752faecd570e** / tree **e6fb5c083fe264e3ea1f6c6e157adfec3a6d5ce3**, sole parent 60b. The original command process exited successfully, but the runtime failed at **Metro transfer leg 1** with the unchanged platform-height assertion. Hosted strict verification failed. Independent replay of the unchanged journey verifier also rejects the original failed status; later image/content predicates do not execute.

## Actual original protocol sequence

The terminal report retains 786 checks and 36 capture keys. The observer retains 3 contexts, 34 calls and 74 events, with zero reported dropped events, dropped contexts or observer errors. It separately counts 628 already-zero native no-op calls. All three contexts share the same armed client object and first observed server object, while retaining their own ticket and leg identity. The Metro ticket intentionally uses the same native body as the earlier return train.

| Original events | Observed fact |
| --- | --- |
|50|The original native position-update timer was armed.|
|51–56|Actual sendUpdate(false), original scheduling and the actual segment consumer executed and returned normally.|
|57–62|The server evaluated the car 0 packet, invoked its existing grouped booked-service rejection, called server disembark, and returned false.|
|63–70|The actual client Exit handler nested original stopRiding. Its return records native vehicle and siding cleared to0.|
|71–74|The subsequent original car −1 dismount segment was sent and permitted. This is dismount permission, not successful boarding.|

The already-selected rejection text is **“Wait at your departure platform for the booked service's open doors.”** In exact `MtrTicketGuard.allowPacket`, that reason covers the compound route-availability, departure-time, platform/readiness/distance, doors, destination and route guard. The original trace does not record which operand failed. A narrower door-timing cause is not asserted.

The observed timer-write→send interval is 1,020,543,239 nanoseconds. These passive timestamps describe this execution and never replace any native or fixture clock. The actual segment-consumer association is retained through its scheduled-call ID, but no wire packet identifier or client/server message bijection is invented.

The two preceding TRAIN contexts retain original car 0 guard returns of true and ordinary later dismounts. Metro retains a distinct ticket, an original car 0 guard return of false and the subsequent Exit/stop. No direct movePlayer-clear event appears in the 74 retained rows. The observed clear is the original stop nested in the Exit handler.

## Controller and evidence limits

Separate original controller observations record selected-door tick 31401, ordinary supported-path input 31403, actual client riding 31535, input request 31536 and actual native-relative movement 31539. The final original authoritative wait row at 31559 still has an empty rider; the platform-height trigger is 31563. Other fleet snapshots, including closed doors at server tick 31519, are not the exact admission operands and are kept separate.

The source-specific observer counter scope begins only when the real disposable actor and selected body are armed. Zero retention drops therefore does not claim a global trace of every native action. Terminal closure, omitted already-zero no-ops and asynchronous scalar snapshots remain explicit. The current required 60b source stays 19 passing jobs and 2 failures; this diagnostic does not replace its failed acceptance or prove the cause of older runs.

## Original custody

Artifact **15831965309** is exactly **12,963,479 bytes**, SHA256 **df88aa988991702ffd66c954f700e461f567bc3f1ec65de74e08d970720d4c0c**. All 38 members were read, safely extracted and CRC/hash verified:36 PNGs plus the original result and bounded diagnostic log. The original ZIP is retained locally and in its source-bound Actions artifact; this compact Git bundle does not include the PNGs or claim successful frame acceptance.

The complete original report, bounded diagnostic log and once-fetched full hosted log are preserved as lossless gzip streams with decoded and compressed byte identities. Exact checkout/runtime/strict excerpts, full archive manifest, original API metadata, source hashes, unchanged strict failure replay and separately labelled protocol/controller analysis accompany them. All 51 selected source/verifier/import/assets/wrapper files were freshly hashed against the complete diagnostic Git tree. Compiled runtime classes were not reinspected locally.

No native rerun, second original log request, source/index/ref/world mutation, authority re-query, packet replay, timing waiver, release or activation occurred in this review.
