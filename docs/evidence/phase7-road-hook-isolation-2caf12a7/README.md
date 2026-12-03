# Separate local road-hook fixture validation at 2caf12a7

**This is later local validation, not a replacement for the original failed hosted native-modern result.**

## Exact source boundaries

| Boundary | Commit | Tree | Evidence |
| --- | --- | --- | --- |
| Original hosted source | `159160a3edd2928cfd28da425a2a2082cf5001e0` | `f610952e87e2af6e55ecf41988c20bccd7c112f1` | Native-modern job 144234939917 crashed without final XML; original artifact/log retained under `../phase7-canonical-159160a3/native-modern/`. |
| Initial six-path test-only isolation | `7f6068169e476e0b16d19682658c8e569bf31b07` | `02d69269109ac0bc96c5fef1534aabba2e230352` | Compilation and independent static review; no native pass claimed at this intermediate source. |
| Follow-up synchronous fixture migration | `2caf12a744ab891aab7a2576066dbac01281c2d9` | `341282e043c5b89c8b7d851ba66d012cd2a64a37` | Compilation, independent review, then one fresh unfiltered full-modern native run: **746/746**, zero failures/errors/skips, exit 0. |
| Root local integration of the two reviewed commits | `f8d1d494def48c84264753647eaec6bbb4bd78f6` | `341282e043c5b89c8b7d851ba66d012cd2a64a37` | Independently verified identical immutable tree and empty full diff against the author's tested source. This is a source-equivalence record, not an additional execution. |

The retained patches and final source archive contain only development GameTest Java/resources. Production code, native guards, original fixture assertions, annotations and time budgets are preserved. This evidence directory does not install the copied source files into the implementation.

The two exact source patches and original compile logs are losslessly gzip-compressed. `lossless-artifact-packing.json` records both compressed and original-byte hashes; native whitespace and patch context are preserved unchanged.

`source-and-equivalent-tree-verification.json` records all eleven changed source paths, exact Git blob/SHA256 identities, the final source archive, independently parsed native XML and the equal root-integration tree. Later root edits or a future canonical head are not asserted by this immutable checkpoint.

## Reviewed behavior

The hook fixture formerly wrote a level-wide partial `ModernWorldServer.ACTIVE` state. The correction supplies the same test plans/activation to the exact owning server thread and exact level through a bounded lexical scope. Native target queries still run their original computations and original-map reads. Worker threads cannot inherit the plain `ThreadLocal`; normal and exceptional cleanup remove the scope. The reviewed native hook assertions remain intact, with four additional scope/worker/cleanup assertions in the road test. Five other synchronous service fixtures use activation-only scope without changing their unrelated original state setup.

The independent source reviews record both the useful guarantees and their limits. In particular, not all fixture state is converted to thread-local state, and static review alone does not demonstrate native mixin application or optional-profile safety.

## Actual native execution

`native-source-receipt.json` records the frozen source hashes before launch, the absent fresh-world directory, profile and full command. `native-results/receipt.json` records unchanged source after execution, original XML/log hashes and exit status. The original full suite was unfiltered and ran once, without a retry. The previously crashing isolation batch completed, as did the migrated fixture cases and the landmark case.

The local command used full-pack, city and transport runtime flags, one Gradle worker, an explicit local validation init script, a 1,536 MiB game heap and two active processors. This is **not** the original hosted JVM environment. Exact-source Society absence and rendered acceptance are not supplied by this local run.

Original XML SHA256: `4913849559a04712d5d6f8b5633691fdcb6b4ca63e3adc16e44702c88ec5af58`.

Complete original log SHA256: `c451ece611221818b8f67afb0ccff8120c00cde26e114c085dac0b749034f87d`; losslessly compressed as `native-results/native-run.log.gz`.

The pass is concrete evidence for this corrected test fixture on the recorded profile. It does not make the canonical 159160a3 workflow successful, prove a normal rendered flight, or complete Phase 7 acceptance.
