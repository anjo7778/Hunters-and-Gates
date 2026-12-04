# Fixed original journey evidence inspection

This unlaunched helper reads one already-failed original artifact. It does not run a verifier, collector, JVM, Gradle, Minecraft, or any native task.

The original run is 47375370702, attempt 1, job 145188924073 (`modern-smoke / rendered-journeys`). GitHub records the PR event head as `7bffa218beb0731a061711d7f33fb78bca28f635`; the job's tested source is merge `a4ddbb22b94804cec30a58550c6896834d661e34`, tree `eb93802788290244bbd828dc177cac9c4586bbc6`, with ordered parents `86bfb6838065cc5703cf5fb989d1bc70b76e7c15` and `7bffa218beb0731a061711d7f33fb78bca28f635`.

The fixed artifact is 15872616582, named `huntersgates-modern-journeys-a4ddbb22b94804cec30a58550c6896834d661e34`, exactly 14,331,764 bytes, SHA256 `aa9c2036b80fd3abd507ce15cbe2c2950bb5a3603423ca2a2af2530e76c7fe40`. Its full original ZIP is downloaded once, hash-checked and retained in the helper's always-upload artifact for 90 days. All members receive CRC and content hashes, with complete rehashing after inspection.

Root must review the complete helper tree and create the new branch. The sole parent must be the tested merge. The intended new workflow is `.github/workflows/phase6-7bffa-journey-originals.yml`, branch `diagnostic/phase6-7bffa-journey-originals-20261204`. This author created no ref or run.

## Retained evidence

The helper preserves original `result.json`, `diagnostic-watchdog-modern-smoke.txt`, and losslessly compressed `diagnostic-latest.log.txt`. A separately labelled derivative copies complete `runtime_cost`, `memory`, and `native_waits` values from the original result; it is not a substitute for original report bytes. Collector context retains exact original line ranges and identities.

The reviewed bounds remain 128 MiB compressed ZIP, 16 MiB per member, 512 MiB expanded and 512 members. Portable limits are 2,000,000 bytes for the original result, 128 KiB for watchdog text, 8 MiB for the original collector, 1 MiB for the derived sections, and 4 MiB aggregate emitted payload. Individual or aggregate omissions are explicit. Full original ZIP custody is separate from these portable limits.

The framed writer is unchanged from the reviewed reader: accept a payload only after complete BEGIN/base64/END identity verification. PNG bodies stay in the full artifact and receive no visual acceptance claim.

## Original failure remains

The actual native runtime step failed, strict verification was skipped, and collection/upload succeeded. The complete original hosted log was already retrieved once and saved as `bf31661cfc5ae65da3d185f2aa13e85900d10f92`; this helper never requests it. Inspection completion cannot qualify the source, turn the failed runtime into a pass, or identify an unobserved stall cause.

The frozen source and workflow were checked by literal full forward/reverse substitutions and exact embedding in V8. No Python or YAML execution, original artifact transfer, or native work occurred during authoring. The pending independent peer and root's eventual tree/launch review remain separate.
