# Phase 4 activation draft: 0.6.0-alpha.1

These files prepare the managed pack definition for review. They are inactive:
the root `manifest.json` and `pack.lock.json` still select `0.5.0-alpha.6`.
The final Hunters & Gates release and its complete acceptance evidence are still
required before activation. The integration baseline is current main
`f9ada79fcfc17cae5a07e59608450c6aba79eae2`, including the merged interface,
monster-society and Phase 5 tournament work. The combined candidate retains
`0.6.0-alpha.1`, advancing main's published `0.5.0-alpha.6` pack and accepted `0.5.0-alpha.7` interface source.
The final Windows upgrade/rollback baseline is the published `0.5.0-alpha.6`.

## Prepared files

| File | Purpose |
| --- | --- |
| `manifest.candidate.json` | Pack version `0.6.0-alpha.1`, the existing ten CurseForge entries, and the exact Lost Cities and MTR entries from the dependency lock |
| `pack.lock.template.json` | Schema 3 definition with twelve CurseForge artifacts, two reviewed external runtimes, the intended addon release identity, and the existing override hashes |
| `activation.json` | Provenance, actual local runtime hash checks, published Studio evidence, pending fields, and remaining acceptance gates |

The addon's `size` and `sha256` are deliberately `null`. The production validator
rejects this complete template with `Missing mod hash / size.`. No guessed hash,
temporary development JAR, or earlier version can stand in for the final release.

## Exact runtime selection

| Runtime | Version | Delivery | Runtime group |
| --- | --- | --- | --- |
| The Lost Cities | 1.21-8.4.8 | CurseForge project 269024, file 9730707 | `cities` |
| Minecraft Transit Railway | 4.1.0-beta.2+1.21.1 | CurseForge project 266707, file 8371973 | `transport` |
| Automobility | 0.5.0.b+1.21.1, reviewed `hg1` compatibility transformation | Exact upstream GitHub asset, then the existing reviewed transformation | `transport` |
| Simple Planes | 1.21.1-5.3.9 | Modrinth project 74piZbBF, version tGW6Zlf9 | `transport` |

The manifest contains only real CurseForge project/file pairs. Automobility and
Simple Planes belong to `external_runtime`; the addon belongs to `first_party`.
The resulting managed installation has fifteen mod artifacts. Existing baseline
dependencies and configuration override bytes remain the same.

All four locally pinned runtime archives were checked against their exact size
and SHA-256. The Automobility upstream archive was independently authenticated,
and running the reviewed transformation reproduced the installed archive exactly.
The candidate runtime/override structure and the development dependency merge
passed using a temporary validation copy with no first-party entry. That check
does not validate a future addon artifact or replace Minecraft acceptance.

## Studio prerequisite completed

[Minecraft Test Studio 0.5.2](https://github.com/anjo7778/Minecraft-Test-Studio/releases/tag/v0.5.2)
is published from commit `597ce243ebad10f3e7d4a1bfc654cb1532f4e937`. It accepts
schema 3 and packages the same delivery library and Automobility transformation
helper used here. Its exact merged-main Windows run and
[publication run](https://github.com/anjo7778/Minecraft-Test-Studio/actions/runs/46810724607)
passed all 212 regressions, the Tk interface check, and the packaged application
self-test. The launcher was packaged; that job does not separately execute it.

The fresh publication artifact was downloaded and checked against all published
asset sizes and digests, the complete checksum set, and all 994 internal
application manifest hashes. `activation.json` records the final release hashes;
they differ from the earlier pull-request build hashes.

## Finalize after acceptance

1. Complete the reviewed final source's unit, native, optional-runtime absence,
   ordinary/city/modern rendered, coastal ferry, and independent generation gates.
2. Publish `huntersgates-v0.6.0-alpha.1` through the existing powers release
   workflow. That workflow requires the complete build plus ordinary, city and
   modern smoke jobs on its exact source.
3. Take the exact `first_party` record emitted by
   `tools/publish_power_release.py publish`. Check its published asset size and
   SHA-256, release source, filename, tag, and sole NeoForge mod identity/version.
   Replace the pending first-party entry in a review copy of the template with
   that record. Do not reuse a local or earlier CI JAR hash.
4. In the activation branch, promote the finalized definition to the root
   `manifest.json` and `pack.lock.json`; update the user-facing release and
   acceptance documentation to the observed results. Run the production definition
   validator and Python regressions.
5. Require the installed-pack dedicated-server compatibility workflow and the
   Windows published-pack upgrade, rollback, resync, and missing-addon repair
   smoke check on that activation branch.
6. Merge the reviewed passing activation only after final acceptance. Studio
   0.5.2 can then synchronize the selected pack through **Get latest build**.

Creating this draft did not download dependencies, modify an installed profile,
publish a Hunters & Gates artifact, or change either live pack pin.
