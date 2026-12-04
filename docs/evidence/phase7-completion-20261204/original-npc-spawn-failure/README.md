# Original NPC-first Aegis spawn-check failure

This directory preserves the original separate NPC acquisition failure from [run 47415885324, main job 145331343795](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47415885324/job/145331343795). The published head was `bc1e157a9327c97eef1dd521f00c843641f3f33e`; the tested PR merge was `57bed37be591f5225d4d9ea7cec99818d047a400`. Both have tree `8e9f47892725e94642ad793888520031993d95a1`.

## Exact result and unresolved cause

The main native XML passed **1,025/1,025 tests**, including all 16 paid worn Fighter/Tanker melee cases. The separate genuine God acquisition passed **1/1** in its own fresh native instance. The separate NPC-first Aegis acquisition then failed **1/1**, before generating acquisition, funded-escrow, restored-escrow, or ledger receipts. The main job also passed 975 ordinary unit tests.

The NPC failure is the shared God fixture's initial-boss assertion at `NativeSocietyGodAcquisitionGameTests.java:442–448`, called by `NativeSocietyNpcAegisAcquisitionGameTests.java:123`:

> The untouched native spawn carries its original instance/encounter/marker provenance and full health

That assertion checks eight conditions: membership in the captured original native boss set, the runtime-spawn tag, three instance/encounter/marker tag matches, position inside the lair, alive state, and health equal to maximum health. **The original log does not record the individual operands. The failing condition and its cause remain unknown.** These files do not establish boss damage, encounter corruption, or a timing cause.

The last progress sample at `21:02:37.336 UTC` is stage 2 with `boss=none`, zero attacks/hits/damage, and eight helpers. Its health value `615.92706` belongs to `raidBody`, the NPC, not the boss. Unloaded-admission negative controls report success at `21:02:38.699 UTC`; the spawn assertion fails at `21:02:38.990 UTC`.

## Runtime comparison

The failing main NPC manifest declares `pack-no-cities-no-transport-society-no-tacz`. The same source tree's passing Linux and Windows preflight NPC results declare `pack-cities-transport-society-no-tacz`, each with exactly one successful genuine acquisition. The ordinary God acquisition also passed in the main job's runtime profile. This comparison records different required runtime profiles; it does not identify the failing assertion operand or prove causation.

## Preserved originals

`receipt.json` maps every bundled evidence file to its original artifact member, byte count, SHA-256, and any lossless gzip wrapper. The NPC XML, original diagnostics, fresh-world marker, complete retained scrubbed log, and full NPC source manifest are preserved. The main native XML and God native XML/result are also included, together with the two passing preflight NPC result files. The larger passing preflight/God source manifests remain in their identified original artifacts; their original result files retain the manifest hashes.

The compressed files decode to the exact original member bytes. The log is the **CI-provided scrubbed diagnostic log**, not an unsanitized runner log; its original diagnostics report no omitted overlong lines. `artifact-metadata.json` retains the failing and comparative artifact metadata. Each downloaded artifact ZIP matched GitHub's published SHA-256. The separate GitHub runner-log download returned `Transport closed`.

This is preserved failure evidence, not a passing NPC acquisition receipt, a corrected-fixture result, or rendered transport acceptance.
