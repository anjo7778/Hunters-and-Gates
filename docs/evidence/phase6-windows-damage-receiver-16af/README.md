# Windows damage observer: actual startup failure and receiver correction

The original diagnostic `16af375c51062c35db8e1d863e33569da824efc5` failed. Run 47454816259, job 145465493880, attempt 1 reached a Mixin application failure before NPC gameplay. The complete original log was acquired once by root, saved with its BOM, and independently rehashed from Git; custody remains `b669c80ce1e54a5f8f4da21e11d5183760ff94f9`.

## Actual evidence

At original lines 1264–1265, MixinExtras rejects `Monster` at handler argument 0 and explicitly requires `DungeonMobEntity`. The server reports failure to start at line 1512. Gradle later reports process success, but the unchanged strict NPC verifier fails at line 1581 with `Missing or linked original evidence: gametest-results.xml`. The native NPC fixture did not reach gameplay. No `HG_NPC_CORE_`, `HG_NPC_AEGIS`, or `HG_GOD_ACQUISITION` prefix occurs anywhere in the preserved original. There is no actual observer JSON to interpret as target, attack, newDamage, health, or custody evidence.

The separate later workshop qualification reports nine passing unit cases and 55 passing native cases, with release acceptance explicitly false. It does not override the NPC verifier failure. The exact line and UTF-8 byte slices are retained in `original-literal-evidence.json`; CR/LF, timestamps, control bytes, and any BOM are unchanged.

## Minimal diagnostic correction

The only source change is the receiver parameter of `huntersgates$observeBaseHurt`:

`Monster receiver` becomes `DungeonMobEntity receiver`.

The corrected source is `5a8edbf6afb883758439fd82180f24b4938ef502`; the one-hunk patch is `bf39458276b506780cb419ef6d68128b0709629e`. The whole source differs by nine bytes. The invocation target remains `Monster.hurt`, and original argument forwarding, return value, finally/exception flow, every other wrapper, and all imports remain byte-identical. NPC actors, damage, health, funds, custody, geometry, limits, clocks, and acceptance are unchanged.

The saved complete native javap `c48795b91ae36dc307f2dc1285c16fb3746b7f61` shows `invokespecial Monster.hurt` at offset 77 with the live receiver `DungeonMobEntity`. The actual runtime signature error, not a guessed generic-owner rule, identifies this correction. The complete relevant method and its source identity are retained in `source-binding.json`.

Independent source peer `7a46d04f912aaec04b56fa147cc553c6f8767b8f` clears this narrow correction while preserving hosted Mixin application as pending. It supersedes only the earlier receiver-type clearance, not unrelated preserved call-flow findings.

## Complete Windows job preservation

Root's distinct wrapper `d26f6befd9c3ec1f8780bd029acc78f83961836c` changes only display name, push branch, and concurrency metadata from `cfb61960927ffe2abf0fef040e6a79d7929685e1`. The complete 8,658-byte jobs block is exact, including all 13 declared steps, both observation properties, resource options, original commands, strict gates, collector, workshop checks, and 40-minute limit. Independent wrapper peer `a575f3364e06c6b13c2a9274090f8f36085a3ec3` and the full reversible checker/proof are included.

## Scope and pending facts

These are immutable review inputs; this package creates no ref, launch, source merge, or release. No original endpoint, native game, JVM, compiler, or Mixin application was invoked during this review. Successful application of the corrected diagnostic and any subsequent genuine combat/custody result remain unmeasured. Earlier real gameplay failures remain retained with their original meanings. Root owns complete-tree verification, branch creation, and future original acquisition.
