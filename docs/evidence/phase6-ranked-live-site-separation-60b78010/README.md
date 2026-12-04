# Ranked live native trial site separation

This is a two-file client-fixture correction based on source `60b78010071ae6f75c6512a1f1bd585a65ec01c9` / tree `c9b2092aae05b4c22f5d0caa22320a3fa021fbbb`. The source is frozen and independently reviewed. Compilation and a complete native client run are still required. No source ref is changed by this handoff.

## Actual problem and evidence boundary

The original c278 client run refused the live S site at `(6144,96,4096)` because its selected snapshot envelope contained a live chest at `(6153,97,4122)`. Earlier original records from that same run placed the automatic SS shrine at inclusive bounds `(6145,96,4114)` to `(6161,104,4130)`. The refused chest is at local `(8,1,8)`, matching the chest coordinate in the pinned shrine resource. A particular chest placement callback and its rotation were not recorded.

The pinned native gate allocator uses the `sololeveling:gates` namespace. The live fixture uses the physical dimension key. A lease in the latter map does not establish physical vacancy against the former map: equal slot numbers produce equal coordinates. The prior direct-generation fixtures' own lease reservations are not proved lost or incorrectly released.

The current registry after the two real save/reconnects was not captured. Native instance retirement can remove metadata while leaving generated geometry. This correction therefore does not assume those earlier records survive the reconnects. The actual diagnosis, original line selection, native bytecode, structure NBT and limitations are preserved separately under `../phase6-ranked-s-overlap-c2783825/` (handoff `ba21bd77fb0aecc680a579b1bb04e925dddf5455`). The complete original client bundle is independently retained by handoff `3cdf203b3c45d9c8ffc990c00ff5b371b78a5fbe`.

## What changes

`NativeExpansionOutcropClientProbe` retains immutable dimension/instance/minimum/maximum room values while its original automatic SS, NATIONAL and GOD fixtures already inspect those exact rooms. The first SS fixture initializes this run's cache. Reads require the same normalized saved-world root, smoke-world name and overworld seed, and all three captured ranks. The value key survives the existing two server-object replacements; no old server, player, level or room object is retained. The random run UUID is a local fixture token, not independent native provenance. At most 256 room records are retained.

`NativeOreTrialLiveProbe` combines those retained values with the current native registry's same-dimension room bounds, capped at 512 records. It makes at most 16 ordinary native claims. Each candidate is rejected if the original inclusive snapshot/restoration envelope—site minus two through site plus layout size plus one—intersects an excluded room. Rejected leases remain held so the allocator cannot immediately offer the same lowest slot again. Only the selected candidate reaches the original chunk warmup and prior-block snapshot. Cleanup releases the exact UUIDs recorded for this fixture's claims. Rejected sites never enter its restoration ownership.

The complete original c278 failure observer, no-block-entity refusal, chosen-site warmup, generator call, native participant/encounter checks, mining/combat/portal behavior, actor identities and deadlines remain unchanged. No rejected geometry is cleared, restored, generated into or loaded by this selection. The change does not assert universal vacancy outside the known room footprints; the original selected-site guard remains mandatory.

## Exact validation and files

- `candidate.patch`: complete two-file delta from the exact 60b source, including the unchanged previously reviewed 9e failure observer.
- `authored-after-observer.patch`: only the new two-file separation delta after 9e.
- `source-manifest.json`: exact source hashes and both baseline identities.
- `check_candidate.py` and `source-and-controls-review.json`: exact baseline tree binding, all 11/10 hunks applied and reversed without fuzz, unchanged source blocks, and 13 bounded Python controls. These cover the actual shrine overlap, inclusive edges, disjoint/different-dimension cases, retained records after registry omission, finite claim progression, selected-only warmup and own-lease release. Allocator scenarios are explicit models, not a later measured allocator dump.
- `verify_native_api.py`, `pure_class_reader.py` and `native-api-binding.json`: actual pinned SLR JAR, three class members, nine public method descriptors/flags and three pinned NeoForge source members. No Java class was loaded or executed. The native SavedData accessor may initialize/read SavedData; it does not request chunks and is not described as a scalar-only accessor.
- `client-peer-review.json`: independent exact-source review `d0413ef51bf27f7ceda3726c26d1a57e8f53eab0`, with byte reversal, API/flow review and independent geometry controls.

The full canonical client job remains the qualification boundary. Static byte checks and Python controls do not constitute Java compilation, native acceptance, or proof of every past registry/cleanup event.
