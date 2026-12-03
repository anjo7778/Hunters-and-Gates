# Parallel power-family implementation handoff

Status: **READY for all six parallel implementation lanes**.

Casting-motion clarification (2026-12-01): all six lanes must implement visible
player/NPC casting movement under the contract below. Read the current handoff
on main before the next implementation/review checkpoint; this clarification
does not change the immutable READY source SHA or move any worker branch.

Verified source SHA: `09715a8d83e702d53210b8a11a768352b99ec642`.
Stable branch: `checkpoint/power-parallel-ready`.
Checkpoint tag: `parallel-powers-ready-v1`.
Integration branch / PR target: `feature/complete-power-families`.
[Exact-source hosted gates](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46673219622) passed.

All six sessions may start from this same SHA using separate clones/worktrees
and their assigned branches below. The source SHA precedes this documentation
attestation; its historical local handoff still contains the pre-verification
BLOCKED marker. This published handoff is the authoritative READY decision.
Do not branch from stale main or another session's checkout.

Repository: anjo7778/Hunters-and-Gates.
Lead integration lane: [PR #11](https://github.com/anjo7778/Hunters-and-Gates/pull/11),
`feature/complete-power-families`.
Assignment inventory preserved from power checkpoint `822e35b4b9eb7b8eb0bbbbb687d9e12d6109b0f9`,
catalogue blob `cc74fcc074822786c6b967f39445b9a52863c5bc`: **74 distinct families, 277 registered
abilities**. All 74 IDs are assigned exactly once (73 delegated, one lead).
The inventory checkpoint above is historical; use the verified source SHA at
the top of this published handoff as the implementation branch point.

The lead reconciled main through `70427b8` and visuals through `be6e10d`,
preserving Society 0.5 and the existing power/visual work. All 277 skills,
370 mastery IDs, five legacy aggregate byte streams and 67 asset records are
preserved. The original four awakening defaults and 16 Authority candidates
are unchanged. Fire, Arsenal and Ten Shadows implementation/tests now live
in their corresponding family paths.

Read the [development contract](https://github.com/anjo7778/Hunters-and-Gates/blob/09715a8d83e702d53210b8a11a768352b99ec642/docs/POWER_FAMILY_DEVELOPMENT.md),
[extension API](https://github.com/anjo7778/Hunters-and-Gates/blob/09715a8d83e702d53210b8a11a768352b99ec642/docs/POWER_FAMILY_EXTENSION_API.md),
[source/generator guide](https://github.com/anjo7778/Hunters-and-Gates/blob/09715a8d83e702d53210b8a11a768352b99ec642/powers/README.md) and
[verification record](POWER_READY_VERIFICATION.md).
They define exact allowed paths, the seven family JSON sources, provider
interfaces, disjoint test packages, generation/ownership/build/test commands,
asset research/notice admission and remaining shared-engine blockers.

The verified baseline is 0.6 development source. The installed Studio/pack
release remains Society 0.5; this checkpoint creates no release or instance update.

Start each lane with its assigned branch name:

```text
git fetch origin
git switch -c <assigned-power-branch> 09715a8d83e702d53210b8a11a768352b99ec642
python tools/family_content.py generate --check
```

Generate locally after source edits, stage only assigned authored files, run
`python tools/family_content.py owners --lane <lane> --staged`, and target PRs
at the lead integration branch. Workers do not commit global generated outputs.
All 74 `research.json` files honestly start pending; perform the mandatory
family-specific research before implementation and preserve existing approved work.

## Lane ownership

| Lane | Assigned branch | Families | Exact catalogue IDs |
|---|---|---:|---|
| Lead | `feature/complete-power-families` | 1 | `sans` |
| 1 — Elemental | `power/elemental` | 13 | `lightning`, `crystal`, `earth`, `fire`, `ice`, `lava`, `nature`, `water`, `weather`, `wind`, `darkness`, `light`, `plasma` |
| 2 — Physical and energy | `power/physical-energy` | 12 | `kinetic`, `adaptation`, `bloodcraft`, `poison`, `predator`, `super_speed`, `super_strength`, `ultra_instinct`, `absorption`, `chakra`, `ki`, `nen` |
| 3 — Spatial and field | `power/spatial-field` | 12 | `dimensional_manipulation`, `gravity`, `limitless`, `magnetism`, `portals`, `probability`, `reality`, `telekinesis`, `teleportation`, `time`, `vector_manipulation`, `intangibility` |
| 4 — Summons and weapons | `power/summons-weapons` | 9 | `spirit_arsenal`, `beast_summoning`, `gate_of_babylon`, `puppet_master`, `spirit_contract`, `ten_shadows`, `weapon_morphing`, `weapon_projection`, `necromancy` |
| 5 — Transformations and support | `power/forms-support` | 15 | `angel`, `beast_transformation`, `devil`, `dragon`, `elemental_body`, `phoenix`, `saiyan`, `titan`, `barriers`, `healing`, `purification`, `reflection`, `reinforcement`, `sealing`, `regeneration` |
| 6 — Soul and conceptual | `power/soul-conceptual` | 12 | `ability_theft`, `copy`, `cursed_energy`, `illusions`, `mind_manipulation`, `shrine`, `soul_manipulation`, `telepathy`, `creation`, `destruction`, `divine_energy`, `nullification` |

The assignment is by existing stable IDs, not new family definitions. Existing
Fire, Ten Shadows and Arsenal work is checkpointed and transferred to the
corresponding lanes; preserve the implementations and source-specific evidence.
The lead retains Sans. Each lane owns its assigned family content, not
shared runtime authority. The visual lane and main world/society lane remain
separate. No lane may replace the native SLR/SLHS progression, combat,
inventory, economy or identity owner.

## Lead readiness gate (send to original Codex first)

1. Checkpoint and push current work; inspect outstanding PRs and newest main.
   Merge/reconcile latest main into the lead integration branch, preserving
   the published 0.5 society baseline, roadmap changes, parallel visuals,
   existing skills, saved profiles, policy and all current development work.
   Do not reset or force-push unrelated work; resolve conflicting versions
   explicitly and retain release pins until normal promotion.
2. Separate authoring into family-scoped sources for skills, mastery
   challenges, visuals/configuration, design/status/evidence and family asset
   provenance. Prefer a deterministic generator that assembles the existing
   runtime JSON schema and shared indices from per-family fragments; avoid
   rewriting the runtime loader if a build-time solution suffices. Existing
   monolithic catalogue, shared generators, registries, evidence fixtures and
   asset manifests currently need coordination. Make merged outputs derived
   or explicitly lead-owned; workers generate them locally for tests and do
   not commit conflicting generated outputs. Document exact new paths,
   required commands, contribution and merge procedure in this handoff.
   Add deterministic checks for missing/duplicate IDs, stable native skill
   names, invalid cross-references, source/generated drift, provenance and
   one-owner lane coverage. Preserve all existing registered abilities and
   mastery data, not just the original 223.
   Define family-scoped asset research and provenance paths, deterministic
   aggregation and mandatory asset review/testing for all six workers as
   specified below.
3. Define stable, documented shared extension contracts for ability
   registration, typed operator/controller extension, mastery/outcome credit,
   native costs/cooldowns and NPC AI, bounded formations, visuals, lifecycle,
   world policy/ownership, selective Authority and fusion. Keep common
   controllers, hooks, schema, registration and versioning lead-owned.
   Provide family-scoped implementation locations and independently
   discoverable tests; avoid six workers editing the same switch, enum,
   renderer, Java registration class or shared test matrix. If a new shared
   operation is needed, the worker sends a small contract request with a
   repro/test and expected inputs/outputs; the lead implements or reviews
   it once. Do not require every future operator to exist before unblocked
   lane work can start.
4. Keep true Authority eligibility at the currently authored 16 candidates:
   `sans`, `adaptation`, `vector_manipulation`, `creation`, `destruction`, `divine_energy`, `dimensional_manipulation`, `gravity`, `limitless`, `probability`, `reality`, `time`, `ability_theft`, `copy`, `necromancy`, `soul_manipulation`.
   Preserve all legacy skill IDs, reclassified signatures, and earned
   progression. The lead owns fragment ledger, attunement/consumption,
   Partial/Complete trials and shared fusion engine. Lane owners supply
   family-specific trial/mechanic/visual content through approved interfaces.
   Coordinate NPC fragment access and economic hooks with society; no new
   parallel owner or bypass of mastery/availability, unique ownership or X
   human rank policy. Unfinished shared features remain explicitly pending.
5. Run full existing repository/JVM/native GameTest suites, absent-dependency
   and rendered-client gates, plus deterministic generation, old-ID/save
   compatibility and a clean-worktree family contribution smoke test.
   Preserve genuine source-specific evidence, not simply compilation.
   Publish a reviewable checkpoint and report the exact commit SHA,
   integration branch, allowed file paths, build/test commands, supported
   interfaces, remaining shared-engine blockers and dependency pins.
   Mark READY only when the file split is proven, six lanes can contribute
   independently, and baseline regression gates have passed. Update this
   handoff with the READY SHA; do not claim readiness without evidence.

## Common worker contract

- Wait for the lead's READY commit. Use a separate clone/worktree and branch
  from that SHA, with a unique local runtime/test output directory and
  isolated worlds. Never run tests against the real Prism instance, shared
  mutable Gradle build output, or another lane's client. Don't make multiple
  workers share the same Git checkout. Do not force-push or merge other lanes.
- Read this handoff, COMPLETE_FAMILY_EXPANSION.md, POWER_DESIGN_CATALOGUE.md,
  EXPANSION_STATUS.md, current platform/policy contracts and lead readiness
  instructions. Preserve existing registered abilities/IDs, native skill
  names, assets, saves, default acquisition policy and family identity.
  Implement the assigned catalogue's actual techniques, six-stage individual
  mastery and family-specific mechanical Transcendence, counters, NPC tactics,
  native resource use and optional signature abilities. Do not just rename
  generic operators or inflate damage/cooldown values. Autonomy is optional,
  not a universal template. Use ordinary movement/native combat animations
  where suitable, and licensed family-specific assets and procedural effects.
- Edit only family-scoped source, implementation, assets, provenance and
  tests permitted by the READY contract. Common engine, ownership/portfolio,
  native integration, global schemas/registries/generator, shared renderer,
  global test matrix, global documentation and release files are lead-owned.
  Family-owned additions may include individual authority trial content,
  compatible fusion hooks and optional equipment hooks, but not an alternative
  shared system. Request common changes from the lead rather than duplicate
  them. Work on another assigned family when a shared dependency blocks one.
- Respect native costs/cooldowns, protected civilians/allies, NPC power
  restrictions, worldwide uniqueness, mastery caps, suppression and
  lifecycle cleanup. Implement finite movement/control/construct and
  exposure budgets; use shared formations for many visible nodes, not
  independently ticking armies. Asset provenance and permissions are
  mandatory; no donor JARs, unlicensed assets, test worlds or credentials
  in commits. Do not activate release pins.
- Per-family acceptance: authored moveset mapped to real runtime; all six
  mastery transitions verified from useful outcomes; unique Transcendence
  demonstrated; family-specific counters, player and NPC native usage,
  resource accounting, protected targets, save/rejoin/cleanup and restricted
  access verified. Record exact source and test commands, JVM/native
  GameTests, rendered client evidence and appropriate workload measurements.
  If shared Authority/fusion/UI integration or final balance is pending,
  record the family as content-ready or locally verified, not fully complete.
  Integrator reruns combined compatibility, cross-power interaction,
  visual and performance gates before promotion. A source design or
  compilation alone is not completion.
- Commit small reviewable changes, update only your family status files,
  push to your assigned branch, and submit a PR to the lead integration
  branch, not main. Include family IDs, implemented techniques, outstanding
  shared API requests, test evidence, assets/licenses, migration concerns
  and known limitations. The lead queues merges, regenerates aggregates
  and reruns exact combined source checks; main gameplay and visual lanes
  continue independently. Release in verified waves, not a single massive
  unreviewed merge.

## Player and NPC casting motion — required in all six lanes

User clarification (2026-12-01): active powers must visibly move the caster.
An active cast that leaves the character idle while only particles, beams,
projectiles or summons animate is not visually complete.

- Map active techniques to suitable caster movement: an arm/hand gesture,
  aiming or release motion, summoning gesture, or transformation pose as
  appropriate. Similar techniques may share a fitting animation; a unique
  clip for every skill is not required.
- Prefer compatible existing native Epic Fight/WoM animations or
  permission-cleared source-mod casting clips. Use approved shared animation
  integration and the asset-research/provenance process below. Original
  clips may fill documented gaps through the existing animation system;
  do not create a separate player combat/animation pipeline.
- Synchronize charge, hold, release and recovery where those phases exist.
  Start presentation from an accepted cast and blend/clear it on cancellation,
  interruption, suppression or death. Preserve server-owned damage, costs,
  cooldowns and cast duration. Instant abilities may use a brief gesture
  without an added windup; passives and reactive actions do not need
  artificial casting sequences.
- Preserve aiming, locomotion and native combat unless the ability design
  explicitly requires a movement restriction. Prefer supported upper-body
  or additive motion when moving casts are allowed. Do not force third
  person, add unintended root movement, or replace an ongoing native
  weapon action just to display a cast.
- Family owners supply animation selection, approved assets, per-technique
  mapping/timing and actual runtime evidence. The lead owns shared playback,
  synchronization, blending and interruption hooks. Request missing shared
  hooks from the lead and mark caster animation pending until integrated;
  do not duplicate the runtime or count VFX as a substitute.
- Verify actual caster body/arm motion in third person, supported first-person
  hand/arm presentation and applicable NPC rigs. Check aim, charge/release
  timing, movement, interruption and return to normal locomotion. Humanoid
  NPCs use compatible gestures; nonhumanoid casters use their own appropriate
  rig. A new full-body first-person renderer is not required. Animation
  files or compilation alone are not proof that a cast plays correctly.

This is an implementation and acceptance requirement, not a claim that all
existing skills or the installed release already have casting animations.

## Mandatory asset research and acquisition for all six workers

For every assigned power family, research existing assets before creating new
models, textures, animations, sound effects or visual effects. This applies
to every lane, not only anime-inspired powers and summons. Preserve approved
assets that already work; do not restart completed visual work.

**Default selection rule: prefer suitable assets from existing Minecraft mods.
Use a better-looking asset found online instead if it is demonstrably superior,
legally reusable, compatible with the family's visual identity and practical
to render in Minecraft.** The goal is the best-looking in-game result without
unnecessary asset creation, not importing a donor asset just because it exists.

### Required research and selection workflow

1. Inspect the family's design catalogue, existing abilities, asset-library
   manifest and docs/ASSET_RESEARCH.md. Identify missing models, rigs,
   animations, textures, emissive masks, transformations, beams, trails,
   particles, charging/impact effects and sounds as applicable.
2. Search matching Minecraft mods on their official project pages,
   repositories and releases. Inspect relevant models, textures, animations
   and audio when accessible. Older Minecraft versions and other loaders can
   be considered as art sources; donor gameplay compatibility is not required
   for permitted standalone asset conversion.
3. Compare suitable donor assets with better-looking candidates from licensed
   online libraries and creators. Assess actual model detail and style,
   animation fluidity, visual fidelity to the intended power, texture quality,
   emissive effects, Minecraft scale, rig compatibility and rendering cost.
   Prefer the mod asset when candidates are comparable; choose an online
   alternative when it is clearly better and meets the same technical and
   permission requirements. Different components of a power may use different
   approved sources. A matching donor is not guaranteed to exist.
4. Verify asset-specific permission at the original source and exact
   version/commit before importing, converting or redistributing. A public
   download, personal-use intention, code license or repository visibility
   alone does not establish art/audio permission. Follow the existing
   asset-library admission policy (MIT/CC0; other licenses require documented
   lead review and a compatible policy change). Do not import unlicensed,
   restricted or unresolved assets. Record exclusions and request permission
   where appropriate. Preserve required license notices and attribution.
5. Extract only the approved, necessary files and convert them into our
   standalone renderer, GeckoLib or native-skeleton-compatible formats.
   Record source URL, version, author, permission evidence, original and
   derived hashes, conversion steps and required notices. Keep donor JARs,
   raw archives, unrelated content and donor gameplay classes outside the
   repository and releases. Do not add a gameplay dependency solely for art.
6. If no suitable permitted donor exists, search reputable external libraries
   such as Kenney and Quaternius. Reference native Minecraft/SLR resources
   through existing supported runtime interfaces without copying their files.
   Create original models or procedural effects only for remaining gaps or
   where they produce a better result than the available assets.
7. Verify real Minecraft rendering: models, animation timing, aiming, beams,
   collision alignment, scale, charging/firing/impact phases, sounds, player
   and NPC appearance, visibility and performance. Reuse native Epic Fight
   and WoM animations where appropriate instead of unnecessary custom player
   animations. Do not call a family visually complete solely because its
   abilities use generic recolored particles or because compilation succeeds.

### Research leads by lane (not preapproved donors)

| Lane | Starting points |
|---|---|
| Elemental | Fire, ice, water, wind and earth magic mods; storm effects, crystal constructs and licensed effect libraries. Preserve existing Fire work. |
| Physical and energy | Dragon Block C and other Ki/Ultra Instinct inspirations; Naruto/Chakra and Hunter x Hunter/Nen mods; AcademyCraft for relevant effects. |
| Spatial and field | Jujutsu Craft for Limitless; AcademyCraft for electromagnetism, teleportation and vector effects; portal and field assets. |
| Summons and weapons | Jujutsu Craft Shikigami research; licensed animated creatures and weapon libraries; retain Divine Dogs, Round Deer and Spirit Arsenal assets. |
| Transformations and support | Saiyan and transformation mods; animated dragon, phoenix and beast models; approved Wings rig; defensive and healing effects. |
| Soul and conceptual | Jujutsu Craft Shrine and cursed-energy research; distinctive domain, slash, soul, illusion, creation and destruction effects and audio. |

These are research candidates only, not verified sources of reusable art
or requirements to install additional mods. Preserve existing exclusions
for Iron's Spells, Ars Nouveau, Weapons of Miracles and other restricted
or unresolved sources unless explicit compatible permission is established
and reviewed. Native WoM combat integration does not authorize extracting
its art. When no appropriate donor can be found, record the result and use
permitted alternatives without blocking unrelated families.

### Required evidence and parallel ownership

Every family must have a family-scoped research record using the paths
defined by the lead's READY checkpoint. Include source links, matching
techniques/assets, exact source versions/files when available, permission
evidence, decision (approved/rejected/unresolved/native reference/original),
missing components and selected assets. Document why an online alternative
was selected over suitable mod assets, including its visible improvement and
technical suitability. Record existing approved assets as reused, not new
imports. Include actual rendered comparisons/captures where useful.

The lead must define the research/provenance fragment paths and incorporate
them into the deterministic asset manifest and validation workflow. Workers
own research for their assigned families and may research unblocked families
while shared engine work is pending. Coordinate shared assets and
deduplication with the lead and visual lane; do not independently edit the
global manifest, shared renderer or another family's files. Run the existing
asset verification and production JAR checks through the READY procedure.
Per-family implementation acceptance requires completed asset research,
permission-cleared selected assets, and actual in-game visual evidence, not
just links or a prospective plan.

## Lane-specific focus

- **Lead:** Shared engine and integration; complete remaining Sans work, selective Authority fragment/attunement/trial runtime, authored fusion framework and cross-family verification.
- **1 — Elemental:** Elemental fields, environmental effects, precision and large signature attacks. Preserve the already implemented Fire expansion and finish its acceptance, not rewrite it.
- **2 — Physical and energy:** Movement, confirmed defensive events, physical reinforcement, reactive mechanics, energy control and bounded adaptation. Preserve native Epic Fight/WoM moves and SLR guard/resource contracts.
- **3 — Spatial and field:** Loaded-space-safe portals/teleports, movement, field control, collision/phase recovery, time and reality effects within explicit limits; avoid arbitrary world rewrites.
- **4 — Summons and weapons:** Coordinated formations, licensed summon rigs, autonomous roles, weapon projection and ownership/lifecycle. Preserve existing Ten Shadows Divine Dogs/Round Deer and Spirit Arsenal work. This lane has fewer but asset-intensive families.
- **5 — Transformations and support:** Reversible transformations, native-skeleton compatibility, bounded flight/scale/collision where supported, healing, cleansing, finite defenses, reflection recursion protection, and meaningful non-destructive Transcendence.
- **6 — Soul and conceptual:** Soul/mind controls with bounded duration, illusions, safe copy/theft, conceptual attacks and creation, suppression/cleansing interactions, no recursive copies or restriction bypasses.

## Copyable worker prompts (after READY)

### 1 — Elemental

```text
You are the Elemental implementation lane for anjo7778/Hunters-and-Gates. Read docs/POWER_PARALLEL_HANDOFF.md, the lead's published READY checkpoint, docs/COMPLETE_FAMILY_EXPANSION.md, docs/POWER_DESIGN_CATALOGUE.md and docs/EXPANSION_STATUS.md. Use an isolated worktree and create power/elemental from the exact READY commit; do not start from stale main. Own only these 13 family IDs: lightning, crystal, earth, fire, ice, lava, nature, water, weather, wind, darkness, light, plasma. Elemental fields, environmental effects, precision and large signature attacks. Preserve the already implemented Fire expansion and finish its acceptance, not rewrite it. Follow the common lane acceptance contract in POWER_PARALLEL_HANDOFF.md. Perform the mandatory per-family asset research before implementation: prefer permission-cleared assets from existing mods unless a compatible online asset looks demonstrably better; document the choice, extract/convert only permitted files, and verify the result in rendered Minecraft. Implement visible player/NPC casting motion under the shared casting-motion contract; animated effects or summons alone do not satisfy it. Implement real gameplay and each family's six mastery stages/unique Transcendence, assigned-family assets, tactical NPC use, eligibility checks and test evidence. Preserve registered IDs and existing completed work. For true Authority candidates implement family content only against the lead's reviewed interfaces; do not create an alternative Authority/fusion/progression engine. Ask the lead for missing shared capabilities via a documented request; work on unblocked families meanwhile. Do not edit shared runtime/catalogue outputs, release pins or other lanes' files. Push your branch and open a review PR targeting the lead's integration branch; never merge or publish it yourself. Report exactly what is implemented, rendered/tested and pending. Do not label a designed family complete.
```

### 2 — Physical and energy

```text
You are the Physical and energy implementation lane for anjo7778/Hunters-and-Gates. Read docs/POWER_PARALLEL_HANDOFF.md, the lead's published READY checkpoint, docs/COMPLETE_FAMILY_EXPANSION.md, docs/POWER_DESIGN_CATALOGUE.md and docs/EXPANSION_STATUS.md. Use an isolated worktree and create power/physical-energy from the exact READY commit; do not start from stale main. Own only these 12 family IDs: kinetic, adaptation, bloodcraft, poison, predator, super_speed, super_strength, ultra_instinct, absorption, chakra, ki, nen. Movement, confirmed defensive events, physical reinforcement, reactive mechanics, energy control and bounded adaptation. Preserve native Epic Fight/WoM moves and SLR guard/resource contracts. Follow the common lane acceptance contract in POWER_PARALLEL_HANDOFF.md. Perform the mandatory per-family asset research before implementation: prefer permission-cleared assets from existing mods unless a compatible online asset looks demonstrably better; document the choice, extract/convert only permitted files, and verify the result in rendered Minecraft. Implement visible player/NPC casting motion under the shared casting-motion contract; animated effects or summons alone do not satisfy it. Implement real gameplay and each family's six mastery stages/unique Transcendence, assigned-family assets, tactical NPC use, eligibility checks and test evidence. Preserve registered IDs and existing completed work. For true Authority candidates implement family content only against the lead's reviewed interfaces; do not create an alternative Authority/fusion/progression engine. Ask the lead for missing shared capabilities via a documented request; work on unblocked families meanwhile. Do not edit shared runtime/catalogue outputs, release pins or other lanes' files. Push your branch and open a review PR targeting the lead's integration branch; never merge or publish it yourself. Report exactly what is implemented, rendered/tested and pending. Do not label a designed family complete.
```

### 3 — Spatial and field

```text
You are the Spatial and field implementation lane for anjo7778/Hunters-and-Gates. Read docs/POWER_PARALLEL_HANDOFF.md, the lead's published READY checkpoint, docs/COMPLETE_FAMILY_EXPANSION.md, docs/POWER_DESIGN_CATALOGUE.md and docs/EXPANSION_STATUS.md. Use an isolated worktree and create power/spatial-field from the exact READY commit; do not start from stale main. Own only these 12 family IDs: dimensional_manipulation, gravity, limitless, magnetism, portals, probability, reality, telekinesis, teleportation, time, vector_manipulation, intangibility. Loaded-space-safe portals/teleports, movement, field control, collision/phase recovery, time and reality effects within explicit limits; avoid arbitrary world rewrites. Follow the common lane acceptance contract in POWER_PARALLEL_HANDOFF.md. Perform the mandatory per-family asset research before implementation: prefer permission-cleared assets from existing mods unless a compatible online asset looks demonstrably better; document the choice, extract/convert only permitted files, and verify the result in rendered Minecraft. Implement visible player/NPC casting motion under the shared casting-motion contract; animated effects or summons alone do not satisfy it. Implement real gameplay and each family's six mastery stages/unique Transcendence, assigned-family assets, tactical NPC use, eligibility checks and test evidence. Preserve registered IDs and existing completed work. For true Authority candidates implement family content only against the lead's reviewed interfaces; do not create an alternative Authority/fusion/progression engine. Ask the lead for missing shared capabilities via a documented request; work on unblocked families meanwhile. Do not edit shared runtime/catalogue outputs, release pins or other lanes' files. Push your branch and open a review PR targeting the lead's integration branch; never merge or publish it yourself. Report exactly what is implemented, rendered/tested and pending. Do not label a designed family complete.
```

### 4 — Summons and weapons

```text
You are the Summons and weapons implementation lane for anjo7778/Hunters-and-Gates. Read docs/POWER_PARALLEL_HANDOFF.md, the lead's published READY checkpoint, docs/COMPLETE_FAMILY_EXPANSION.md, docs/POWER_DESIGN_CATALOGUE.md and docs/EXPANSION_STATUS.md. Use an isolated worktree and create power/summons-weapons from the exact READY commit; do not start from stale main. Own only these 9 family IDs: spirit_arsenal, beast_summoning, gate_of_babylon, puppet_master, spirit_contract, ten_shadows, weapon_morphing, weapon_projection, necromancy. Coordinated formations, licensed summon rigs, autonomous roles, weapon projection and ownership/lifecycle. Preserve existing Ten Shadows Divine Dogs/Round Deer and Spirit Arsenal work. This lane has fewer but asset-intensive families. Follow the common lane acceptance contract in POWER_PARALLEL_HANDOFF.md. Perform the mandatory per-family asset research before implementation: prefer permission-cleared assets from existing mods unless a compatible online asset looks demonstrably better; document the choice, extract/convert only permitted files, and verify the result in rendered Minecraft. Implement visible player/NPC casting motion under the shared casting-motion contract; animated effects or summons alone do not satisfy it. Implement real gameplay and each family's six mastery stages/unique Transcendence, assigned-family assets, tactical NPC use, eligibility checks and test evidence. Preserve registered IDs and existing completed work. For true Authority candidates implement family content only against the lead's reviewed interfaces; do not create an alternative Authority/fusion/progression engine. Ask the lead for missing shared capabilities via a documented request; work on unblocked families meanwhile. Do not edit shared runtime/catalogue outputs, release pins or other lanes' files. Push your branch and open a review PR targeting the lead's integration branch; never merge or publish it yourself. Report exactly what is implemented, rendered/tested and pending. Do not label a designed family complete.
```

### 5 — Transformations and support

```text
You are the Transformations and support implementation lane for anjo7778/Hunters-and-Gates. Read docs/POWER_PARALLEL_HANDOFF.md, the lead's published READY checkpoint, docs/COMPLETE_FAMILY_EXPANSION.md, docs/POWER_DESIGN_CATALOGUE.md and docs/EXPANSION_STATUS.md. Use an isolated worktree and create power/forms-support from the exact READY commit; do not start from stale main. Own only these 15 family IDs: angel, beast_transformation, devil, dragon, elemental_body, phoenix, saiyan, titan, barriers, healing, purification, reflection, reinforcement, sealing, regeneration. Reversible transformations, native-skeleton compatibility, bounded flight/scale/collision where supported, healing, cleansing, finite defenses, reflection recursion protection, and meaningful non-destructive Transcendence. Follow the common lane acceptance contract in POWER_PARALLEL_HANDOFF.md. Perform the mandatory per-family asset research before implementation: prefer permission-cleared assets from existing mods unless a compatible online asset looks demonstrably better; document the choice, extract/convert only permitted files, and verify the result in rendered Minecraft. Implement visible player/NPC casting motion under the shared casting-motion contract; animated effects or summons alone do not satisfy it. Implement real gameplay and each family's six mastery stages/unique Transcendence, assigned-family assets, tactical NPC use, eligibility checks and test evidence. Preserve registered IDs and existing completed work. For true Authority candidates implement family content only against the lead's reviewed interfaces; do not create an alternative Authority/fusion/progression engine. Ask the lead for missing shared capabilities via a documented request; work on unblocked families meanwhile. Do not edit shared runtime/catalogue outputs, release pins or other lanes' files. Push your branch and open a review PR targeting the lead's integration branch; never merge or publish it yourself. Report exactly what is implemented, rendered/tested and pending. Do not label a designed family complete.
```

### 6 — Soul and conceptual

```text
You are the Soul and conceptual implementation lane for anjo7778/Hunters-and-Gates. Read docs/POWER_PARALLEL_HANDOFF.md, the lead's published READY checkpoint, docs/COMPLETE_FAMILY_EXPANSION.md, docs/POWER_DESIGN_CATALOGUE.md and docs/EXPANSION_STATUS.md. Use an isolated worktree and create power/soul-conceptual from the exact READY commit; do not start from stale main. Own only these 12 family IDs: ability_theft, copy, cursed_energy, illusions, mind_manipulation, shrine, soul_manipulation, telepathy, creation, destruction, divine_energy, nullification. Soul/mind controls with bounded duration, illusions, safe copy/theft, conceptual attacks and creation, suppression/cleansing interactions, no recursive copies or restriction bypasses. Follow the common lane acceptance contract in POWER_PARALLEL_HANDOFF.md. Perform the mandatory per-family asset research before implementation: prefer permission-cleared assets from existing mods unless a compatible online asset looks demonstrably better; document the choice, extract/convert only permitted files, and verify the result in rendered Minecraft. Implement visible player/NPC casting motion under the shared casting-motion contract; animated effects or summons alone do not satisfy it. Implement real gameplay and each family's six mastery stages/unique Transcendence, assigned-family assets, tactical NPC use, eligibility checks and test evidence. Preserve registered IDs and existing completed work. For true Authority candidates implement family content only against the lead's reviewed interfaces; do not create an alternative Authority/fusion/progression engine. Ask the lead for missing shared capabilities via a documented request; work on unblocked families meanwhile. Do not edit shared runtime/catalogue outputs, release pins or other lanes' files. Push your branch and open a review PR targeting the lead's integration branch; never merge or publish it yourself. Report exactly what is implemented, rendered/tested and pending. Do not label a designed family complete.
```

# Standing continuation instruction (2026-12-01)

The user explicitly instructed all six development chats to continue their full
assignments until documented acceptance, rather than stopping at a component
PR, registered moves or a passing build. The lead delivered this instruction
directly to all six chats. Continue independent permitted work while a shared
contract is pending, report the exact prerequisite/reproduction, and consume
the lead's exact tested delivery when published. Do not duplicate shared owners,
weaken gates, overwrite other lanes or label partial components complete. If
there is no meaningful independent work, report the real dependency and await
delivery. Native gameplay, visuals, earned progression, real persistence/rejoin,
performance and final integration remain applicable acceptance work.

