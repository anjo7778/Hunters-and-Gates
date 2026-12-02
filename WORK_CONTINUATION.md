# Phase 4 — finish acceptance, publication and activation

The user explicitly requested complete Phase 4.1–4.18 delivery, most recently
on 2026-12-02. Continue through publication and separate Test Studio activation.
The prior Phase 5 release history below remains valid and must be preserved.

## Current Phase 4 checkpoint

Canonical candidate: `feature/phase4-final-acceptance`,
[PR #52](https://github.com/anjo7778/Hunters-and-Gates/pull/52). Latest tested head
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
The following separate failures remain open and recorded:

1. Both normal replays completed bus, border taxi and all six road models, then
   failed the international-train purchase check. The old fixture counted all
   actors' new trips and omitted the actual count/reply. Correct current-player
   transaction observation and retain the authenticated response; do not invent
   a measured historical cause. Complete every later train/metro/flight/charter,
   private plane/helicopter and common save/reopen step in the new replay.
2. Push coastal return failed passenger/vehicle continuity after a 23.606-second
   server stall. Pinned native bytecode shows the client renderer advances its
   simulation from wall time while the existing server adapter uses 50 ms per
   Minecraft tick. Synchronize the native clock without replacing vehicle
   physics, moving the passenger artificially or relaxing evidence thresholds.
3. PR full native failed one of 559 cases: retreat-lane entity readiness 2/4
   during accelerated fixture setup. Native combat assertions never started.
   Correct bounded native preparation and retain all actual AI assertions.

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
