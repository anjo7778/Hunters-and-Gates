# Sanctuary signature availability correction — exact diagnostic 10b5bd0c

This bundle records focused qualification of `10b5bd0ca051075a0f93ffaab512216e3e5e438f` (tree `7dc6e1f22b8a2721f1ed77666bf4b79f5f312d11`) in [run 47184678426](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47184678426). It preserves the earlier failed native fixtures and the successful client replays on their own exact source revisions. It does not certify the combined Phase 6 tree, a release, Windows coverage for this component, or human visual acceptance.

## Current result

The Society and without-Society native jobs each passed exactly the two selected original Sanctuary cases, with no missing, duplicate, skipped, failed, or unexpected cases. An independent reader reproduced the strict XML result, compared all nine source hashes with immutable Git bytes, and checked that the eleven recorded compiled hashes agree between profiles by class name. See [native/README.md](native/README.md), [native/source-binding.json](native/source-binding.json), and [native/manifest.json](native/manifest.json).

The unchanged full rendered client job 144533237304 also passed on this exact source. Its original archive contains 447 members and independently passes all three verifier functions with 3,528 checks and 400 screenshots. The original-owner reconnect and vault custody checks completed. Direct agent inspection of the three selected PNGs shows the Sanctuary residence after both reconnect paths and the reopened System Vault with the worn sword visible in its first slot. Native welcome/story/chat/HUD overlays substantially occlude the scene. Pixels do not prove the item serial or owner identity; native receipts supply those checks. This is not human visual or gameplay signoff. See [client/independent-client-verification.json](client/independent-client-verification.json), [client/result.json](client/result.json), and the selected original reconnect frames in [client/](client/).

## Production behavior and source boundary

`SanctuaryLayout` distinguishes a complete match, unavailable chunks, and a loaded mismatch. It reads only already-loaded chunks and their block states. It scans past unavailable regions so any observed wrong owner marker wins. The existing `signatureMatches` facade remains true only for a complete match.

`PrivateSanctuary` retains the original native System, level, owner, SavedData and exact return-checkpoint authorization. Every nonmatching signature closes facilities. An unavailable signature alone no longer causes an emergency exit; genuine loaded mismatches still use the original 40-tick poll. The original safe and unsafe out-of-plot recovery paths remain reachable. There is no new grace timer, deadline, chunk ticket, or forced chunk acquisition, and no custody or progression policy change.

The two production blobs are identical in v1, v2 and v3. [source-port-map.json](source-port-map.json) lists the exact five-file canonical patch. The branch-only diagnostic workflow and read-only reconnect observer are outside that port.

## What the native controls prove

The controlled fixture uses real native owners, allocated plots and actual FULL chunks. It establishes that exactly three of four signature chunks are absent before and after observation. It exercises due-poll retention on unavailable data, exact return checkpoint and original vault/inventory conservation, denied physical facility entry, five missing or foreign authority cases, a late loaded wrong marker that must dominate earlier absent regions, and both original out-of-plot recovery paths.

These synchronous component cases deliberately invoke the real Post handler at selected modulo phases; they do not claim natural tick timing or reconnect coverage. Unavailable data is tested for admission denial and due-poll retention. Existing live gallery and movement facilities are retired with a loaded mismatch, not with an actual live-session chunk unload.

The v3 gallery checks retain the exact three objects created by the production service. They require genuine native UUID and section admission, distinct live body identities, and world-query results that agree with the actual native section accessibility. Both original logs record three service bodies, zero queried bodies, and three HIDDEN sections. The collector scrubbed their UUIDs to `[UUID]`; distinct identity comes from the native assertions, not reconstructed log values. Closure must remove the same original bodies and their UUID registrations. There is no simulated section promotion or ticking.

## Earlier failures remain failures

In v1 (`96c10f1a`, run 47178919826), both native profiles failed their exact-one-FULL-chunk assertion after the fixture moved an added server entity across station chunks. The pinned native `Entity.setPosRaw` implementation acquires an added entity's destination chunk. V2 gave each station its own genuine owner and already-loaded station chunk. [native/prior-v1-failure/](native/prior-v1-failure/) retains the two original failures and the bounded pinned-source excerpt.

In v2 (`8f5c572f`, run 47181320004), both profiles reached a later compound gallery/course assertion and failed. The old compound message did not identify its failed predicate. V3 split the course assertions and checked production-owned gallery bodies against actual native section accessibility. The v3 HIDDEN-section observations explain the controlled setup's query behavior; the earlier compound predicate remains unobserved. [native/prior-v2-failure/](native/prior-v2-failure/) retains both original failures.

The unchanged full client workflow passed on both v1 and v2, each with 3,528 checks, 400 screenshots and all three strict verifiers. Their exact reports, selected reconnect/vault frames, original hosted logs, original logged observer JSON, archive inventories and derived independent reviews are in [prior-client-v1/](prior-client-v1/) and [prior-client-v2/](prior-client-v2/).

## Reconnect observation limits

The earlier [a009 read-only observation](../phase6-sanctuary-rejoin-a009c70b/README.md) showed a valid original owner with zero loaded signature chunks at tick 1, one at ticks 2–3, and all four by tick 4. Its first scheduled guard poll was tick 5. V1 and v2 likewise observed an unavailable window and subsequent complete matching markers, with their first scheduled polls after availability. V3 observed body 1950 with zero loaded chunks at tick 1, one at ticks 2–3, and all four matching by tick 4. Its first scheduled poll was tick 10, so this natural replay does not claim an unavailable signature at a due poll. The controlled native case supplies that coverage. These are Pre-event snapshots. They do not identify the actual Post branch in the original failed f918 run, whose inferred first poll was tick 3.

Original XML, JSON, log and PNG bytes remain distinct from derived analysis. Archive hashes and source-specific bindings are recorded in the receipts. Full client archives contain all 447 original members; this compact Git bundle retains their inventories and selected original evidence. No previous failure is reclassified as a pass.
