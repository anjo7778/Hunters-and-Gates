# Family development contract

Contract version: 1. Read `POWER_PARALLEL_HANDOFF.md` for the exact tested READY
commit and gate state. This document alone does not authorize starting from a
newer, unverified commit. The lead integration branch is
`feature/complete-power-families`; family PRs target that branch.

## Isolation and ownership

Use an independent clone or worktree from READY, never another chat's checkout.
Run Gradle in that clone's `addon` directory. Its ignored `addon/build`,
`.runtime-libs`, generated worlds and evidence belong to that clone. Do not use
real Prism instances, Test Studio runtime data, SAO or MineColonies for tests.
Do not copy credentials, account files, world saves or donor mod JARs into Git.
The active pack remains the published Society 0.5.0-alpha.1. Addon 0.6 is
development source, not an installation or release promotion.

The exact family IDs for each lane are in the handoff and `powers/lanes.json`.
For an assigned `<id>`, ordinary worker changes are restricted to:

| Path | Authored content |
|---|---|
| `powers/families/<id>/family.json` | Existing family definition and optional provider class names |
| `powers/families/<id>/abilities.json` | Native skill definitions and reviewed operator parameters |
| `powers/families/<id>/mastery.json` | Family-specific six-stage useful-outcome challenges |
| `powers/families/<id>/visuals.json` | Family visual descriptions and renderer configuration |
| `powers/families/<id>/design.json` | Intended techniques, Authority/fusion content and limitations |
| `powers/families/<id>/assets.json` | Verified family provenance or references to shared asset IDs |
| `powers/families/<id>/research.json` | Mod-first asset search, decisions, comparisons, gaps and rendered evidence |
| `powers/families/<id>/status.md` | Implemented/tested/pending status, commands and evidence links |
| `addon/src/main/java/com/huntersandgates/families/<id>/**` | Family providers, controllers and client renderers |
| `addon/src/test/java/com/huntersandgates/families/<id>/**` | Family JVM tests |
| `addon/src/gameTest/java/com/huntersandgates/families/<id>/gametest/**` | Independently discovered native GameTests |
| `addon/src/clientTest/java/com/huntersandgates/families/<id>/clienttest/**` | Family client acceptance probes |
| `addon/src/main/resources/assets/huntersgates/families/<id>/**` | Licensed new family models, textures, animations and sounds |
| `asset-library/families/<id>/**` | Family license evidence and attribution documents |

Do not edit `powers/shared`, `powers/baseline.json`, `powers/lanes.json`, shared
Java packages, schemas, generated indexes/aggregates, root documentation,
workflows, release manifests/pins or another family's paths. Existing shared
licensed weapon meshes and generic summon services stay shared. Family
provenance references them rather than duplicating or moving the bytes.
The only legacy art path exceptions are the exact family-owned paths listed in
`powers/baseline.json` under `legacy_asset_paths`; do not expand that list.
Production, GameTest and client-test mods are separate Java modules. Keep
their packages disjoint: test packages must use the `gametest` and `clienttest`
suffixes above. Generation rejects collisions before native launch.

## Generate and validate

Run from the repository root with Python 3.12+ and Git. Use Java 21 for Gradle.
On Windows replace `./gradlew` with `gradlew.bat`.

```text
python tools/family_content.py generate --write
python tools/family_content.py generate --check
python tools/family_content.py owners --lane <lane> --staged
python -m unittest discover -s tests -v
python tools/verify_asset_library.py
python tools/fetch_addon_dependencies.py --full-pack
cd addon
./gradlew --no-daemon -PfullPackRuntime=true build
./gradlew --no-daemon -PfullPackRuntime=true runGameTestServer
./gradlew --no-daemon -PfullPackRuntime=true -PwithoutSociety=true runGameTestServer
./gradlew --no-daemon -PfullPackRuntime=true runClientSmoke
cd ..
python tools/verify_client_smoke.py
```

Generation validates all family fragments, stable saved IDs/names, unique lane
coverage, references and provenance. It recreates the existing runtime schema;
there is no live datapack reload or second registration system. Gradle and CI
reject stale generated files on the lead branch. Family PR CI enforces path
ownership and assembles source-only contributions locally before checking drift.
Generate locally before testing, but stage only
assigned authored paths. The integrator regenerates global outputs once after
merging contributions. Do not commit global outputs to a worker PR. Never use
the lead-only `migrate` snapshot operation to conceal an incompatible edit.
Historical `build_*_techniques.py` scripts are pre-split development tools;
they are not the authoring workflow after READY.

Follow the handoff's mandatory asset workflow before family implementation:
research matching Minecraft mods first and compare permitted online candidates.
Record the source version/files, author, permission, decision and visual/rig/cost
comparison in `research.json`; selected online art needs a visible improvement
over suitable mod candidates. Record native references and existing resources
as such. Keep donor JARs and raw archives outside Git. Research is aggregated
deterministically into lead-owned `asset-library/research.json`, referencing the
canonical asset manifest. The asset verifier checks source/index drift too.
The 74 initial records honestly mark new family-specific research as pending;
they preserve available approved assets and historical exclusions. They do not
claim a search, visual comparison or full family acceptance has been completed.

## Shared owners and extension boundaries

Family modules use the versioned interfaces in
`com.huntersandgates.platform.extensions`. Provider indexes are generated from
family metadata; workers do not edit central switches or service lists.
The [extension API](POWER_FAMILY_EXTENSION_API.md) defines the exact method
contracts, native/client probe lifecycle and limits. Generated indexes verify
that each provider reports the same family as its authored namespace.
Unknown extension IDs/modes fail closed. Providers are trusted reviewed Java,
not arbitrary downloaded code or executable JSON.

The canonical registration definition remains `PowerCatalog.Ability`. The
appended `EXTENSION` operator permits namespaced, validated family handlers.
Handlers run inside `PowerEngine.execute` with a canonical `StepLease`; they
must not call the native skill payment routine a second time. Player mana,
cooldowns and interface remain SLR-owned. NPC selection still enters the
existing native tactical scheduler and fatigue/reserve commit. A handler's
usefulness hook is a bounded decision, not a new ticking AI loop. A failed or
blocked tactic must permit native fallback.

Use `StepLease.permits(actor, step)` before an immediate effect, and revalidate
the lease on delayed ticks. It binds the actor, native character identity,
world, cast session, canonical ability/step, ownership, policy and progression.
Family controllers use the shared leased lifecycle and construct accounting,
finite cells/nodes/targets and cleanup on suppression, policy changes, owner
loss and session/world changes. Do not create independent resource pools,
progression owners or unbounded independently ticking summon armies.

`PowerTargets.hit` supplies native friendship/damage admission and confirmed
useful damage evidence. `PowerRuntime.applyStatus` supplies source-owned
status cleanup; transformations and buffs use reversible shared runtime
leases. `PowerMasteryEvents` records confirmed damage, control, healing,
defense, repair and teleport outcomes. Casts, client claims and idle loops do
not grant mastery. Preserve `PowerPortfolio` saved family records and monotonic
mastery updates. More specialized trial facts need lead review; family code
must not grant Authority or fabricate mastery receipts.

Use existing shared `FormationLayout`/formation controllers, exposure budgets
and loaded collision/target checks when suitable. Fire's existing `FIELD`
operator remains restricted to its reviewed Fire implementation; a non-Fire
controller uses the reviewed family extension seam. It does not widen the
legacy Fire parser or borrow another family's internal mode.

New renderer/entity registrations belong to the scoped family providers.
Client-only classes must not be referenced by server providers. Production
renderers report actual callbacks through `FamilyRenderAudit` during the
disposable client test; a catalogue name or generated image is not rendered
evidence. Add family-specific GameTests and client probes in the paths above.
Record actual captured frames and bounded workload measurements in status.

The reproducible API contribution example is in
`tools/fixtures/family_extension`. Install it only into a disposable second
clone with `python tools/fixtures/family_extension/install.py <clone> --disposable`,
then regenerate inside that clone. It adds a synthetic nine-node Water test
ability and all four family providers without shared edits. It is excluded
from production source sets and is not completed Water content.

## Authority, fusion and advanced capabilities

Only the handoff's 16 candidate families are true Authority eligible. Other
historical capstones retain their IDs and saved names as Master signatures.
Family `design.json` may author trial/mechanic/visual and compatible fusion
content. This is a stable content handoff, not a grant API: fragment custody,
attunement, consumption, Partial/Complete trials and shared fusion execution
remain lead-owned and pending. Never unlock them by setting portfolio fields,
minting fragments, changing native inventory/gold or bypassing world policy.
Use the merged Society commerce/escrow and native character owners when the
lead enables economic integration.

The following requests remain explicit shared work unless the READY record
contains a passing implementation receipt:

| Request | Boundary |
|---|---|
| ELEM-001 | Family-local reviewed controllers may use the extension seam; existing Fire controller and field admission remain unchanged |
| SPAT-001 | Provider/operator/controller/render/test discovery is required for READY |
| SPAT-002 | Delayed relocation must credit an explicit canonical source lease exactly once; no second native cost |
| SPAT-003 | Portal-specific exit support/hazard/dimension policy and traversal revalidation need native acceptance before portals are complete |
| SPAT-004 | Phase recovery when every bounded fallback is obstructed remains a lead safety contract; do not introduce permanent noclip |
| SPAT-005 | General confirmed interception/redirection callbacks need finite source ownership, native hostility and reflection-depth protection |
| SPAT-006 | Custom server-observed trial facts and replay prevention wait for the lead's Authority owner |
| SPAT-007 | Existing native scheduler/resource admission is mandatory; request any missing tactical information rather than replacing it |

These pending advanced features do not block unrelated ordinary family
development. Report dependency-bound content as pending/content-ready, never
fully complete. The lead retains Sans and shared cross-family acceptance.

## Integration procedure

Family forces can call `PowerOperations.externalMotionBlocked(target)` on the server thread before attempting motion. This read-only query blocks live shared root/stasis/soul-lock/suppression/tether/force controls, active dash/phase ownership, and residual source-owned no-AI tags or the binding modifier. Natural `Mob.isNoAi()` alone does not block; a lingering portal or return anchor grants no motion immunity. Null, removed, dead, client-side and off-thread contexts fail closed. A false result grants no mutation permission: retain the canonical lease, native targeting, loaded collision and resistance checks. The query never repairs another source's state.

1. Verify the published READY SHA, clone independently and branch from that
   exact commit using the lane branch in the handoff.
2. Edit only assigned authored paths. Regenerate locally, run the appropriate
   gates and update the family's status with exact source/evidence. Preserve
   all inherited working techniques, tested visuals, skill names and saves.
3. Check the staged diff for credentials, JARs, worlds, generated global
   outputs and other lanes' files. Submit a small PR targeting the lead branch.
4. The lead checks path ownership, merges source commits sequentially,
   regenerates indexes/catalogues and reruns combined native/client/regression
   gates. A source conflict or shared capability request returns for review.
5. Release and Test Studio activation require a separate exact-artifact gate.
   Worker PRs never merge main, overwrite visual/gameplay branches, force push
   or activate pack pins.
