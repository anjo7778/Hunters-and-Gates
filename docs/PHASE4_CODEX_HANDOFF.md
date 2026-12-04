# Phase 4 — Codex takeover, December 2, 2026

The user asked Codex to handle the remaining Phase 4 work. Further implementation
and the just-started local diagnostic were stopped for this handoff. Continue
**Phase 4.1–4.18 through actual acceptance, merge, publication and separate
Minecraft Test Studio activation**. Those actions were already authorized.
Phase 4 is not complete, released, or activated.

## Start from this checkpoint

- Repository: `anjo7778/Hunters-and-Gates`.
- New handoff branch: **`checkpoint/phase4-codex-handoff-20261202`**. Read this
  file, `WORK_CONTINUATION.md`, `docs/PHASE4_ACCEPTANCE.md`, and
  `docs/RELEASING.md` from its actual current head.
- Continuing source review: [PR #52](https://github.com/anjo7778/Hunters-and-Gates/pull/52),
  `feature/phase4-final-acceptance`, currently
  `e5c9575f2b0721eecfd25c4be5f287c915ee7b50`.
- Preserved main: `0ee7d04ae382e763f98d4ac86c9cdd319c1bb141`. Recheck it before
  integration and preserve concurrent UI, Monster Society, Phase 5 and other
  accepted work. Do not merge unrelated phase branches as part of this handoff.
- Source version: `0.6.0-alpha.1`; active pack remains `0.5.0-alpha.5`, schema 2.
- This new checkpoint descends from the published candidate. Its newer source
  changes are a test-only optional-runtime fixture correction and read-only
  boarding diagnostics. It does not contain a production metro fix.

The earlier `checkpoint/phase4-final-20261202` and its handoff remain useful
history; their pending-state prose is superseded by this document.

## Exact latest acceptance state

[Canonical push run 46929313473](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46929313473)
finished with **nine of eleven required jobs passing**. Its failed jobs are:

1. **`native-modern`**: all 574 full-profile native tests passed. The absence
   suite passed 383 of 384; one test fixture used reflection that resolved an
   unrelated optional Hunter Society signature. This checkpoint includes the
   exact-signature MethodHandles correction. The unchanged production sampler
   and all assertions remain intact. The corrected complete local absence
   suite passed **384/384**; a separate focused full-profile check also passed.
   New combined-source hosted acceptance is still required.
2. **`rendered-journeys`**: the unchanged **45-minute whole-fixture watchdog**
   ended the run during **metro transfer leg 1 boarding**. Actual bus,
   cross-border taxi, outbound international train and reverse train journeys
   completed. The failed report retains **785 completed checks and 36 original
   PNGs**. All PNGs decode and match their recorded hashes/dimensions. The
   canonical strict verifier independently rejects the report.

The duplicate [PR run 46932755847](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46932755847)
was still executing its journey job when this handoff began. Inspect its final
result and originals before starting another complete run. Its native job
already failed the same optional-Society fixture. The actual tested PR checkout
was `060c622b7a264152aaa4f91997c744b046b3a0f9`, with the same complete tree
`70299c7f4c18653f1e0d38f1f034348f7f173d42` as `e5c9575`; do not attribute that
run to a later advertised merge ref.

Other independently checked evidence includes 385 Java tests, 486 ordinary
native tests, 310 ordinary absence tests, 320 Python tests and 45 asset records.
Modern generation seeds 24 and 29 match all 225 and 238 selected full-height
chunks respectively between independently generated forward/reverse worlds.
Cold generation remains costly; retain the measured timings. Ordinary/city
rendering, city generation controls and coastal ferry return passed for the
candidate, but cannot accept a later source by themselves.

Durable records in this branch:

- `docs/PHASE4_ROAD_DIAGNOSTIC_OPTIONAL_FIXTURE.md` and its original evidence.
- `docs/PHASE4_NATIVE_GENERATION_REVIEW_E5C.md` and
  `docs/evidence/phase4-native-generation-e5c9575/`.
- `docs/evidence/phase4-normal-candidate-e5c9575/`: the original failed journey,
  authenticated job log, source identity, image audit, strict-verifier failure,
  measured timing summary and interrupted local diagnostic. Follow its README
  to reconstruct the byte-identical original archive if stored in parts.

## First investigation: why the metro passenger did not board

The measured waits are native operation at effectively 20 ticks per second:

| Boarding wait | Native elapsed | Wall elapsed | Outcome |
| --- | ---: | ---: | --- |
| International train | 628,000 ms | 627,994 ms | Boarded and arrived |
| Return train | 525,050 ms | 525,056 ms | Boarded and arrived |
| Metro leg 1 | 326,300 ms | 326,290 ms | Still unboarded at total watchdog |

The original diagnostic stopped after 25 samples, around four minutes. Its final
metro sample sees the original train approaching with the required platform and
route metadata, but still moving with closed doors. The following approximately
86 seconds are not sufficiently observed. This does **not** establish a timetable,
admission, native speed or door defect.

This checkpoint includes read-only diagnostics originally committed as
`d314a4bdd05a7e40862e7912dbf032c43c30255c`. They retain 16 recent client decisions
at two-second intervals, eight recent server rail snapshots at ten-second
intervals throughout the finite wait, and the final fleet/client visibility.
No production behavior, boarding predicate, route choice, canonical journey
order or deadline changes. The actual client compiled with these diagnostics
before the interrupted launch; the full canonical run has not exercised them.

**Specific hypothesis to inspect:** the pinned `light_rail_3r_rht` native model
has right-side doors, while generated platforms use a fixed world-side (+X for
north/south track; +Z for east/west). Native car orientation may therefore put
the metro doors on the other side. This is an unresolved geometry hypothesis.
Capture the actual open-stop orientation/reversal, transformed original door
targets, `platform_valid` and physical platform blocks before proposing a fix.

Relevant files:

- `addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernTransitJourneys.java`
- `addon/src/main/java/com/huntersandgates/transport/service/RailInfrastructureGeneration.java`
- `addon/src/main/java/com/huntersandgates/transport/service/RailInfrastructurePlan.java`
- `addon/src/main/java/com/huntersandgates/transport/service/MtrTicketGuard.java`
- `addon/src/main/java/com/huntersandgates/transport/service/MtrJourneyServer.java`

The ticket guard already accepts the booked **current or next route** when the
other native conditions match. A connector/public-route transition alone is
not evidence of rejection. Do not add a new scheduler or modify native motion
based only on long waits.

## Interrupted focused replay

A local-only metro isolation source,
`18675e164598bfd4b926a56e9a04332bf0cd372e`, was launched and then stopped at the
user's handoff request. It exited 130 during client resource loading, before
world or journey execution. It is **interrupted, neither passed nor failed**.

Its retained ZIP contains the isolation patch, launcher, source-input hashes
and logs, without the Xauthority credential. It uses ordinary fresh seed 24,
two countries, size 1024, one regional city, unchanged metro selection, both
paid legs and native wallet/fleet reopen. It deliberately omits prior journeys
and labels itself `metro_boarding_diagnostic`. It cannot pass the canonical
verifier and must never replace the complete acceptance chain. The isolation
commit is not part of this checkpoint's production or canonical fixture tree.

Use this focused diagnostic to obtain the missing evidence before paying for
another complete run. Keep the canonical fixture and its strict validator
unchanged unless a concrete defect is demonstrated.

## Later journey steps still need actual proof

After metro, complete the public passenger flight, reverse private charter,
three native aircraft purchases, private plane/helicopter flights and exact
shared-world save/reopen. Native unit/GameTest results do not replace these
rendered operations.

Two static concerns are retained for diagnosis, not recorded as proven failures:

1. `RenderedPrivateAircraftJourneys.appendFlight()` and `Flight.tick()` require
   the real fixed-wing plane to turn and taxi back within 12 blocks of its
   authorized apron after landing. Existing native flight evidence only proves
   the landing, approximately 78.9 m from collection near the airport boundary;
   it does not prove this rendered apron-return maneuver. Keep its collision,
   damage, physics and return assertions.
2. `tools/verify_modern_journeys.py::validate_private_aircraft()` requires
   nonnegative sampled `burn_ticks`. The pinned Simple Planes furnace engine
   subtracts fuel cost without clamping; with cost 6, a coal cycle can reach -2
   before the next refuel tick. No actual rendered-tail rejection has yet been
   observed. If it occurs, preserve the original native observation and verify
   the pinned engine's contract before correcting evidence validation. Do not
   clamp recorded values or modify the native engine to manufacture a pass.

## Preserved limits and ownership

The only explicitly approved timeout exception is the finite **rail/metro
boarding observer** described in `docs/PHASE4_NATIVE_RAIL_WAIT_PROPOSAL.md`.
It uses an immutable deadline from actual native schedules, with the unchanged
**240-second native-clock stall guard** and **45/48/60-minute fixture/process/job
limits**. The user explicitly approved this bounded exception on December 2.

Preserve actual ticket ownership/fares, original vehicle identities, native
doors/physics, physical movement, transfers, alighting, captures and reopen.
Do not teleport passengers, synthesize services, preload route corridors,
despawn blockers, relax assertions, bypass gates or relabel partial diagnostics
as acceptance. Retain original failures. A necessary additional contract change
needs a concrete reviewed proposal and explicit user decision.

## Finish delivery after all required acceptance passes

1. Integrate reviewed corrections into the existing source branch/PR #52,
   preserving this checkpoint. Run all eleven canonical powers prerequisites
   on the candidate and actual PR checkout; independently verify originals.
2. Recheck current main, preserve concurrent accepted work, then ready/merge
   PR #52 at its expected head. Close superseded PR #38 after source acceptance.
3. Create `release/huntersgates-v0.6.0-alpha.1` at reviewed main. Its publisher
   reruns all eleven prerequisites and requires its complete tree to match main.
   Do not bypass this condition if concurrent work moves main.
4. Verify the actual public addon JAR, checksum, byte size, tag/source and sole
   NeoForge identity/version. Use its emitted exact `first_party` pin.
5. Complete `docs/release-candidates/0.6.0-alpha.1/` and promote root manifest/lock
   in a **separate activation PR**: schema 3, nine CurseForge artifacts, two
   reviewed external runtimes and one addon, twelve total. Never fill pending
   hashes using an unpublished CI JAR.
6. Require actual installed-pack server boot/tick/save/shutdown and real Windows
   alpha.5 upgrade, rollback, resync and missing-addon repair with saves/settings
   preserved. Merge only after applicable checks and review pass.
7. Update the 18-row acceptance ledger, roadmap, README, player guide and handoff
   with actual results and limitations. Do not claim the user's own installation
   synchronized merely because the active definition was merged.

Studio **0.5.2 is already published**. Its `packlib.py` and Automobility helper
were independently checked byte-for-byte against this candidate. No additional
Studio release is required for the intended twelve-artifact pack. The candidate
pins/provenance are internally consistent; the addon hash/size correctly remain
null until the actual release. The intended managed pack does not include WoM;
do not expand its scope while finishing Phase 4.

## Existing environment, if retained

Only **one local Minecraft JVM/shared Gradle cache user at a time**. The local
diagnostic was stopped for this handoff. Recheck before launching anything.

- Current handoff checkout: `/workspace/scratch/f4bc16ae019d/phase4-codex-handoff`.
- Full earlier local evidence checkout: `/workspace/scratch/f4bc16ae019d/Hunters-and-Gates`.
- Journey diagnostic checkout: `/workspace/scratch/f4bc16ae019d/phase4-journey-fix`.
- Original failed report/log: `/workspace/scratch/f4bc16ae019d/phase4-journey-diagnosis/`.
- Java 21 and Gradle: `/workspace/scratch/c8e16ef8422a/build-tools/`.
- Launcher: `/workspace/scratch/c8e16ef8422a/phase4-gradle.py` with `--project-dir`;
  shared cache: `/workspace/scratch/c8e16ef8422a/phase4-gradle-cache`.
- Actual display reference: `/workspace/scratch/c8e16ef8422a/run-ferry-clock-replay.py`
  and `native-clock-xorg.conf`. Adapt the launcher; do not execute its old fixed
  ferry replay. Use authenticated Xorg/Mesa, fresh Xauthority, and no credential
  in evidence or Git. Runtime symlinks remain untracked.
- Prepared activation docs: local commit
  `0fc19dcf39cdb2e9d1b6ce344d521726fca2e158` under
  `/workspace/scratch/b55fd5baefc3/phase4-activation-docs-e5c9575`; they retain
  explicit pending markers and are preparation, not acceptance.

Remote branch publication may use GitHub Git Data API identities different from
local commits. Verify complete trees and use expected-head/fast-forward updates.
Never print or commit temporary signed artifact URLs or credentials.
