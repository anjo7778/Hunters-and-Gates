# Phase 6 release blockers and exact diagnostic launch

**Checkpoint at 2026-12-04 04:40 UTC: Phase 6 is not complete. Alpha.2 is neither published nor activated.** Main remains `86bfb6838065cc5703cf5fb989d1bc70b76e7c15`; the managed pack still pins alpha.1.

## What the recovered original establishes

The read-only [6db CORE inspection](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47266976027) completed successfully. Its actual original archive is retained in [core.original.zip](release-core-inspection/core.original.zip), with independently verified 2,467,465 bytes and SHA256 `94344f7488c7fe310fbb53e996f3294336ced822948c956cd2ee06feac1d632c`. The hosted inspector checked all 248 members' CRCs. Complete original output, source/spec, report and [root review](release-core-inspection/root-readback-review.json) are retained alongside it.

The original full native suite had 1,011 records and exactly one failed fuel-witness case: `nativeworkshopconsumesoneownedcrystalandrecoversfuelwitness`, with “Only one original fuel unit was consumed; surplus remains held.” All 951 unit rows passed. This is the same original assertion already addressed by the reviewed27 fuel fixture, but this uninstrumented old source does not reveal the actual fuel phase at the failure.

The separate original NPC acquisition and unchanged receipt replay passed. All 2,925 original source files were checked against exact source6db. Canonical archives omit compiled class files, so this replay's `workspace_bytes_verified` is false; the original hosted strict result is retained separately. God acquisition and the absence profile were skipped after the earlier failure and remain incomplete.

## Other original outcomes remain distinct

- [The failed 6db rail journey](../phase6-release-journey-6dbf8145/README.md) preserves the complete original log and terminal posture. It shows a selected open opposite-side door, approach and lower-bed descent, followed by a closed native door. The first eligible approach and remaining opening window are unobserved.
- [Client and city components](../phase6-release-rendered-6dbf8145/README.md) passed their original hosted checks. The client log contains 5,687 checks, 653 captures and all three strict successes. City runtime details remain limited to API steps because its one log request returned a transport error.
- [The ferry component](../phase6-release-ferry-6dbf8145/review.json) passed its original runtime and unchanged pause/reopen verifier, with 179 checks and nine captures. These rendered ZIPs have not been independently replayed while the execution environment is unavailable.
- The corrected27 diagnostic's core still failed in its separate NPC acquisition; city and modern passed. Its original [read-only archive inspector](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47258802359) remains queued, so the actual new NPC branch/cause is not claimed.

## Exact rail diagnostic now launched

The [full original journey diagnostic](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47267521775) is queued at `fa2d039415c3fe8a6037664b3ff2b7052ffbe1f7`, tree `a621372cc8cb033540ede2186a84996bc0b64ad2`, sole parent27bb. Source `06a1c43a` and patch `867c1268` have independent static reviews. The complete original 1,936-byte job is copied unchanged in wrapper `70bd5d85`.

Only the passenger test controller changes: it binds selected-body identity before input, recovers onto actual overlapping support, and uses ordinary walking/jumping over the original planner's supported route. Native boarding, ownership, payment, original height rejection, clocks, deadlines, all AIR code and strict verification remain unchanged. Six bounded input observations distinguish the previously unsampled transitions. The actual remaining-door-window risk is still unresolved; queued execution is not qualification.

The complete tree and ordered parent were verified before the ref was created. Every other original base leaf remains identical. [The source/run binding](rail-diagnostic-source-run-binding.json) and [preparation handoff](rail-diagnostic-handoff.json) preserve these exact identities. Earlier cf195/4f8 clearance is superseded and does not qualify this source.

## Remaining closeout

The final combined source must pass all required gates, then its exact immutable alpha.2 release must pass publication qualification. Activation remains a separate change using that actual public JAR in the 16-archive schema3 pack, with released-pack server compatibility and genuine Windows install/update/rollback/resync/repair. No placeholder JAR digest or pack pin was created.

[current-status.json](current-status.json) contains the machine-readable checkpoint. [The previous full PR body](pr190-body-before-status-condensation.md) retains the chronological record before its status description is condensed. Original failed outcomes remain failed.
