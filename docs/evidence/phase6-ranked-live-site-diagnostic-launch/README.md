# Ranked live site diagnostic

This separate diagnostic adds a failure-only held-block-entity snapshot to the original full rendered-client workflow. Its base is60b78010071ae6f75c6512a1f1bd585a65ec01c9, treec9b2092aae05b4c22f5d0caa22320a3fa021fbbb. The original current client failed at ranked live S begin because getBlockEntity(pos)==null was false. Its original site/type were not recorded; no cause is claimed.

The exact one-file source is9e542ff174fd0bc09107f6556adf427d44ec3901, patchfb9ab33de73fa8ecd1a3c0cd0ede8f7a1174a300. It preserves the single lookup, null predicate, original assertion/message, site selection, preparation, geometry, actors, clocks and cleanup. Snapshot limits are8192 UTF8 bytes and512 bytes per JSON line. Failure facts survive through the existing result.json phase6_live_ore_trial.site_block_entity_refusal field.

The dedicated push branch isdiagnostic/phase6-ranked-live-site-20261204. The new wrapper677ebceae80385acde6c9f819f812fb78e8fcf39 differs from canonical client.yml4008ed238e8c46c01826d52243b318f09c5c1ed2 only in its display name and exact branch trigger. Permissions and the complete original jobs block are byte-identical, including the35-minute job,25-minute native command, current-source success assertion, appearance/history validators and always-run collectors.

This is a genuine changed-source diagnostic, not a rerun of an old job or qualification of60b. Current PR206, main, release and the still-running60b full journey remain untouched. A passing diagnostic will not substitute for any of the21 required final-source gates or the later release and pack activation.
