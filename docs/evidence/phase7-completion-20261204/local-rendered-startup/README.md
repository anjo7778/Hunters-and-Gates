# Local rendered startup diagnostics — 2026-12-04

**None of these local attempts supplies gameplay acceptance.** The two coastal
clients stopped during startup with Java exit 137. Their original result files
still say `running` / `startup`, with zero active server ticks, zero explicit
chunk requests, no world facts and no screenshots. The unchanged strict coastal
verifier rejected both results. The exit-137 mechanism is unproven; these records
do not establish an OOM diagnosis or a gameplay defect.

## Exact source and outcomes

| Attempt | Source / tree | Environment and observed outcome |
|---|---|---|
| `coastal-8192m` | `47ddf7f054d64a4809f417082ce95631ba898459` / `caa03e813bd27b2941aa07d634740104fb8dead7` | Canonical coastal parameters; client heap 8192 MiB, Gradle heap 1536 MiB. Child Java exited 137 after 158.997 seconds; Gradle exited 1. |
| `coastal-3072m` | Same `47ddf7f` commit and `caa03e8` tree | One explicitly authorized environment-sized diagnostic: client heap 3072 MiB and Gradle heap 768 MiB. Child Java exited 137 after 100.080 seconds; Gradle exited 1. This smaller-heap run is not canonical 8192 MiB CI acceptance. |
| `road-8192m` | `bc1e157a9327c97eef1dd521f00c843641f3f33e` / `8e9f47892725e94642ad793888520031993d95a1` | Earlier seed-24 complete-journey attempt; client heap 8192 MiB. Child Java exited 137 during mod loading before world creation. A native test was also active, but no causal attribution was established. |
| `road-cancelled` | Same `bc1e157` commit and `8e9f478` tree | Explicitly cancelled during Gradle startup to reserve the local client slot. Process exit 130; no new world/gameplay/result was produced. This is a cancellation, not a fixture failure. |

All source checkouts were unchanged for these attempts. The earlier road source
is distinct from the later coastal source. The saved launch/setup receipts retain
the exact source boundary and process parameters for each attempt.

## Preserved coastal limits and verification

Both coastal attempts retained seed 70, 8 countries, country size 4096,
3 regionals, all original mods, the native-clock pause probe, the 35-minute
process deadline, the 45-minute fixture total, every 240-second step guard,
and all original input, gameplay, assertion and AIR bounds. Each client ran
alone under its own authenticated Xvfb display with verified llvmpipe OpenGL 4.5.
No second native or graphical test ran concurrently with either coastal attempt.

The exact command is in each `launch.json`. In both attempts the original
`tools/verify_modern_ferry.py` command, including expected source, seed, country
configuration and `--require-clock-pause`, exited 1 with:

> The exact coastal-ferry run did not pass.

Its command receipt and complete output are preserved as `verifier.json` and
`verifier.log`. The original `tools/verify_modern_smoke.py --collect-only`
collector exited 0; that diagnostic collection does not certify a passing run.
The `result.json` files are unchanged original client output; no terminal status,
screenshot or success fact was inserted after the process died.

## Memory observations and their limit

The canonical coastal attempt's last GC entry retained 900 MiB while committed
heap grew from 1728 MiB to 4316 MiB. It had no Java `OutOfMemoryError` or JVM crash
report. The smaller-heap diagnostic recorded process RSS and host memory every
10 seconds: its final sample at 94.535 seconds showed client RSS 3,476,928 KiB,
Gradle daemon RSS 434,768 KiB and host available memory 1,093,924 KiB. Its last GC
entry retained 1191 MiB with 1994 MiB committed. RSS samples may miss peaks and
include more than Java heap; these measurements do not identify who killed the
process.

The environment exposed approximately 9.76 GiB total RAM and no swap. Kernel OOM
counters were unavailable, `dmesg` was denied and the journal contained no kernel
records. Both isolated coastal attempts reproduced exit 137 without another JVM
test, so concurrent native testing was not necessary for the observed startup
failure. No further local client retries were made after the smaller-heap attempt.

## Files and provenance

Each coastal directory contains original launch/outcome/verification receipts,
the original result, a gzip of the complete Gradle log, and a gzip of its GC log.
The smaller-heap directory also contains the complete compressed memory sampler.
The canonical directory retains the post-exit memory diagnostic. The earlier road
directories contain their original setup/outcome receipts where produced and
complete compressed Gradle logs; neither produced a gameplay result to include.
No world regions, large configuration trees or runtime caches are bundled.

`manifest.json` records every preserved original's path, byte count and SHA256,
plus the stored file's size, SHA256 and encoding. Every compressed file was
round-trip checked against its original bytes. `SHA256SUMS` covers all bundled
files except itself, including the README and manifest.

**Canonical hosted acceptance on the final combined source remains required.**
These local startup diagnostics establish neither the ferry exploration repair
nor any taxi, boarding, travel, clock-pause or save/reopen gameplay pass, and they
do not qualify Phase 7 for merge, publication or activation.
