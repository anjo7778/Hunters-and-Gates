# Phase 2 — development checkpoint (not release acceptance)

Base: `0ee7d04ae382e763f98d4ac86c9cdd319c1bb141`. Active pack/release remains 0.5.0-alpha.5.
Branch: `feature/phase2-combat-appearance`; current branch version `0.5.0-phase2-dev.2` is a development identifier, not a reserved publication version. Historical results below used their own recorded source version.

For the current continuation and remaining gates, read
[`PHASE2_NEXT_CHAT_HANDOFF.md`](PHASE2_NEXT_CHAT_HANDOFF.md). The chronological
records below retain their original source identities; later definitions are
not automatically passing results.

Current corrected implementation: `e00aa1e2f8aa7c28ad411046caeaf0e93f2b2c8d`.
The [source-bound local checkpoint](evidence/phase2/local-e00aa1e/README.md)
records 347 Java tests, 302 Python tests, client-test compilation and fresh
440/288 full/optional native-server passes with both process exits retained.
The [accepted corrected rendered checkpoint](evidence/phase2/rendered-e00aa1e/README.md)
adds 2,733 checks / 8,495 world frames, 309 general + 39 Phase 2 captures,
readable controls/Appearance and bounded synthetic rendering review. Hosted
PR and direct-e00 builds independently confirm 347/302/440/288; rendered cities
add 474 native city tests and same-world save/rejoin. Both strict independent
city-order seeds, 3 and 23, passed at actual PR merge source `933baf9`, whose
tree independently matches `e00aa1e`. All distinct automated development gates
now have passing evidence, and the complete exact-source push workflow passed
all six required jobs at the final 20:44:26 UTC check. Duplicate PR jobs may
still run. Private Kuro
and physical feel remain pending. Eye blinking is optional, not a completion blocker.

## Implemented in this candidate

- Local singleplayer HD UV PNG selection (64–8192, power of two) and exact slim/classic model choice.
- SAO native skin import design recovered from `anjo7778/sao-mod` at `284763658d64a730f5b440287c7bf10825d528e7`, without importing SAO progression, controls, or floor system.
- Bounded input, actual OpenGL texture dimension check, world-local atomic save, account/cape/elytra fallback, invalid-input rejection.
- Configurable Open Appearance key, deliberately unbound by default. Options > Controls > Key Binds > Hunters & Gates; select Slim or Classic, drop one UV PNG, Restore account skin to reset.
- Native mapping inspection for Agony and Moonless in WoM-present GameTests, independent of optional-absence testing.
- Disposable integrated client smoke fixtures (64 classic, 1024 slim, 8192 slim), armor and held items, native first-/third-person cameras, malformed replacement, real world disconnect/rejoin, original framebuffer PNGs, actual binding inventory and diagnostic frame intervals.

Standalone source-identity checks: the exact committed SkinPngRules.java and LocalSkinFile.java blobs were copied, Git blob hashes matched, compiled using javac 21.0.12.1, and passed 24 independent checks (64–8192 headers, RGBA budget, GPU limit, invalid dimensions/magic, actual 64px PNG read, exact slim/classic persistence, atomic replacement, malformed data rejection). This was not a Minecraft or JUnit run.

Initial CI at 96e0181: 249 Python tests executed; one asset-provenance error (`en_us.json` unrecorded), 248 others without reported error. Build/native/compatibility boot skipped on that failure. Added specific original localization provenance and notice without relaxing any other asset gate; rerun required.

The native mapping probe does not perform attacks. The framebuffer probe does not certify Epic Fight pose deformation, all weapon/armor layers, chest geometry, or camera feel. See the exact source-specific results below. Test fixtures are original synthetic textures; no personal artwork is included in GitHub.

## Dependencies

Development pins retained: Minecraft 1.21.1, NeoForge 21.1.259, Epic Fight 21.17.3.1, WoM 2.0.178. WoM is not present in the managed release.
Parkour investigation: CurseForge ParCool 3.4.3.3 NeoForge file 7760593 (project 482378), Epic ParCool 21.0.0 NeoForge file 7490217 (project 1259252). Actual upstream bytes and embedded metadata were inspected on audit branch commit `74ba64755c1ba0a6bce56c5eea154d429310a8bb`. Epic ParCool declares Epic Fight >=21.14.4, ParCool >=3.4.2.0, NeoForge >=21.1.180 and Minecraft 1.21.1. ParCool contains unresolved version placeholders; actual runtime booted with these candidates. Pins are now recorded in the **development-only** addon dependency lock. Managed pack promotion is not authorized by this evidence.

## Still required before marking complete

- Retain the accepted `e00aa1e` client/build/rendered-city and identical-tree PR seed-3/seed-23 receipts, readable controls/Appearance, shared Sprint/FastRun, options persistence and render-budget evidence. If reconciled implementation changes, verify the affected source again; do not reuse rejected `157e0c2` controls captures as evidence of the fix. The city-disabled control remains a separate diagnostic with 97 differing chunks and `city_audit_acceptance=false`.
- Run the original private Classic/Cinematic model with the [reviewed Windows procedure](PHASE2_PRIVATE_WINDOWS_CHECK.md) and inspect its chest/body, armor, first-person arms, clothing edges and animated poses. The weighted native renderer and recovered Studio formulas are implemented; synthetic native evidence does not certify the private artwork.
- Complete physical keyboard/mouse and subjective first-/third-person camera/combat acceptance, including stairs, low ceilings, tight corridors, obstacles, weapon transitions and casting. Preserve the distinction from automated native-widget and KeyMapping tests.
- Run unit/native/optional/rendered/city-regression gates against reconciled source; publish only a new unused version through RELEASING.md; verify public JAR/checksum; activate only after published-pack compatibility and Windows install/update/rollback/resync/repair checks. Preserve saves, personal settings and other instance.

No Phase 2 completion or publication is claimed by this checkpoint.

## Observed evidence — December 2, 2026

All results below are for their cited historical source snapshots, not the subsequent dependency/test changes. No human acceptance or physical keyboard guard is claimed by the rendered fixture.

- PR head `d918e1eb04dfa85dd1509b820fbfc23b43de74bd`, tested synthetic merge `d7b1c3c3dab148f2f25e59715a76844d986023dc`: [compatibility run 46915792073](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46915792073), 249 Python tests passed, actual currently released pack server boot/tick/save/stop passed. This is not a released Phase 2 JAR.
- [Powers run 46915792037](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46915792037): addon build/unit step passed; standard native job blocked by Minecraft asset CDN HTTP 304 before GameTests, optional absence not accepted; native city fixture executed 468 tests, 467 passed and the new mapping probe failed. City-disabled order control passed.
- Rendered client job 143583507828 in the same run passed, with Epic Fight and WoM loaded, 2483 automated check entries and 6618 world frames. Artifact 15625362009, `result.json` and five original `phase2_*.png` framebuffer captures. All five recorded screenshot SHA-256 hashes matched the downloaded artifact bytes. The synthetic fixture used 960x540 client size, 30 FPS limit, software OpenGL, flat world and native item/armor fixtures. 64 classic, 1024 slim and 8192 slim textures installed, 1024 first and third person, actual new texture after disconnect/rejoin, invalid import preserves selection, account reset passed. Existing power, NPC combat and tournament checks also passed. No custom torso mesh or actual physical controls were verified.

| Texture / view | Import ms | Frames sampled | Mean frame ms | P95 frame ms |
|---|---:|---:|---:|---:|
| 64 classic third person | 1.482 | 47 | 33.298 | 41.619 |
| 1024 slim third person | 4.589 | 40 | 39.599 | 43.673 |
| 1024 slim first person | same import | 47 | 33.691 | 42.279 |
| 8192 slim third person | 370.739 | 31 | 35.013 | 41.653 |
| 1024 slim after rejoin | not timed as rejoin | 47 | 33.136 | 40.668 |

A single decoded 8192 RGBA texture is 268435456 bytes. These capped software-renderer measurements are diagnostic, not physical GPU benchmarks. The captured armor/weapon views are idle snapshots, not animation/clipping acceptance.

### Parkour candidate byte evidence

[Audit run 46916056185](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46916056185), job 143584219660, artifact 15625485763 (`phase2-parkour/dependency-evidence.json` and original native XML/logs):

| Mod | Bytes | SHA-256 |
|---|---:|---|
| ParCool 3.4.3.3 | 1146864 | `023774b63cbacf9f17ea6404a212ec2e4e4f9777f1b7bbaea8fbb62f3f0463db` |
| Epic ParCool 21.0.0 | 387088 | `cb8cd4f6d95f2a0b6e82beab117e36aa1933bdc4693d686395ccd4640e02929d` |

Actual dedicated GameTest server booted with both candidates, executed 434 tests (433 passed, 1 failed) and shut down normally. The XML failure for `weaponmappingsremainnative` is "Attempted to load class net/minecraft/client/player/LocalPlayer for invalid dist DEDICATED_SERVER". This occurs in both parkour and city-only runs. Changed the mapping test to call the typed Epic Fight API instead of enumerating reflective methods; verification of that fix remains pending. Candidate logs contain a dedicated-side client animation mixin warning and a missing optional Patchouli guide-book recipe. Investigate these before promotion. The audit did not perform parkour input.

### Controls observed from the actual client

Shared bindings needing context-aware testing: R (SLR cycle skill / Epic Fight mode), G (Dungeon legion / Society alliance / Epic lock-on / SLS menu visibility), H (Dungeon journal / Society hub / SLS free view), K (Dungeon status / Epic skill GUI), Y (arise / emote), F (offhand / SLS radial), left Alt (power exchange / Epic dodge), Space (jump / triple jump / mover), mouse buttons (vanilla / native skills / combat). Some are intentional context overlaps. The appearance key is unbound. Preserve existing user mappings; new defaults must not silently overwrite personal controls. This inventory excludes parkour, which was not loaded in the rendered run.

### Recovered appearance reference

Recovered the original standalone HD Skin Studio 3.1 source (continuous chest, waist, shoulder, hip and limb deformation and separate clothing geometry) and the SAO native weighted mesh renderer branch at the commit identified above. No user skin or appearance profile was committed. The browser geometry is not a native skeletal mesh and no accepted custom-body renderer has been integrated yet.

## Studio v2 project import checkpoint

The local importer now accepts `.appearance.json` alongside PNG. It reads the embedded PNG, arm model and bounded body parameters (including the original Studio 3.1 Cinematic contour rule). The version-2 world appearance envelope stores these atomically alongside the image and migrates v1 with contour off. The Appearance screen exposes contour and chest-depth controls; all other supported dimensions are set via the Studio export. Unsupported browser-only material, eye animation, lighting, scenery, accessories and camera settings are not imported. No personal skin/profile is included in source. Project import and shape changes require new client verification. The packaging allowlist retains the exact new first-party appearance provenance notice rather than accepting arbitrary bundled files.

### Native contour candidate

The client-only Epic Fight draw hook uses the native ALEX/BIPED triangles, subdivides each shaped triangle, interpolates the original native joint weights, applies the Studio 3.1 body formula in bind space (pixel units and verified forward axis), recalculates surface normals, and uses the native pose matrices. It does not change joint ownership, poses, camera transforms or held-item layers. Native clothing overlays use the same contour and imported shell spacing; alpha-edge side walls/relief are not yet implemented. Covered parts retain their native silhouette when chest/leg armor is equipped to avoid protruding through unmodified armor. This is a CPU mesh path for the selected local profile only; original GPU rendering remains for other actors and shapes off. Ordinary vanilla-model rendering is not deformed; use Epic Fight's native model option. No claim of completed clipping/animation acceptance before actual evidence.

At this historical checkpoint, client smoke imported a Studio-format project via the Appearance screen and required native submitted shaped torso/jacket, first-person arms, armor fallback and saved body settings on reconnect. CI used the original synthetic Slim texture, and the early local instructions also targeted shaped Slim mode. That historical restriction does not apply to the current local verifier. Use the [original Classic/Cinematic Windows procedure](PHASE2_PRIVATE_WINDOWS_CHECK.md), which checks the known project checksum and preserves its selected model/settings. Private captures remain on the local machine; no private texture is committed or uploaded to Actions.

The exact committed BodyShape.java (Git blob `4242bcbebd668f3dd9c25f06d9dc74ff7403a57f`) was compiled locally with Java 21 and compared to the recovered Studio 3.1 fullBodyDeformer/shapedQuad normal formula on 2306 sampled torso/arm/leg surface points at the user's supplied profile dimensions. Maximum absolute coordinate error 4.45e-16 model pixels and normal error 1.12e-13; chest-center forward displacement approximately 0.85 model pixels. This is a numerical comparison, not an in-game private texture test. The earlier back-face assertion was corrected to distinguish the chest projection from the tiny original hip term. A separate CI verifier checks the actual current-source framebuffer hashes, native mesh draw counter deltas, imported settings and save/rejoin. Original JSON copies with Windows duplicate suffixes are accepted by schema, not filename alone.

### Connected alpha-edge shell candidate

Adapted the earlier SAO UV alpha-edge binding (`sao-mod` SkinReliefMesh blob 0b5b2169f6c8cdff4b836048d4c1ba2b734d7047). The bounded mask samples the actual imported texture once (up to four cells per model pixel and sixteen alpha reads per cell); the HD artwork itself remains full resolution. Connected clothing/hair walls bind to exact UV intervals of the subdivided native triangles. Their outer edge is interpolated from the same current posed triangle, and their inner edge uses that triangle's native joint weights and base-shaped inner surface. Armor-covered edges are omitted. This is uniform shell thickness, not full variable-height material relief/bevel/physics. Sub-cell transparency details are approximate; no claim of seamless full-resolution edge geometry or armor deformation. Added synthetic cutout geometry and native submission counters for jacket/sleeves, both views, armor fallback and reload. Personal artwork remains local.

### December 2 verified contour checkpoint (before alpha-edge changes)

[Run 46927451175](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46927451175) at exact `4b52b58acd01c4da491a72e4e9f87de4a0d9ffc0` passed build/unit/package, 434 native GameTests, 282 without Society, all city gates, and 2505 rendered-client checks / 5898 world frames with all four combat/parkour dependencies. Original client artifact 15632672595, all eight screenshot SHA-256s verified. Native renderer submitted 25128 vertices for the unarmored model and 3888 first-person arm vertices; body settings and a fresh GPU texture survived actual rejoin. Software OpenGL capped at 30 FPS: mean 42.42 ms / p95 73.63 ms for shaped third person; mean 34.78 ms / p95 43.77 ms for shaped first person. No physical-input, parkour action, subjective clipping, or private skin Minecraft approval is inferred.

Exact local SkinShellEdges source blob b67542353a2f3f3b7263415e2884c41feaa20697 compiled with Java 21 and passed 18698 checks against the user's original 1024 RGBA texture. Slim mask: 4766 alpha-edge segments; classic: 4570. All wall samples were actual source texels with alpha >=128. 8192 synthetic grid bounded at 1048576 alpha reads. This is local pure Java mask/clipping evidence, not rendered Minecraft acceptance. No private art is stored in GitHub.

Added a narrowly scoped local model-selection hook for normal third-person exploration, front-on contour on/off captures, real synthetic native KeyMapping walk/jump tests, and native Epic Fight client skill API combo requests using actual Agony/Moonless items. Server and client animation IDs must match the native weapon's own mapping. These are new checks, not passing results; they do not replace physical keyboard/mouse guard/parry or native damage/resource cost/parkour acceptance. Native first-person shaped arms require Epic Fight's animated first-person renderer; vanilla first-person retains the imported texture.

### Native traversal test extension (isolated candidate)

Added `NativeParkourProbe` to the disposable rendered-client fixture. The probe reads the pinned ParCool action attachment's public getters through explicit signatures, never calls Action.start/finish or forces poses. The upstream 1.21.1-NF source examined is `alRex-U/ParCool@4d8d2643f11e3c7aab28f525b88643e3aca618cf`; Epic ParCool 1.21.1 source establishes native fast_run and slide living-animation mappings. The actual runtime jars remain the audited byte pins, so the runtime probe must establish their real behavior separately from this source review.

The course exercises sustained fast run and a native slide, crawl through a one-block-high and one-block-wide tunnel (release the rebound key while still under the roof, require persistence and ordinary standing recovery outside), and ascent of native stairs. A temporary previously unused crawl key is dispatched through the native key mapping table and restored. Both client and integrated server observations plus actual same-frame native torso draws, Epic ParCool animation identities for run/slide, and original framebuffer hashes are required. No physical keyboard/mouse, vault, wall-running, guard/parry, all damage interruptions, first-person traversal, or subjective clipping acceptance is claimed by these test definitions. Only the disposable world is changed; managed pack and private skin art are untouched.

### Verified connected shell and native attack checkpoint

[Rendered run 46931241607](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46931241607), source `607e9998b55125647bd1121c3e5acdaefe88eee6`, job 143640137488, original artifact 15632964307. Client passed 2539 check entries / 6470 rendered world frames with Epic Fight, WoM, ParCool and Epic ParCool loaded. All 12 Phase 2 framebuffer hashes matched the downloaded bytes. Native body front capture with 29004 submitted vertices / 1292 edge triangles; first person 5136 vertices / 416 edge triangles; full armor fallback 1416 vertices / 0 edge triangles. Body contour off/on captures used the same synthetic texture and front camera. Walking in ordinary mode displaced 0.83229 blocks with eight native torso frames; jump rose 0.75320 blocks with three native torso frames; normal landing followed. The native client skill API executed `wom:biped/combat/agony_auto_1` and `wom:biped/combat/moonless_auto_1` on both server and client; both recovered. This establishes one native basic attack per weapon, not the complete combo sequence, innate, guard/parry or physical input. Save/rejoin and earlier power/tournament checks passed. Software OpenGL, capped 30 FPS: front contour mean 37.13 ms/p95 47.88 ms; shaped first person mean 33.52 ms/p95 43.56 ms. Synthetic fixture only; personal skin remains private. Native 434/434 and optional absence 282/282 GameTests, 249 pack tests, packaging, city-disabled control and rendered city job passed at the time of this record; independent city-order checks were still running.

### Control audit and non-destructive remapping

The actual combined client key inventory from this run confirms additional conflicts: C = SLR ability 2 / Crawl / HideInBlock; R = SLR skill cycle / Epic Fight mode / ParCool Breakfall, Dodge, HorizontalWallRun; right mouse = vanilla use / SLR / Epic Fight guard / ParCool ClingToCliff, RideZipline, WallSlide, Vault, HangDown. Space combines jump, triple jump, mover and WallJump; left Ctrl combines sprint and FastRun. ParCool P entries have distinct modifiers, so bare-key grouping is only a review aid. All alphabetic keys are already assigned in the tested pack. Recommend rebinding Crawl and HideInBlock separately from C and moving the ParCool R actions away from SLR/Epic mode; keep sprint/FastRun together if intentional and preserve native guard on right mouse by choosing a dedicated traversal key for the five contextual right-click actions. Native options let the owner choose individual bindings. The unused F6–F10/keypad candidates in this disposable profile are not globally guaranteed free (vanilla hardcoded keys and personal settings can differ). The new course chooses an unused mapping at runtime, tests it and restores it. No production defaults or saved user options are overwritten. Verifier unit fixtures are deliberately synthetic and cannot be represented as actual gameplay evidence.

### Native action / power cast arbitration candidate

The pinned SLR 1.3.3 contract documented in SLR_INTEGRATION.md starts a native cooldown even when the executor marks noEffect(). A new narrowly scoped registry HEAD preflight intercepts only recognized, learned, eligible Hunters & Gates family abilities during native Epic Fight action lock or a synchronized ParCool full-body action. Refusal is handled (true) before SLR creates a cost/cooldown transaction, and never bypasses tournament suppression. Other native skills, deactivation, costs, and cooldown ownership are unchanged. The optional typed ParCool adapter reads the actual action attachment; absence is allowed. Ordinary fast running/swimming, input readiness and quick turning do not acquire the full-body cast lock. Unknown active traversal actions are conservative locks. Crawl, slide, vault and other full-body actions finish normally before a new cast; no action is forcibly canceled. Existing executor guard remains a defensive fallback. ParCool is now a pinned compile-only dependency even for the minimal development fixture, not a managed-pack installation change.

Added pure traversal policy tests and real registry GameTests for guard and native crawl state (fixture-only action start/finish, not physical input), including no mana/cooldown/effects on rejection and ordinary paid execution after recovery. The separate audit exercises both full and ParCool-absent development runtimes. These are candidate implementation/tests, not yet passed runtime evidence. The actual rendered course remains the independent proof of native traversal input and pose behavior.

### Native defense acceptance extension

Added four dedicated native GameTests on isolated `phase2/native-defense`: actual frontal iron-sword GuardSkill damage, timely native ParryingSkill damage, rear hit against a held front guard, and a native Roll request with empty versus full stamina. The fixture uses real survival ServerPlayer state, native guard/dodge slots and requestHold/requestCancel/requestCasting, actual mob-attack damage entering the living hurt pipeline, and a read-only context-aware observer after native guard resolution. No synthetic BLOCKED/parried outcome is supplied. The Kinetic observer must credit actual native blocked damage exactly once and must not credit a rear hit. Native stamina and selected native animation are logged. These definitions require the pinned-runtime audit to pass; they are not physical-input, in-game camera or all weapon guard/parry acceptance. No production skill grants or managed-pack changes.

### Verified traversal, native defense resolution and action arbitration

- [Focused traversal run 46932745776](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46932745776), source `052319492379ba4c4b472e3fd490af40f1d4d983`: 2568 checks, 7662 world frames, four native parkour framebuffer hashes verified (artifact 15637126144), fast_run and slide native bridge animations, released crawl input under a one-block roof, server retained crawl at height .6 and recovered standing at 1.8, stairs +1 block, temporary F6 binding restored. Full PR source `69f84b33c8e36250ccc2e2fbfc186476a9d90231` [run 46932776027](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46932776027) passed all build, packaging, client and independent city gates. Synthetic input and texture only.
- [Native defense run 46933980030](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46933980030), exact `60154a321769a42f396ffc0c27e26b488568740c`: 438/438 required native GameTests passed. Guard: 15 → 14.7 stamina, 6 Kinetic energy from 12 blocked damage, native `epicfight:biped/skill/guard_sword_hit`; parry: 15 → 14.95 stamina, 6 energy, native `guard_sword_hit_active1`; rear hit: native SUCCESS, zero Kinetic credit. Native Roll rejects zero stamina, paid roll costs approximately 4 (15 → 11.000004), native `epicfight:biped/skill/roll_forward`. The first attempt failed four new checks due to mock login/damage initialization and zero cost; a joined native actor and direct native tryHurt resolution corrected three, and null-safe comparison of initial animation fixed the remaining fixture error. These are native resolution results, not a complete logged-in health transaction.
- [Native cast arbitration run 46933556459](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46933556459), exact `b28883b39cbab9836dc176b3d1ab37a430664380`: both full and minimal (no ParCool/WoM) jobs passed, 436 native GameTests each, including no native mana or cooldown consumption on a refused guard/crawl overlap and paid cast after release. Optional-absence path remains native. The cast lock only applies to already learned eligible contributed powers; tournament policy still precedes it.

Both accepted isolated code paths have been reconciled into the Phase 2 candidate without their branch-only audit workflows. The combined source requires its own full verification. Logged-in defense, full chained attacks/innates, remaining camera and traversal cases, private texture in Minecraft, managed dependency promotion and delivery remain separate gates. No release claimed.

### Logged-in defense extension

The isolated client fixture temporarily equips the native learned-skill containers for Guard, Parrying and Roll, synchronizes them to the actual integrated client, uses previously unused configurable native KeyMappings, and restores the original mapping and equipped slots. A real spawned mob is the damage source for a call to the logged-in player's actual hurt path. A read-only incoming event observer records the native block/parry outcome, health and stamina; the server waits for the actual held skill before striking, including the native parry re-arm interval. Rear damage must actually reach health. The client must submit native shaped torso or first-person arm geometry in the matching rendered frame; no native pose or animation is forced. Roll must use the native animation and stamina cost and return both sides to normal combat. This is synthetic KeyMapping input in a real client, not physical hardware or subjective feel. Test definitions require a separate successful run before acceptance.

### Verified actual logged-in native defense

[Run 46934246198](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46934246198), exact source `8b1f7e068fe5c600716e19dafe20dbfe3b65995f`, artifact 15636824528: 2600 automated checks and 7923 rendered world frames. All four original defense PNGs matched recorded SHA-256. Actual survival player's real hurt path resolved guard and timed parry (12 damage refused, health 20→20, stamina 15→14.7 and 15→14.95); rear attack delivered 4 damage and synchronized health 20→16. Roll consumed approximately 4 stamina (15→11.000004) and matched `epicfight:biped/skill/roll_forward` on client/server. Matching guard and active-parry animation IDs, same-frame shaped torso/first-person arms, and native release/recovery passed. Temporary guard F6 and dodge F7 restored original mouse-right and left Alt. Synthetic native KeyMapping input, no physical hardware or human feel claim. This is source-specific evidence for the isolated branch, not a combined-source release.

### Native weapon chain extension

The prior real client proved each weapon's first neutral attack and exposed the exact pinned mapping (Agony four neutral attacks + dash/air, Moonless three + dash/air). The new candidate drives all neutral entries in their native order through successive normal client skill requests, waits for native attack permission on both sides, and records the actual distinct server/client animation IDs. No counter, cooldown, animation, pose, or progression is reset between attacks. The last native rendered frame is retained and the verifier requires the complete mapped sequence. Also records the actual equipped innate slot, class, resource, activation and cost from each weapon capability; innate execution remains a separate acceptance gate. These checks are not yet passing evidence.

### Native innate activation extension

The complete neutral chains passed 2597 checks/7065 world frames in run 46934611714 at d89d08b98430870998babdb98e267a35c301e5c5; both original equipped innate slots were observed: Agony (wom:agony_plunge, 100 weapon charge) and Moonless (wom:lunar_eclipse, 160 weapon charge). The new client probe seeds one charge and full native stamina in the disposable survival fixture using the native Skill API, sends each actual native innate request, requires non-combo WoM animation and real stamina or charge payment, matching client animation/native mesh, capture and normal grounded recovery. No production grant, invented animation, simulated damage, earned charge claim, or mastery/family kit claim. This is an unverified extension until the exact new run succeeds.

### Actual obstacle and camera extension

New isolated client fixture approaches a one-block solid wall using real ParCool fast-run input and requires actual Vault state on both sides, an Epic ParCool native vault animation and physical clearance/landing beyond the obstacle. No forced pose or action start. A separate native camera probe compares actual unobstructed third-person distance with the camera's response to a solid wall placed behind the player, then checks first-person movement/weighted arms and a native player turn synchronized to the server. Camera positions and original screenshot hashes are recorded. This is automated camera geometry and traversal proof, not human visual/comfort approval. The new definitions must pass their own runtime tests.

### Camera obstruction correction after failed actual run

[Run 46934805882](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46934805882) at `d19fbf5d2c84d4ba2ed907008d7c6343be1c0e56` reached the actual vault: native `epicparcool:biped/vault_forward`, native client/server action observed, maximum ascent 1.66838 blocks and server standing exit z=10.97969 beyond obstacle z=8. Original failed-run artifact 15636512291 retained. The same run failed at the strict camera block-cell check after unobstructed distance 4.0: the wall moved the native camera inward but its position fell in the solid wall cell. The failure frame shows a close view of the player, so this may be native exact-surface precision rather than visible deep clipping. The production correction keeps a small .08-block positive clearance along the real visual collision ray after native camera setup, without extending zoom or changing angles, lock-on, first-person or unrelated cameras. The original strict obstacle assertion is retained and now reports exact positions on failure. Native correction requires a fresh rendered run; no passed camera result is inferred from the failed run.

### Camera boundary correction follow-up

Run 46935123283 failed strict camera obstruction after the first viewport event correction: actual eye (0.5,82.62,0.5), camera (0.5,82.62,-1.00665), inside stone block z=-2 by 0.00665 block. The fixture is not relaxed. A native Camera.setup return hook now also performs the same inward-only clearance using physical collider shapes, independent of the camera detached flag; first person, spectator, sleep and nonlocal cameras are still excluded. The new source requires its own actual rendered run.

### Consolidated Phase 2 candidate

Reconciles independent live defense, native weapon chain/innate, and obstacle/camera test sources with the verified native action arbitration candidate. Camera setup-return correction and paid innate execution are new unverified candidate changes. Full exact-source acceptance, private profile/physical control review, and separate release activation remain required. This is not a completed release.

### Actual hand lifecycle and interruption extension

New isolated client tests use a temporary unused vanilla swap KeyMapping, native sword ownership (mainhand -> offhand -> mainhand), actual mirrored offhand combo request, and original native attack mapping observed on both sides. The interruption fixture sends a real mob damage source with native Epic Fight LONG stun/impact while a native attack is in action. It requires actual applied health damage, native hurt/rejection state, matched rendered animation, and ordinary attack recovery afterward. Test-only equipment and key binding are restored. The existing independent tournament lease packet probe now waits for residual native effects to expire before issuing its actual lease, rather than overriding admission policy; the original admission assertion remains. These are new definitions, not passing results. The independent camera run 46935406844 passed vault, obstruction, native turning and first-person movement, but failed later at the existing tournament admission when an active potion/power effect remained. No full run success is claimed.

### Verified initial native innates and camera correction; remaining integrated verification

- [Weapon lifecycle run 46935476457](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46935476457), exact `4d98355394f80bae42067aa19bda66c74cadda2b`: 2613 checks, 7091 world frames, original artifact 15637228164. Agony's native `wom:biped/skill/agony_rising_eagle` consumed 8 stamina (15→7); native charge stayed at 1. Moonless's `wom:biped/skill/moonless_lunar_echo` consumed its single seeded charge (1→0) with stamina unchanged. Original client/server animation IDs and both screenshots matched, and grounded recovery passed. Initial activation only; no earned charge or secondary-stage claim.
- [Camera run 46935406844](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46935406844), exact `b5f840d1ff35d6ff4e0d8d749e262c5e9bbe4631`, partial artifact 15635808542: the strict camera checks passed, unobstructed 4.0 blocks → obstructed 1.42 blocks, actual eye/camera positions outside the wall with .08 clearance, first-person distance .08313 blocks, synchronized turn 90°, native vault ascent 1.66838. All three camera screenshots match the recorded SHA-256. The later tournament lease failed due to an active effect; the full run was not successful. The independent lease test now saves/replaces its prior combat gear with its intended neutral tablet loadout before waiting for the unchanged production eligibility rule. This allows equipment-related passives to expire rather than continually refresh. It records initial effect IDs/durations and the remaining rejection reason. No effects are erased to make admission succeed, no admission rule is changed, and the original actual lease assertion remains.

### Consolidated client regression diagnosis

Run 46935558361 at `269801c5702e19519ec48170fcb6244521a5eebe` passed build/native/optional gates and reached all new innate, camera, traversal and logged-in defense checks. It later timed out on the existing `weapon_projection_authority` gallery framebuffer, despite native mana payment (11000→9020) and actual source sword/barrier draws. Failed artifact 15635199579 shows a maximum visible sword age of 4 against the unchanged minimum of 6; no assertion is relaxed. The disposable formation target is moved to 12 blocks within the original 70-tick lifetime/8-tick charge/1.6 speed, with a synchronized native origin and aim check and additional real server construct diagnostics. This is test-only placement, not production balance/geometry or effect lifetime. New source must demonstrate the original gallery capture and all other checks.

### Explicit native control review candidate

The existing pause-menu **Hunters & Gates Settings → Controls** entry opens a paginated review of real current native bindings. It also links to Minecraft's native **Key Binds** editor (keyboard, mouse and modifiers) and the existing **Appearance** screen. Opening or refreshing the review does not change controls. Each suggestion displays its current and proposed input and the overlapping action; the player selects suggestions and presses **Apply**. Defaults are not silently changed.

The planner reads every registered binding, actual NeoForge modifier, and pairwise conflict-context relation. It retains the native attack/innate, guard/use, jump/mover, sprint/FastRun and contextual ParCool traversal groups; independently customized traversal bindings stay separate. Specific C/Crawl/HideInBlock, R/mode/cycle/traversal, Alt/dodge/exchange and right-mouse/guard/traversal collisions receive reviewed alternatives when free inputs exist. Existing custom and unrelated mod bindings are never taken. Suggestions avoid hardcoded game keys, modifiers, F10 and occupied inputs; exhausted/ambiguous cases remain visible for native Key Binds customization.

Apply revalidates the complete preview snapshot and every selected destination before mutation. It preserves the original options bytes, invokes Minecraft's native options writer and verifies all current bindings, prior unrelated option rows and the native sound/model/fullscreen tail. A failed or incomplete write restores both the changed bindings and the original file, with exact byte verification; a failed disk rollback retains a local recovery copy and reports that failure accurately. Undo applies only to unchanged groups from the latest Apply; it preserves later personal edits and skips an old input that has acquired a new conflicting occupant. A duplicate native mapping registration disables the unavailable review while retaining the native Key Binds, Appearance, Refresh and Done controls.

The pure planner, seven file-transaction regressions and responsive settings-layout tests pass locally. The separate `ControlReviewProbe` defines real native-widget checks at wide and compact scales, pagination, duplicate-inventory recovery, stale-preview rejection, complete native file persistence, safe Undo, return navigation and original framebuffer captures. These definitions require actual hosted rendered-client execution before acceptance; no physical keyboard/mouse or completed release is claimed.

### Combined saved baseline verified during continuation

The combined client in [run 46939163785](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46939163785), job `143668955394`, passed 2,701 checks and 7,610 rendered world frames. Its actual source was PR merge `3dcabbfa1addc1b275627daa2f2e24d8dc5d1145`; GitHub's Git objects confirm that this and branch head `e144dcb72121b14441acb6cdfe679b14264391a1` share tree `aa15f9185d0b29d0ac4783d3df693947b60f7fcd`. Downloaded artifact `15640239088` passed the original strict Phase 2 verifier and all 31 Phase 2 framebuffer hashes. The [durable receipt and selected original frames](evidence/phase2/combined-e144dcb/checkpoint.json) retain the source boundary. Native hand swapping, damage interruption/recovery, camera obstruction, initial innates, parkour, save/rejoin and the previously failing power gallery all passed together. Full native and optional-absence jobs at the same branch source passed 440 and 288 required tests respectively. These results precede the new control-review and renderer-budget changes.

### Bounded dense-overlay rendering candidate

A valid 1024 PNG with four-texel alternating alpha cells produced 68,457 bound wall segments against the existing 32,000-segment limit when tested against the pinned native slim mesh UVs. Previously, the thrown limit exception prevented caching, so visible frames repeated the expensive preparation and fell back to an unshaped native body. The current cache preserves the chosen body contour and textured clothing surfaces while omitting connected side walls when their budget is exceeded. Both the bounded fallback and unsupported-preparation failures are cached for the selected mesh/skin/settings/armor. Changed selections permit a new preparation; reset, import and world disconnect release cached geometry.

Imported `layers=false` now also hides the outer layers when body contour is disabled. Contour-off profiles with ordinary enabled layers keep the previous native rendering path. No hitbox, armor item geometry, weapon skill, native animation or resource cost changes.

The new `Phase2RenderBudgetProbe` imports the dense synthetic image through the real importer, requires shaped native body/clothing submission and 30 subsequent rendered frames without another preparation, then checks contour-off layer hiding and recovery to ordinary connected clothing edges after restoring the selected project. Four original framebuffers and same-frame geometry/caching counters are required. Unit checks and client-test compilation have passed; these new native definitions still require their own successful combined runtime before acceptance.

### Exact private-profile verification support

The local native fixture now preserves a selected Classic or Slim project and records only its file/embedded-PNG hashes, byte counts, dimensions and effective body settings. It checks the actual saved appearance envelope after import and real reconnect, rejects a profile changed during the run, and retains every earlier native geometry, edge, combat, traversal and camera assertion. The original user's Classic 1024 Cinematic file was compared through the production Java parser and independent Python parser: both identity hashes, model, resolution and all 12 effective body fields agreed. That is parser evidence, not a Minecraft render of the private artwork.

`verify_phase2_appearance.py --local-profile --expected-source <commit>` requires the exact locally selected `HG_PHASE2_APPEARANCE_PROJECT`, a real 40-character tested source identity and private source/hash/settings correspondence. It refuses any presence of `CI` or `GITHUB_ACTIONS`. Ordinary CI remains fixed to the original synthetic project; the private mode cannot substitute for its baseline texture tests. The new independent controls and render-budget validators reject incomplete native receipts. The 35 focused Phase 2 verifier tests passed before integration; their synthetic receipts are tests of the verifiers, not Minecraft evidence. See the [private local test handoff](PHASE2_NEXT_CHAT_HANDOFF.md#local-private-profile-verification-command).

### Combined 157e0c2 local checkpoint before hosted results

Implementation commit `157e0c2c566b0ee88dc69f3dda47adcf1ecad189`, tree `d463dea528490c71141900ca2d1d5970485f6f6e`, passed the full build and client-test compilation, 344 Java tests, 285 Python tests (36 focused Phase 2 evidence checks), all 440 required native GameTests and all 288 native tests with optional Hunter Society absent. The separate native XMLs contain zero failures and zero skipped cases; both servers saved and shut down normally. The result collector passed unit, native, optional-dependency and family coverage checks. The [local source-bound receipt](evidence/phase2/local-157e0c2/checkpoint.json) records hashes and the distinction between directly retained process exit metadata and observed complete native reports.

The public branch and open draft PR #54 contain this implementation. At 19:08 UTC on December 2, GitHub had not created a current-source check suite or workflow run, including after a single recorded draft close/reopen. The unchanged workflow definitions and matching branch/path filters give no source-side explanation. GitHub's ongoing [Actions/Webhooks incident](https://www.githubstatus.com/incidents/121bhnw0ptrb) reports workflow delays and paused background processing; that is consistent with the delay but is not proof of its individual cause. New hosted native GUI/render-budget/city captures remain pending. Private Kuro rendering is separately blocked by the unavailable local display socket. No release, merge or managed-pack activation is claimed.

### Rendered 157e0c2: structural pass with rejected controls

The delayed [push run 46948313681](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46948313681) completed its build and rendered-client jobs successfully. Client job `143702541932` tested exact source `157e0c2c566b0ee88dc69f3dda47adcf1ecad189`, tree `d463dea528490c71141900ca2d1d5970485f6f6e`, and passed **2,729 checks / 7,588 world frames**. Original artifact `15643198402` is 60,042,398 bytes with SHA-256 `337477c0fc76134e0749b61e6de6dde36122fe2471aef5522c4f9341f2fefd0c`. Both source-matched independent verifiers passed after download. There are 309 general framebuffer captures, 38 Phase 2 framebuffer captures and five synthetic fixture PNGs. The [compact receipt and seven original captures](evidence/phase2/rendered-157e0c2/README.md) preserve the exact report/archive/verifier hashes without retaining the full archive or raw logs in Git.

**The controls result is rejected despite its structural automated pass.** All three retained controls captures show blurred custom titles/descriptions beside crisp native widget labels. The actual 17-change proposal also moves `key.parcool.FastRun` from left Control to End because of Enable Parcool on Ctrl+P, separating it from the intended shared Sprint carrier. Native inventory, file persistence, Apply/Undo, personal-edit preservation, stale rejection and original restoration assertions passed; those assertions did not prove readable text or sensible modifier-carrier recommendations. Rendering-order/flush and narrowly scoped planner corrections are being implemented. New exact-source native results and readable wide/compact/paginated captures must prove those changes. The old controls images must never be presented as accepted post-fix evidence.

**The four budget captures were cleared for the recorded synthetic cases.** The native bounded fallback preserved shaped body/clothing surfaces with no connected side walls, then rendered 30 additional cached torso frames without another preparation or fallback. Five contour-off/layers-hidden frames submitted no outer vertices; five recovery frames restored the selected synthetic project and connected clothing edges without another failure or fallback. All four original hashes and same-frame native draw deltas passed. This is a limited assistant visual review, not human camera/combat feel, physical keyboard/mouse testing or private Kuro acceptance.

At the final read-only poll at 19:30:24 UTC, all four push city jobs remained queued; replacement PR run `46949307695` had seed-3 city comparison running, and its other jobs and compatibility run `46949308030` remained queued. This checkpoint does not claim current-source city completion or any result from the controls fixes. The [current handoff](PHASE2_NEXT_CHAT_HANDOFF.md#rendered-157e0c2-automated-pass-controls-rejected) records the pending corrective-source gate. No merge, publication or managed-pack activation is claimed.


### Accepted corrected e00aa1e native client and bounded visual review

Exact-source push client job `143731200949` in run `46956167716` passed **2,733
checks / 8,495 world frames**. Artifact `15648228361` (60,360,902 bytes,
SHA-256 `bc56222210116289b77aeab7c8be0fb661662cdaefffdf69e09e70fd0d5ea48a`)
passed both independent source-matched verifiers. It contains **309 general +
39 Phase 2 original captures** and five separate synthetic input PNGs. The
[eight retained original controls/Appearance/budget captures](evidence/phase2/rendered-e00aa1e/README.md)
passed bounded assistant visual review. Text remains sharp at both recorded
scales and the second compact page. Sprint/FastRun retain Left Ctrl throughout
all native snapshots and saved options; Enable ParCool alone moves Ctrl+P to
Ctrl+End for its primary-key conflict. Personal edits, stale rejection,
original restoration and native navigation passed. Rendering retains the
one-preparation/one-fallback bound, 30 cached torso frames, five hidden-layer
frames and five restored-project recovery frames.

The independently downloaded PR build used `933baf9aaf2585b31d09913721c8cc9aa3c8bf1c`,
whose tree matches corrected `e00aa1e`; original XMLs confirm **347 Java / 440
full native / 288 optional-absence** tests and the job log confirms **302 Python**
tests plus collector/package/upload success. Rendered-city job `143731201118`
passed **474 city native tests**, 58 client checks and same-world save/rejoin,
with all five saved block hashes and road topology retained. The city-disabled
control is diagnostic only: **97 of 98 chunk hashes/counts differ** and
**`city_audit_acceptance=false`**. The direct-e00 build subsequently confirmed
the same 347/302/440/288 totals in job `143731200505`, with original log,
collector and development-package metadata corroborated.

Both independent city-order seeds subsequently passed strict downloaded-artifact
verification at **20:32:40 / 20:33:25 UTC on December 2**. Their actual checkout
is PR merge `933baf9aaf2585b31d09913721c8cc9aa3c8bf1c`, with the same Git tree as
`e00aa1e`; source identities remain separate. Seed 3 job/artifact
`143731216715` / `15650400567` and seed 23 job/artifact `143731216539` /
`15652020038` each establish two fresh worlds, 98 matching full-height chunks,
196 FULL requests, six captures and 467 checks, with 5,366 / 5,431 frames.
These compare the recorded reversed regional discovery/request orders, not
every internal scheduler order or human transport/visual acceptance. All
distinct automated development gates now have passing evidence. The subsequent
20:44:26 UTC check confirmed the entire exact-source push workflow `46956167716`
succeeded with all six required jobs successful and publication skipped.
Duplicate PR jobs remained separate and partly pending at that observation.

Private Kuro and physical feel still need separate acceptance using the
[current Windows handoff](PHASE2_PRIVATE_WINDOWS_CHECK.md); blinking is optional.
No merge, publication or managed-pack activation is established by these
development results.
