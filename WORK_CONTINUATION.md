# Phase 4 — finish acceptance, publication and activation

The user explicitly requested complete Phase 4.1–4.18 delivery, most recently
on 2026-12-02. Continue through publication and separate Test Studio activation.
The prior Phase 5 release history below remains valid and must be preserved.

## Current Phase 4 checkpoint

Canonical candidate: `feature/phase4-final-acceptance`,
[PR #52](https://github.com/anjo7778/Hunters-and-Gates/pull/52). Latest hosted head
is `eeb523da0e06df2914b4a4a32ac2a83f8225ca80`, tree
`e606be19086f3973cb01b42d3f052697aa5a0979`. The older PR #38 contains the
preceding bus fix and replay history; PR #52 continues it. Main at this
checkpoint is `0ee7d04ae382e763f98d4ac86c9cdd319c1bb141`. Preserve its merged UI,
Monster Society and Phase 5 changes. Source version is **0.6.0-alpha.1**; the
active root manifest/lock still select **0.5.0-alpha.5 / schema 2**.

[Exact CI checkpoint](docs/evidence/phase4-ci-eeb523/checkpoint.json): 367 unit,
481 ordinary native, 310 ordinary Society-absence, 559 modern native, 375 modern
Society-absence and 522 city native tests pass in the push run. Ordinary rendered
acceptance passes 2,462 checks/309 original PNGs; city rendering passes 58/5.
Independent modern seeds 24/29 pass all 225/238 full-height target chunks with
zero differences. City seeds 3/23 and the disabled control also pass CI. These
are source-specific checkpoints, not permission to omit final-source gates.

The equal-tree PR checkout `f601ecdf0e4111867f8b7067bc6a93b8691e3fbc` passed the
complete coastal return and save/reopen: 174 checks, nine original PNGs, two
paid native tickets. Artifact `15580788728`, SHA-256
`fe90bb472264be129c9fef9d6f71a8f8b4352b285352678fb51f12502a474dfd`.
The reviewed corrections and exact-source local results are now retained on
`checkpoint/phase4-final-20261202` at
`ca256a30fe2d6ec7257f8e71be71ea593aa3c3c7`, tree
`93e03f8eedc29a09b42ce16d1def79c886c433a7`. This checkpoint is separate from
the canonical PR head and does not claim complete hosted acceptance.

1. The normal observer now binds ticket purchases to the actual current player
   and keeps the authenticated reply, exact mode/target and wallet evidence.
   The earlier failure's precise cause remains unproven because its report
   omitted these facts. Private hangar/helipad discovery now explores its real
   footprint before awaiting normal property registration. The complete new
   train/metro/flight/charter/private-aircraft journey and common reopen remain
   required; the old bus/taxi/gallery success does not substitute for them.
2. Native client prediction now follows the completed server clock and each
   vehicle's actual snapshot timestamp. Exact source `ca196f1` passed the full
   coastal replay: 176 checks, both paid rides, original frames and save/reopen.
   A deliberate 24,001 ms server pause while aboard produced 456 rendered
   frames with maximum native-vessel separation 0.417 m and passenger separation
   2.923 m, retaining the original 48 m coastal allowance. All original evidence
   is committed in `docs/evidence/phase4-native-client-clock-rendered-ca196f1.zip`
   with a source/hash/measurement receipt alongside it. It also survived a
   separately logged 61,475 ms ordinary server stall after boarding.
3. The native retreat fixture prepares its complete actual entity-ticking lane
   before the original test clock starts. Exact `a8aaeb1` passed 12 focused and
   all 559 native cases, retaining the unchanged AI decision method and native
   assertions. Its full original XML/logs are committed under `docs/evidence/`.
4. The scope audit found the GPS path/plan fingerprint mismatch and missing
   closure handling. The correction passed 380 Java cases and the native
   terminal/tick/connection regression at `0a1e65b`. The added short apron
   closure guard needs its final focused check. The normal rendered gate now
   exercises real terminal directions across actual ticks before the bus trip.
5. Native gate expiry and surprise-red-gate entry/return need controlled native
   owner observations in addition to the existing downstream disaster tests.
   The GameTest server omits mod dimensions by design; any fixture preparation
   must use the shipped native dimension definition and normal native entry,
   instance, combat-clear and return owners. It must not claim a natural random
   distribution or a rendered combat playthrough.

After reviewed fixes and all source gates pass, merge PR #52 and create
`release/huntersgates-v0.6.0-alpha.1` at reviewed main. The existing publication
workflow requires all native, rendered and independent-generation gates. Verify
the published JAR's exact emitted pin, hash, size, source, tag and sole mod ID;
do not activate a CI JAR or guessed placeholder.

Then complete the inactive `docs/release-candidates/0.6.0-alpha.1/` definitions
and promote schema 3 in a separate activation PR. Require actual installed-pack
server compatibility and Windows alpha.5-to-new-pack upgrade/rollback/resync/
missing-addon repair before merging. There are twelve managed artifacts: nine
CurseForge, two reviewed external runtimes and the addon. Studio 0.5.2 is already
published and verified; no extra Studio release is expected. Update the final
acceptance, roadmap and user guides to actual results, including cold-generation
latency and benchmark limits. A published pack pin does not establish that the
user has synchronized a local installation.

## Prior Phase 5 — release handoff and delivery guide

## Completed implementation and publication

[Source PR #46](https://github.com/anjo7778/Hunters-and-Gates/pull/46) is merged.
The release branch `release/huntersgates-v0.5.0-alpha.5` points to
`e5af6e83639a168f9cc7299a0aeb35e7fe5e845d`, with tree
`ee564a7654bd63ab2bfe09fdf94d4898c2318265`. This is exactly the verified
candidate tree at `2281b764cdd2798c8d3dc84de77c1b27dc648867`.

The [alpha.5 release](https://github.com/anjo7778/Hunters-and-Gates/releases/tag/huntersgates-v0.5.0-alpha.5)
is published. [Release workflow 46819386983](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46819386983)
passed all six prerequisite jobs and the publisher. The public JAR was
downloaded and independently verified; the manifest and lock now select it.

- Local verification passed **309 Java, 433 native, 281 optional-Society-absence,
  467 city-native and 249 Python tests**, plus **76 required methods and
  38 licensed assets**.
- [Exact-head workflow 46817863029](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46817863029)
  and [PR workflow 46817869670](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46817869670)
  are fully green, including ordinary rendered, city native/rendered, both
  generation-order seeds and the city-disabled control. Hosted core/client
  counts match the local results.
- Complete client8 and its strict verifier passed **2,462 checks, 309 originals
  and real save/rejoin**, retaining the integrated Monster Society gallery and
  persistence checks. Its actual local source is
  `eabcbbdf81de5f33e2d95524a1d6d78cbd6429b8`, with the same verified tree.
- Four unaltered tournament PNGs and their
  [capture checkpoint](docs/evidence/phase5/capture-checkpoint.json) are retained
  under `docs/evidence/phase5/`. The full local report/originals remain at
  `/workspace/scratch/e04837175e06/phase5-client-8-evidence`.

The [verification record](docs/PHASE5_VERIFICATION.md) contains exact source
identities, client measurements, durable captures and the full publication
receipt. The published JAR is `huntersgates-0.5.0-alpha.5.jar`, **2,676,633 bytes**,
SHA-256 `922dac72af6c16052c4a89a270d743e6b9c4168fb019317d1550f3ae3768d419`.
Release ID: `465874781`; JAR asset: `820840147`; checksum asset: `820840188`.

## Activation and use

[Activation PR #50](https://github.com/anjo7778/Hunters-and-Gates/pull/50) records
the selected published pin. Its [live checks](https://github.com/anjo7778/Hunters-and-Gates/pull/50/checks)
must pass actual-pack compatibility and Windows installation, update, rollback,
resynchronization and repair before merge. The merged review and successful
checks form the activation receipt; no self-referential commit field is needed.

Once that accepted definition reaches `main`, Studio's **Hunters & Gates →
Get latest build** synchronizes it. The synchronized details should show
**Pack 0.5.0-alpha.5** and **Powers 0.5.0-alpha.5** before **Launch test instance**.
Open **Hunter Tablet → Tournaments** or **Hunter Society → Tournaments** to use
the new system. The release and pin do not establish a user's local installation.

For later maintenance, use the recorded release bytes and
[release procedure](docs/RELEASING.md). A production change needs a new version;
never republish different bytes under alpha.5. The [roadmap](docs/ROADMAP.md)
continues to govern other phases, and historical Phase 3 evidence is preserved.

## Scope and evidence boundaries

The owner explicitly builds and registers arenas on suitable loaded 27 × 27
fields; city generation does not place them automatically. Guild championships
use one representative per native guild in individual bouts. Phase 3's existing
seven-day raid challenges remain separate.

Client8 observes native/HUD mana maxima **11,000 → 1,000 → 11,000**, effective
intelligence **100 → 5 → 100**, movement **0.6 → 0.12 → 0.6**, and spent mana
**275 unchanged during lease apply/clear**. Native/civic S rank, the 10,000-gold
wallet and country 5 remain unchanged through real E-ceiling entry/withdrawal.
Regeneration was paused for that isolated comparison and restored; later
reconnect fixture preparation refilled resources after the proof. Physical
combat results have separate native evidence.
