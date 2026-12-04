# Ranked live ore-trial site refusal observation

This is an unapplied diagnostic candidate against the exact Phase6 source `60b78010071ae6f75c6512a1f1bd585a65ec01c9` / tree `c9b2092aae05b4c22f5d0caa22320a3fa021fbbb`. It changes only `NativeOreTrialLiveProbe.java` in the client-test source set. No native run or compilation is claimed by this preparation.

The original current-source client completed live ranks D, C, B and A, then failed the existing S-site block-entity guard before that rank's generator call. The original report does not identify the claimed S site or the offending block entity. The earlier A rank uses a different native dimension. These facts do not establish the origin or lifecycle of the S block entity.

The candidate retains the single original `getBlockEntity(pos)` result and null predicate. Only after that predicate is false does it copy held-object and already-known fixture scalars. The exact original assertion and message remain in `finally`; original cleanup, site allocation, chunk preparation, geometry, generation, movement and deadlines are unchanged. Removing the two diagnostic hunks reconstructs every byte of original blob `944440972b00657c7397815847ce51a516b1f6c0`.

The snapshot contains rank/dimension/dungeon, exact lease/site/layout/checked position, prior-scan count, exact active-fixture comparison, and the held block entity's type/class/position/removal flag/cached block state. It performs no allocator, NBT, save, additional world or chunk query. Pinned native base getters are direct field reads; the original failure did not record the concrete offending subclass.

The JSON payload is bounded to 8,192 UTF-8 bytes and 512 UTF-8 bytes per line. An observation error or over-bound record becomes an explicit small incomplete snapshot; it cannot turn the guard into success. Existing `RenderedClientSmoke.report` retains the snapshot at `phase6_live_ore_trial.site_block_entity_refusal` in `result.json`, even after the unchanged cleanup. The same bounded JSON is logged as `HG_PHASE6_LIVE_SITE_REFUSAL`. Full job-log retrieval is not required to recover the result field.

## Contents

- `NativeOreTrialLiveProbe.candidate.java` and `candidate.patch`: exact proposed source and two-hunk delta.
- `source-manifest.json`: full source/patch hashes, baseline and output limits.
- `api-and-reversal-review.json` and `native-api-excerpt.txt`: author checks and exact pinned field-getter excerpts.
- `client-peer-review.json`: independently uploaded static review of the exact candidate and complete reversal.

The original source failure remains a failure. This observer is not a site-selection, geometry, cleanup, lifecycle or acceptance correction, and does not establish the cause of any earlier run. Root owns any eventual isolated branch and authentic client execution.
