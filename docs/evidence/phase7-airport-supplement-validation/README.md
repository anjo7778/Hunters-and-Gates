# Airport supplemental capture: image still unverified

**Client compilation passed. Neither local partial native attempt produced an
airport image. The actual supplemental view remains unverified.** All eight
original facility frames, their original poses, and their native readiness
requirements remain mandatory, together with the new supplemental airport frame.

The original PR193 [airport image](../phase7-pr193-normal-initial/facility-visual-review/original/airport.png)
has foreground terrain occlusion. The additive fixture preserves that original
capture and adds a deterministic camera inside the airport footprint. Cached
camera clearance and completed native section meshes do not themselves prove
that the resulting image is readable. Direct review of a newly produced native
supplemental PNG is still required.

## Recorded outcomes

| Evidence | Source | Actual result |
| --- | --- | --- |
| Focused Python evidence controls | `cf5ec79653138246e6d038dc8657ce0bc2c2a806` | 20 tests passed; synthetic verifier controls only |
| Client-test compilation | `cf5ec79653138246e6d038dc8657ce0bc2c2a806` | Gradle exit 0, successful compilation |
| First partial native attempt | `cf5ec79653138246e6d038dc8657ce0bc2c2a806` / tree `e32cfb8868ec33a22e91f79ef67bed7b5f9ec892` | Process exited before target after 38.820 seconds; Gradle wrapper exit 1; original log reports Java exit 137 |
| Client compilation and official standalone preparation | `71c206a60da3aad9977003b25ad477bd44f8ab1c` | Exit 0; compilation and requested preparation tasks succeeded |
| Second partial native attempt | `71c206a60da3aad9977003b25ad477bd44f8ab1c` / tree `17b6f18274b1fca1d4ea610c63195d7b175bb4d5` | Process exited before target after 34.183 seconds; observed outer wrapper status 247 |

Each unchanged original ZIP contains only `result.json`. Both reports retain
`status=running`, `current_step=startup`, no error recorded by the fixture,
zero completed checks, an empty screenshot map, and an empty world record.
These are incomplete startup reports, not successful or completed fixture
results. Neither attempt supplies a PNG or a successful airport readiness
observation.

The first attempt retained the original 75-minute full-fixture limit. The second
used the subsequently approved 120-minute full-fixture limit. Both local
supervisors had an owned **20-minute diagnostic process cap** and intended to
retain the original airport, its supplement, and the following penthouse
capture. Neither reached that cap or the target-capture stop condition; the
recorded reason is `process_exited_before_target`.

## Standalone launch and limits of attribution

The approved local profile used a **3 GiB game heap** (`3072 MiB`), four game
processors, seed 24, the full/city/transport runtime, and a 1280-by-720 window.
The original logs identify Minecraft 1.21.1, NeoForge 21.1.259, and Eclipse
Adoptium Java 21.0.13.1. The referenced toolchain is
`jdk-21.0.13.1+2`.

For the second attempt, the successful preparation invoked
`compileClientTestJava`, `prepareModernSmokeEnvironment`,
`prepareModernClientSmokeRun`, and `createModernClientSmokeLaunchScript`.
The standalone command then used the official ModDev classpath, VM, and program
argument files through `net.neoforged.devlaunch.Main`, under the existing Xvfb
wrapper. The native process was launched separately from the completed Gradle
preparation process.

The copied generated argument files in `launch-support/moddev-post-run/` are
**post-run snapshots of the currently readable files**. The original launch
records did not record their content hashes at launch time. Their present
hashes therefore establish retained bytes, not historical byte authentication
of the files at process start.

For the standalone attempt, **247 is the recorded wrapper status**. No separate
raw Java return code was captured. The preserved supervisor and Xvfb wrapper
sources explain where that status was obtained, but do not establish its
underlying cause. Neither the first attempt's reported Java exit 137 nor the
second attempt's wrapper status 247 proves an out-of-memory cause. No such
diagnosis is claimed here.

## Contents and retention checks

- `attempt-cf5/` and `attempt-71c206a6/` retain the original launch records,
  receipts, supervisor identity records, unchanged evidence ZIPs, losslessly
  gzipped process logs, and post-run copies of the respective supervisor source.
- `preflight-cf5/` retains the original compilation result/log and the original
  20-test Python control log. `preflight-71c206a6/` retains the exact successful
  compile/preparation result and log.
- `proposal/` retains the reviewed four-file patch, its original receipts, and
  its earlier isolated control log. This is historical proposal evidence;
  its candidate file hashes match the files applied at `cf5`.
- `launch-support/` retains the referenced runtime settings, Xvfb wrapper, and
  clearly labeled post-run official launch inputs.
- `MANIFEST.json` records source commits/trees, outcome scope, original and
  retained file hashes, gzip mappings, archive-member hashes, and retention
  verification. `SHA256SUMS` covers every other file in this bundle.

Both original archive digests and CRCs were checked. Archived result bytes and
raw process-log hashes match their original receipts. Every gzip file was
decompressed and compared byte for byte with its original input. Source files
were unchanged during retention. This bundle was assembled without another
test, build, or native launch, and without changing code or continuation docs.

**No local native or visual acceptance is established by this bundle.** A
complete hosted run, the strict original and supplemental evidence checks,
and direct review of the original native images remain required.
