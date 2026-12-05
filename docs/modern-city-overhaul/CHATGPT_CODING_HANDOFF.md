# Hunters & Gates — Coding handoff for ChatGPT

Prepared 2026-12-05. This is an implementation handoff, not completion acceptance.

## Start here

Repository: `anjo7778/Hunters-and-Gates`.
Branch: `feature/modern-city-overhaul`.
Coding checkpoint before this documentation-only handoff: `26ae06f59cb5455f4e70fa14ed7db054b04c2e9b`.
Local checkout: `E:/CodexWork/ModernCityOverhaul`.
Minecraft 1.21.1, NeoForge, Java21. Keep the existing pinned dependency inventory.

Read `docs/ROADMAP.md` for broader approved scope and future-only exclusions. This handoff describes the CITY lane; it does not certify the completion or current state of every power family. Read other lanes' authoritative source-specific records before making claims. Other power/family Codex chats remain paused. Do not resume them or concurrently overwrite their files without the user's instruction.

## User's current priority

Deliver a complete playable mod, with substantial city gameplay. The user finds small sightseeing previews insufficient. Prioritize complete useful gameplay loops and honest reports over additional screenshots or test totals. Continue the approved modern-city implementation; do not implement content explicitly reserved for later phases.

The original mandatory city requirements are in `USER_REQUIREMENTS.md` and `AIR_MARITIME_AND_URBAN_REQUIREMENTS.md` in this directory. They are implementation requirements. They include modern Korean/Japanese and regional architecture, functional interiors/districts, terrain-aware planning, transport/air/maritime/freight connections, services, economy/property/population integration, utilities, construction/growth and reconstruction. Preserve efficient distant population simulation and physical gameplay near players. Do not count decorative infrastructure or simulation-only vehicles as physical transport completion.

## Existing playable snapshot

Dev006 is READY as a separate local Creative free-roam preview:
`E:/MinecraftTestStudio/ModernCity-Dev-006-Architecture/Open Dev 006.cmd`.

Its immutable runtime and successful native visual source are `6a2c97e444630c69e95f09d1a51497dd6c92b136`. It contains Tellus terrain, CityWorld, Roads, five original building designs, ordinary furnished homes and the three-front market building with eight intact beds, upstairs kitchens/bedrooms, bridges and terrace. It is chiefly exploration/building, not a completed living city. Shops are not operating businesses; complete connected public transport/services/growth in this world remain unfinished. The optional20-cell Macaw shop overlay is still an UNINSTALLED draft.

Keep Dev003/004/005/006 and user saves immutable. Never stop a user-controlled Minecraft session for a test. No test camera, timer or progression grants are installed in Dev006. Complete corresponding CityWorld fork source and its original GPL notice accompany it. See `DEV006.md`.

## Source-specific evidence, not whole-mod acceptance

- `6a2c97e4`: fresh native client PASS63checks /8actual inspected images /385required native view chunks for each world scene /real disk save and new-server rejoin /process exit0. Actual input desktop stayed Default, no input sent or desktop switch. Frozen proof: `work/evidence/city-architecture-6a2c97e4-market-eight-native-views-save-rejoin-pass`.
- `e08699a3`: all12dedicated city CI jobs PASS, run47552966707. Both published native ZIP digests verified, original readers replayed: present1087/absent651native and1002JVM each; architecture14 and street19checks per configuration, allfive buildings included; Roads7cases/5motion reports; facilities9fresh/4reopen checks. Exact archives/readers: `work/evidence/ci-e086-native-street-independent`.
- Production/native architecture inputs are unchanged between that native source and the Dev006 snapshot. Preview/test/doc changes are not new full-city acceptance.
- City Python controls:336executed,2expectedskips. Four player-launch argument controls also pass.
- Normal immutable Dev006 runtime startup PASS on an isolated dedicated-server world copy, exact saved provider/configuration binding, seed9, healthy countries and native spawn/origin retained, ordinary240sbudget unchanged. Proof: `work/evidence/dev006-player-package-smoke-civilization/receipt.json`.
- The legacy startup witness only accepted hg.terrain.1. It now explicitly supports the independently recorded exact `7.3.1+hg.civilization.2/adapter-5-architecture-3-roads-2.0.0` profile, preserving prior defaults and geography assertions. Earlier incorrect work-only entrypoint guard and legacy GUI/terrain-witness failures are preserved separately.
- Broader run47552966735 COMPLETE TRAVEL JOURNEY job now PASSED. Do not infer that the entire broader run passed: native-modern, coastal-ferry and build receipt gates FAILED. Inspect original run/artifacts for exact journey counts; this handoff does not invent them.

## Required failures and limitations

Original failed archives are retained at `work/evidence/ci-e086-combined-failed-components`:

1. Actual native airplane reached its destination airborne, but did not return before the original bound.
2. Native NPC stronger night-vision charge case reports `walletUnchanged=false`.
3. Coastal ferry return failed: disposable passenger died while walking through actual open doors for return_ferry leg1.
4. Genuine God/NPC acquisition receipt gates also failed.

These are existing transport/resource/integration boundaries. Do not independently rewrite integration-owned fixes, bypass native safety, create synthetic boarding, alter clocks, suppress deaths to pass a fixture, fabricate receipts or silently extend bounds. A passing complete travel job does not erase these separate failures.

Earlier single-wide storefront attempts FAILED; native three-close views are a different explicit coverage contract, retaining allfive original scenes. All raw old failures remain failed. Current visual quality still has sparse interiors, oversized simple awnings, plain broad roads and stock building detail. Do not call the full city visually finished.

## System Integration PR218 — provisional and separately owned

At last read, PR218 is OPEN/DRAFT/unmerged:
`5fe3eb48d0fa1c6f9e99b1f4179fda21f7a03fba`.
Tree: `b550592df3d99d1355727c27ccb6c05aba53f161`.
Refresh its current status before relying on this historical snapshot.

Read `INTEGRATION_218_REVIEW.md`. Passing stock-CityWorld parking receipts are source-scoped and do not certify the larger country-aligned hg.civilization.2 construction profile.

Use the existing authoritative systems: CityGenerationProvider/CityProviderServer, CityStreetProvider, NativeStreetRouteFinder/NativeStreetStrip/RoadVehicleRoute, InfrastructureServer/NativeParkingCommissioning/CityLifeService, TransportState/TransportService and WorldInfrastructureRegistry/TransportReadiness. Geometry hints/reservations do not grant route readiness, public property, funds or completed services. Preserve PREPARED/economic/COMMITTED custody, actual payments, tickets, physical bodies, interruption recovery and durable saves. Do not add competing transport, currency, population, property, construction, status or clock owners.

Do not modify PR218's branch, interrupt its tests or independently repair failures assigned to that team. Current interfaces may be inspected/used provisionally. Before final cross-system acceptance, reconcile with the FINAL ACCEPTED source/tree/dependencies/artifacts and rerun combined acceptance. An earlier merge rehearsal found11semantic conflict paths; do not overwrite one side blindly.

NO main merge, production publication/release/tag or managed/Test Studio activation before combined acceptance. Optional private developer previews follow `DEV_PREVIEW_POLICY.md`; they do not activate the production overhaul.

## Local testing and safety

Use E for bulk work/cache/worlds/evidence. Existing selected JDK: `E:/MinecraftTestStudio/prism-sandbox/java/java-runtime-delta`. Preserve user saves and failed/successful evidence. No manual pagefile/security/reboot changes or broad cleanup. Do not take over the user's screen/mouse/keyboard; use CI or the existing isolated non-input native-desktop runner. No SwitchDesktop/input APIs.

Preserve Living Time105minutes (60/35/5/5), native elapsed clocks, payments, cooldowns, collisions, AI and all existing ordinary step/whole-test budgets. Current complete travel budget is the user's approved75minutes, not accelerated ticks. Use narrow affected tests first, then required exact-source combined gates. A Gradle exit0 does not prove a native result passed; independently read native result status and original verifier output.

Useful existing local tools (read before running; preserve unique output names):
- `work/run-city-gradle.py UNIQUE.log ARGS...` — pinned E environment, default6CPU/workers2/no parallel.
- `work/run-five-layout-native.py` — clean tracked source; original14room/19street gates. Room-only mode must never be called a street pass.
- `work/run-isolated-desktop.py` — guarded non-input desktop, exact exported model, fresh native world unless explicitly marked FAILED-WORLD DIAGNOSTIC; freeze inputs during execution.
- `work/freeze-named-city-preview.py` — exact source, original reader, actual images/rejoin/exit0; manual image review still required.
- Ordinary full-pack build: from addon, `gradlew.bat --no-daemon -PfullPackRuntime=true --max-workers=2 --no-parallel build` using the existing E cache/JDK wrapper.
- City reader controls: `python -B -m unittest discover -s tests -p 'test_city*.py' -q`.

These work-only helpers and large native evidence are local, not all tracked in Git. If your ChatGPT environment lacks them, request the specific files/results or use the repository's tracked workflows; do not fabricate replacements or claim tests were run. The handoff ZIP includes compact evidence and source-specific previews, not every world/JAR/log.

## Next coding target

Build a substantial usable city gameplay loop through the existing owners—real city endpoints, legitimate service/route admission, payment, actual boarding/movement/arrival, interruption/reload and clean persistence—against the reviewed provisional interfaces. Keep final acceptance pending the integration owner's delivery. Continue independent functional interiors, roads and city-quality implementation where that delivery is unnecessary. Do not substitute more scenic captures for a gameplay feature.

If code tools/repository access are available, make actual scoped changes and run tests. If you only have a normal text chat, produce small unified patches against this precise branch and state which commands/results still require an execution environment. Never describe generated code as tested gameplay. Preserve original code, native mechanics and all assigned ownership boundaries. Report concrete completed behavior, evidence and remaining blockers without a fabricated finish date.
