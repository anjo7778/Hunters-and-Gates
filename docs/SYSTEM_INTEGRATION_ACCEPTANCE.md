# Exact-source system integration acceptance

The current unified Alpha.5 / SLR integration PR requires thirty-five execution
leaves in the powers workflow, all eleven independent SLR execution leaves and
an independent compatibility receipt. All three authenticated receipts must match
the exact candidate; use the matcher with `--slr` as required by the
[combined SLR contract](verification/routing-bridges-integration-20261207/COMBINED_SLR_ACCEPTANCE.md).
The Powers inventory below remains unchanged. The twelve-leaf descriptions in
historical sections of `SYSTEM_INTEGRATION_STABILITY.md` describe earlier stages.

## One candidate and one complete attempt

For `integration/system-stability-*` pull requests, every powers leaf executes
the actual `github.sha` synthetic merge checkout. The gate validates that
checkout's ordered PR base/head parents and tree. GitHub's job API reports the
PR head in `head_sha`; that field alone is not proof of the checked-out merge.

The original workshop workflows are reused with `integration_candidate: true`.
Their `EXACT_SOURCE`, checkout and native verifier arguments select the same
merge SHA as powers and compatibility. Their ordinary Phase 6 and final Phase 4
branch behavior still uses the original head checkout. Integration calls have
separate concurrency groups so a standalone workflow with skipped feature-only
jobs cannot cancel a real integration call.

All required leaves and critical steps must complete successfully in the same
powers run and attempt. Missing jobs, skipped native work, cancelled or unfinished
leaves, a different head/run/attempt, duplicate jobs and unknown execution leaves
block the receipt. Partial reruns cannot borrow successful leaves from an older
attempt. Existing original evidence verifiers remain mandatory.

The two acceptance collectors use `!cancelled()` at job level. They still
collect failed or skipped dependencies in a workflow that has not been cancelled,
but cancellation releases a superseded workflow instead of retaining an
`always()` collector in its concurrency slot. Step-level diagnostic uploads
retain `always()`. A cancelled or skipped collector supplies no passing receipt;
its check status cannot replace the two authenticated successful artifacts.

| Powers dependency group | Required execution leaves | Scope |
| --- | ---: | --- |
| `build-and-test` | 1 | Build, complete ordinary native tests, authentic God and NPC Aegis acquisitions, optional Society absence, packaging |
| `native-staff` | 1 | Native staff registries, control/combat behavior and original rendered evidence |
| `client-smoke` | 1 | Original rendered client, appearance and history checks, plus actual diagnostics command/widgets/refresh/rejoin and original text pixels |
| `npc-locomotion-smoke` | 1 | Verified native runtime, actual rendered NPC idle/walking/running/equipment and independent current capture evidence |
| `city-smoke` | 4 | Actual city save/rejoin, two generation orders and city-disabled controls |
| `modern-smoke` | 5 | Full native transport, rendered paid journeys, coastal ferry and two independent modern orders |
| `native-city-smoke` | 7 | Provider present/absent, two rendered seeds, geographic native/rendered proofs, native street navigation and paid parking owner/custody recovery |
| `workshop-preflight` | 2 | Original Linux workshop diagnostic plus actual Windows native/save qualification |
| `workshop-restart` | 2 | All six original custody boundaries across separate native JVMs on Linux and Windows |
| `legacy-save-migration` | 2 | Genuine legacy ecology files, actual Minecraft lock refusal, verified backup and separate-process migration/reopen on Linux and Windows |
| `food-economy` | 4 | Food mods present/absent, Society absent, and original rendered purchase/save/rejoin |
| `currency-economy` | 5 | Three native bank profiles, rendered Credits, and original wallet preservation with all food mods installed |

The strict inventory is defined by `tools/integration_acceptance.py`; the powers
workflow's acceptance job waits for all twelve groups. The rendered NPC locomotion
leaf and both legacy-save migration leaves are required alongside the original
thirty-two leaves. Earlier receipts without these additions cannot qualify the
combined source.

The native-street leaf retains its original road execution and verification
steps, then requires the separate paid parking proof and independent verifier.
Its original 35-minute job bound is unchanged. A road-only success cannot
qualify the new endpoint integration. The parking proof retains actual native
owner files, exact source/classes/runtime, paid taxi and parcel identities,
commissioning interruption recovery and original Living Time continuity.
See `modern-city-overhaul/NATIVE_PARKING_ACCEPTANCE.md` for its complete contract.

## Native startup and report completeness

Minecraft can catch a native startup exception and exit zero. The modern-native
leaf therefore requires independent XML verification for both its full and
Society-absent profiles in addition to the unchanged Gradle commands. Each launch
removes only its disposable build XML and records its source/run/attempt and
preparation time. Worlds and other files remain intact. Both reports must be new,
nonempty native Hunters & Gates inventories without failed, errored, skipped,
disabled, excess repeated or non-running cases. Missing, malformed or stale XML and
reports from another mod cannot supply acceptance even when Gradle exits zero.
NeoForge's XML omits the Java holder identity. Distinct elemental mastery holders
therefore legitimately share public template/method names. The verifier derives
their allowed multiplicities from the 11 explicit current source holders used by
both full and Society-absent profiles, retains their source hashes and full method
identities, and rejects duplicate authored identities or excess XML occurrences.
When one of those repeated public identities appears, every authored holder for
it must be present; a partially reported group also fails. Other repeated public
case identities remain rejected.

The independent verification is a required critical step of the original
modern-native leaf. Its original 33-leaf, 11-group, 131-step contract remains
intact inside the expanded 35-leaf, 12-group, 141-step inventory. All previous execution commands, native assertions, profile
isolation checks and timeout bounds are unchanged. A filtered local diagnostic
or the Wukong subproject's separate cases cannot replace either full profile.

## Original Windows and restart gates

The Windows workshop leaf retains the original Java 21 execution requirements:
all nine named atomic-save/checkpoint unit cases, an actual
`sun.nio.fs.WindowsFileSystemProvider` lock denial followed by recovery, original
NPC Aegis acquisition, and every required native workshop case including ordinary
autonomous scheduler ticks. Its independent verifier rejects failures, skipped
cases, duplicates, a different source and a non-Windows provider.

The restart matrix retains both original operating systems and every original
custody boundary. It launches normal dedicated native processes, interrupts and
reopens the same saved worlds, and requires the original process/provider
receipts. A same-process saved-data round trip is not sufficient for this gate.
The original 30-minute Linux preflight, 40-minute Windows qualification and
45-minute restart job bounds are unchanged.

The restart producer and verifier require the current explicit
`pack-cities-transport-society-legacy-city-provider-no-food-mods-no-currency-mod-preserve-baseline-no-tacz` compilation profile.
God acquisition and its delegated NPC source checks likewise require the explicit
legacy provider token in their original city/transport combinations. The older
profile without a provider token, native provider preview, terrain, currency,
TaCZ and Society-absent profiles cannot supply these receipts. Historical
evidence keeps its original source and profile; it is not relabeled as current
acceptance.

## Native legacy-save migration

The separate `legacy-save-migration` matrix adds Linux and Windows qualification
for schema 12. Each leaf prepares the exact native source and runtime, exercises
genuine legacy ecology files with an actual Minecraft-held lock and verified
backup, and independently checks the original bytes and separate-process migration
receipts. Every preparation, execution and independent verification step must pass
on the same candidate and attempt. An older 33-leaf receipt cannot supply these
two native migration results.

The reusable workflow is an unconditional Powers dependency on pull requests,
main and release pushes. The prerelease publisher also waits for it. These are
additional leaves; the original workshop Windows proof and six-boundary restart
matrix retain their existing jobs, steps and deadlines. Wiring the matrix does
not claim that migration has passed or authorize modifying player worlds.

## Receipt reconciliation and remaining release work

For integration candidates without SLR, `tools/integration_receipts.py` requires successful powers and compatibility
receipts for the same PR number, base, head, checkout and tree. The two receipts
must come from distinct original workflow runs. It rejects previous nineteen-, twenty-three-, thirty-two- or thirty-three-leaf powers inventories or a head-only checkout offered for the required
merge. Download the artifacts from their original Actions runs and independently
verify those runs and the current PR identity; the local receipt matcher checks
contents, not artifact provenance.

For the combined Alpha.5 / SLR candidate, also supply `--slr` with the successful
independent SLR receipt. Its eleven leaves, four groups and 77 critical steps
must pass in one original attempt, and its PR/base/head/checkout/tree must match
the other receipts. The three workflow run IDs must be distinct. A successful
two-receipt match does not qualify this combined source.

These gates add Windows and real native restart execution to the combined
candidate. They do not publish a release, change pack pins, install into a user
instance or activate a world. The separate published-pack delivery workflow
still verifies the real pinned JAR install/update/rollback transaction on
Windows. Review, published-byte delivery, any required native legacy-save
migration/backup qualification, release and separate activation must be completed
for their own exact reviewed candidate.

A locally filtered GameTest is useful for resolving a specific native failure,
but the original unfiltered workflows remain required. Original rendered frames
must come from an actual client, Windows file-provider evidence must come from
Windows, and native process-restart evidence must come from separate native
processes. Fixture/unit checker tests are not substitutes for those receipts.
