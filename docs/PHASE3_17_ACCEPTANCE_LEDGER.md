# Phase 3.17 acceptance ledger — 2026-12-02

The following results are bound to their exact source. They do not certify
a newer combined tree. This checkpoint does not change main, activate
original-world generation, publish a release, or change the installed pack.

## Completed predecessor: PR #89

Development head `e69db366f1b82c02aa0b72568acc7bc14e00854a`;
actual PR checkout `6823d80ef1ea411e837b6935d5238c2d1db7f045`.
The checkout and development head have zero changed files.

[Full addon workflow 46987297959](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46987297959):
10 of 11 acceptance jobs passed. The complete rendered-journeys job
failed at the original metro boarding step's total fixture deadline.

| Gate | Exact job / outcome |
| --- | --- |
| Build, native and packaged development addon | [143844584726](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46987297959/job/143844584726): 505 Java, 525 native, 310 absent-Society, zero failures/skips; 81 required Society methods |
| Rendered history and smartphone | [143844584603](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46987297959/job/143844584603): 2,550 checks, 321 original screenshots; strict history verifier passed |
| Full modern native and absent-Society | [143844584910](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46987297959/job/143844584910): 613 and 384 required tests passed; profile switching/isolation passed |
| Rendered coastal ferry | [143844584668](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46987297959/job/143844584668): 179 checks, 9 screenshots |
| Modern independent generation seed 24 | [143844584597](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46987297959/job/143844584597): both worlds passed 122 checks, 225 compared chunks |
| Modern independent generation seed 29 | [143844584797](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46987297959/job/143844584797): both worlds passed 122 checks, 238 compared chunks |
| Rendered cities | 143844585065: passed |
| City order seeds 3 and 23 | 143844584532 and 143844584174: passed |
| City-disabled control | 143844585019: passed |
| Complete rendered journeys | [143844584675](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46987297959/job/143844584675): FAILED at metro_transfer leg 1 boarding; retain original failure |

Separate exact predecessor history rules and pinned-pack compatibility passed.

Original evidence artifact IDs and archive SHA-256 from Actions:
- Native modern 15667789268: `9e96c995ed5c334867058ed748856cf1175a5bbd5b9edbc23b90967446ff8380`
- Rendered history client 15665027528: `a8c591f979e694bc636ca92986457f991e7491db4f698a827831c60383692c7d`
- Coastal ferry 15669345794: `051141e18fb4c299a9e1f46689c28ef1149e15343d939201b7cdbb01e94c10d1`
- Seed 24 15671095205: `8cd1178f72a4cba959a38e9da22ae54b5640293e59134153ff08c6e7f2e994d4`
- Seed 29 15668297487: `76e3a12bb07f486a772511f2d35e3472df3e1e82a24434defd2b932fd3d171fe`
- Failed rendered journeys 15668488763: `56548e4ac6023d3d82f3f81bcb223cd184a6e9f440720b677b1a53347a6ed1c5`

Artifact availability is temporary. The authenticated job links above remain
the source of the reported execution results.

## Latest consolidated candidate — PR #108

Head `ea38c933adf0cf12ebc638cc73452c4a6f017fc1`, tree
`32842378e14d1077f269024aa5fcfdc83e4ee802`.
Includes Phase 2 reconciliation, two-sided rail platforms and original
bounded transport endpoint loading restored from canonical Phase 4
`4d8d38bbbb0f45d733afa3b53e60e7152cf404b0`.
The canonical Phase 4 workflow passed ten of eleven jobs but the full
rendered journey failed at the taxi 256 m checkpoint. Do not infer the
new candidate passes the earlier metro or newer taxi failure.

[Latest combined workflow 46999506908](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46999506908)
has all 11 jobs queued at this checkpoint. Its compatibility, published-pack
delivery and history workflows have not completed. The earlier combined
push at `6a18a9c90e45214f2a1e8aa674b737130c19166f`
[46997378576](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46997378576)
passed city-disabled order control and began rendered journeys. It does not
include the later endpoint rollback.

## Promotion gates still open

- Complete and review exact-head combined build, native, optional-dependency,
  history, rendered client, city, transport and independent-world acceptance.
- Verify actual original-world starting-era startup with the Phase 3.16 owner;
  preserve the experimental guard until native founding behavior is accepted.
- Verify generated-world city memorial, paid repair and rescue gameplay; native
  disposable geometry and relocation fixtures do not prove full live play.
- Reconcile later accepted Phase 4/7 and main changes, including active pack
  identity; do not overwrite concurrent Phase 2/other feature work.
- Integrate the exact-release history-rule prerequisite from this checkpoint
  only after reviewing its own regression and hosted workflow evidence.
- Follow the reviewed immutable-release procedure, then perform separate
  released-pack compatibility, Windows delivery and activation checks.

Do not restart queued tests merely to update this ledger. No source
promotion or publication is authorized by predecessor evidence alone.
