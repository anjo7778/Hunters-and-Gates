# First completed hosted round — December 3, 2026

**Failed overall:** native/unit suites passed, but packaging and both full
rendered-client jobs failed. This record applies only to published head
`73dcd8d10e39b9f51deaf4efe61f67a67d8e269f`, tree
`7fda114e42bac02afa5573c19059c66d9cd521fa`, and the tree-identical PR merge
`7f2da9f1ebd9d1264f2ef94c9d696ff9d5ae1dfe`. Later fixes require new evidence.

Runs: [powers push](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47205408760),
[powers PR](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47205419933),
[compatibility PR](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47205419963).
[Essential metadata](continued-hosted-first-round.json) preserves exact job and
artifact identities, counts and client failure receipts.

## Results

Counts are per corresponding run; repeated or overlapping suites are not summed.

| Check | Observed result |
|---|---|
| Units and native, push and PR | 579 units, 733 full-pack native and 489 native without optional Hunter Society passed |
| Packaging, push and PR | Failed at **Package verified first-party addon and checksums** |
| City-enabled native, push and PR | 767 passed; both new Sans cases appear exactly once |
| Rendered cities, push and PR | Five PNGs, 58 checks and actual save/rejoin passed |
| City order, seeds 3/23, push and PR | All four cases passed: two fresh worlds, 98 matching chunks, 196 requests, six PNGs and 467 checks each |
| Original staff, push and PR | Five native cases, four stances, 21 combos, 29 PNGs and 216 checks passed |
| Compatibility PR | Five stages passed; one server lifecycle case, 76.7 seconds, 11 pinned mods |

Native XML has zero failures/errors/skips. Units have no failed/skipped tests.
Both new Sans cases pass once in each full-pack, without-Society and city-enabled
suite. All 11 city/staff/compatibility jobs passed; their artifact digests were
checked and existing city/staff validators independently accepted the PNGs and
receipts.

## Client failures

- **Push:** timed out at `gallery real render sans_soul_levitation`; positive
  Authority testing had not been reached.
- **PR:** timed out at `observe completed native paid behavior sans_gaster_armageddon`.
  All six Authority phase PNGs were retained, and Dominion, Final Judgment and
  Corridor had individual completed cleanup receipts. Armageddon completion and
  overall cleanup/preservation remained incomplete. Neither run passed the full
  rendered-client gate or the complete positive Authority contract.

## Limits

City-disabled controls are diagnostic only: `city_audit_acceptance` is false,
with 97/98 chunks differing on push and 96/98 on PR. City checks do not establish
human visual acceptance, driveability/connectivity, every scheduler order or
complete shoreline/foundation proof. Original staff tests exclude Sans provider
admission; compatibility explicitly leaves client gameplay untested.

The [native fixture boundaries](continued-validation.md) still apply: prior
Authority or prior rooms are supplied before fresh measured proof. This round
does not establish complete natural human progression, a Sans quest server
restart, successful packaging or the separate Motion Lab cinematic work.
