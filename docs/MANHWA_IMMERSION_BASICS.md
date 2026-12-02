# Manhwa immersion basics — isolated development lane

Requested 2026-12-02. Extend the existing original-world project with recognizable
Solo Leveling roles, props and basic interactions. Do not expand into a full
police/military simulator or create competing population, Gate, economy, power,
progression or transport owners. Agriculture/food/hunger is deferred until the
current Phase 4 work is accepted. No pack activation or dependency changes in
this initial commit.

| Work | Minimal acceptance |
| --- | --- |
| Conventional weapon immunity | Zero damage to magical beasts regardless of rank or the shooter's awakening; audit every native and optional damage path. Conventional firearms remain useful against appropriate ordinary targets. Awakened human durability is a separate undecided rule. |
| Police / military | Automatically generated personnel, uniforms and conventional equipment; local patrol, Gate cordon, evacuation, basic incident response. In desperation an NPC may try ineffective weapons; no forced damage, stun or aggro. Awakened personnel retain jobs and use their own eligible abilities. |
| Association | Use existing nine departments, actual staff and available responders. Provide visible employees, investigators, inspectors, security and assessment equipment. No invented duplicate roster. |
| Gate workforce | Reuse native extraction, raid and item owners for miners, collectors and porters, with actual rewards and safe access; simple work animations and clothing. |
| Civic presentation | Medical staff, reporters, civilian reactions, physical licenses, uniforms, signs, Gate countdown/alerts, guild branding, modern clothing and optional basic merchandise derived from actual public records. |
| World props | Police stations, military bases, hospitals, labs, resource warehouses and news offices use the shared generated facility placement pipeline; no manual player building required. |
| Distinctive mechanics | Explicit mana perception bounds; false-ranker concealment; era-dependent scanner limits; Gate resource distinction; optional rare fictional Eternal Slumber condition and specialized treatment. No general disease simulation. |
| Integration trials | Official TaCZ 1.2.0-hotfix NeoForge 1.21.1 and WH NPCs 1.0.2; preserve existing Epic Fight and appearance rules. Refurbished Furniture remains planned; Sound Physics optional; inspect SmartBrainLib only if needed. Do not add Recruits, Easy NPC or PlayerRevive by default. |

## Initial implementation in this branch

- Introduces explicit entity and damage-type tags, using first-party colony guard/core,
  two verified native SLR goblin registry handles and the existing native escaped-mob
  UUID provenance. Does not classify ordinary humans or all vanilla/SLR mobs by namespace.
- Adds a cancellable server incoming-damage listener for tagged conventional sources.
  The tag contains the four optional TaCZ bullet types; the projectile tag contains
  the optional TaCZ bullet entity. Absent TaCZ must remain safe.
- Registers a guarded optional pre-hit listener using the inspected official TaCZ
  API, not a required runtime dependency. It rejects a classified target before
  the gun code applies its direct ignition, hit damage and direct-hit effects.
  Source references: [official release](https://github.com/MCModderAnchor/TACZ/releases/tag/1.2.0-hotfix-neoforge-mc1.21.1),
  [pre-hit event](https://github.com/MCModderAnchor/TACZ/blob/1.2.0-hotfix-neoforge-mc1.21.1/src/main/java/com/tacz/guns/api/event/common/EntityHurtByGunEvent.java),
  [bullet implementation](https://github.com/MCModderAnchor/TACZ/blob/1.2.0-hotfix-neoforge-mc1.21.1/src/main/java/com/tacz/guns/entity/EntityKineticBullet.java),
  [damage registry](https://github.com/MCModderAnchor/TACZ/blob/1.2.0-hotfix-neoforge-mc1.21.1/src/main/java/com/tacz/guns/init/ModDamageTypes.java).
- Adds a native GameTest using a test-only damage type to exercise cancellation,
  unclassified targets and the native magic source; the fixture is not a live
  firearm test.

## Remaining before accepting the damage rule

Audit exact native dungeon/monster registry and additional-mod roster, ordinary
melee/projectile/explosive paths versus legitimate awakened weapon and magic
attacks, splash/secondary effects and multipart hit behavior. Verify actual TaCZ
shots on the exact pinned build, including altered damage source, both bullet
damage components, ignition and explosions (including shots into nearby blocks),
and ordinary target/awakened attacker controls. Inspect any unclassified paths
rather than globally disabling vanilla damage or native skill damage.
Compile and run native tests with and without optional Society/other mods;
test a disposable live pack with the firearm/NPC/animation combination before
promotion. The initial code is development-only; no in-game results are claimed.

Preserve the current Phase 4 and all concurrent lanes; use a separate branch,
review shared identities and facility contracts before merging, and do not
change the active pack lock until exact-source compatibility and delivery gates
pass. All other rows remain implementation work, not completed features.

## Second development batch

- Conventional TNT/TNT minecart and TaCZ projectile provenance now also filters
  the affected-entity list in NeoForge's Detonate event. This is intended to
  prevent the associated blast damage and knockback without changing damage to
  ordinary entities or cancelling unrelated magical explosions. The new native
  test exercises attributed damage, not a rendered physical blast; blast,
  ignition and environmental consequences still need runtime proof.
- Unawakened player melee and ordinary arrows/tridents from unawakened players
  or dispensers are classified. Hunter weapon and spell paths remain subject to
  the exact native audit; do not equate awakened melee with ordinary melee or
  globally suppress all arrow-shaped magic effects.
- Existing civic staff can now be identified in their native nameplates by
  department (e.g. Association Gate Inspector, Investigator, Medic, Responder).
  This is derived from an actual active, non-concealed registration and office
  assignment with at most nine direct office lookups. No new population or job
  slots are created; ambiguous assignments show no additional label. Intelligence
  is displayed generically. Added civic regression cases for missing, concealed,
  ambiguous, migrated and reloaded assignments. This does not generate uniforms
  or deploy staff at Gates yet, and rendered confirmation remains pending.
- Source inspection confirmed the optional TaCZ explosion uses NeoForge's
  Detonate hook and the official 1.21.1 Explosion#getDirectSourceEntity method.
  No source copying. Network access from the local runner is unavailable;
  the first branch commit had no reported Actions runs when checked. Compile,
  actual Minecraft gameplay and optional mod compatibility remain unverified.

## Third development batch: professions

Seven new life careers (police officer, soldier, Gate miner, material collector,
porter, medical worker, reporter) use the existing persistent native biography.
Their names serialize as existing string enum fields; no new population, wallet,
awakening class, profession XP, or automatic raid authorization is introduced.
Owner career input accepts these names. Existing adult noncanonical identities
may deliberately change careers when the native availability contract permits.
Existing assignments are not rerolled. For original adults already eligible for
an autonomous non-raiding career at first enrollment, deterministic trait-based
selection can choose a new profession; low reliability excludes extraction work,
and security careers require protective/reliable/disciplined/brave traits.
Native staff, canonical identities, minors, existing enrolled profiles, and
committed operations retain their existing boundaries. The new professions are
excluded from ordinary native public raid selection. That is not a prohibition on
future dedicated job actions or awakened emergency assistance; those require
real duty/dispatch integrations. No new role changes actual power.

The nameplate projection displays an active disclosed employee's job; Association
labels continue to use actual office assignment. The existing Hunters page can
show and edit the career and avoids calling an independent new employee an
"Independent Hunter" in the affiliation field. Tests cover role selection,
label coverage, adult eligibility, biography round trips and existing native
raid/identity contracts. Compilation, actual rendering, automatic physical NPC
creation and uniforms, actual civilian employment/awakening, salaries, equipment
and role-specific duties remain unverified or unimplemented. The automatic
assignment currently covers eligible existing native awakened profiles only;
ordinary civilian generation and era-dependent service availability require
coordination with the ongoing Phase 4 and original-world branches. Do not claim
that these roles already perform mining, policing, military dispatch or medicine.
The food lane and active pack remain untouched.

## Fourth development batch: physical license and wardrobe prototypes

- A registered physical Hunter License item with an original small ID-card icon,
  native item model and name. The Association page offers Collect license only
  for active records. Issuance rechecks native awakening, current saved
  registration, identity, live state and inventory space. The owner-bound item
  cannot grant authorization, clear a suspension, disclose another person's
  record or change rank; right-click looks up the holder's current record rather
  than trusting item text. Copies/lost cards do not create additional civic rights.
  A carried duplicate is refused; replacement is allowed if no bound card is
  carried. This is not a new license registry or economy. The optional Society
  access remains guarded; source and native fixture added, not executed.
- Eight first-pass wearable role palettes (Association, police, military,
  miners, collectors, porters, medics and press) use the existing dyed leather
  models as prototypes, not finished modern clothing assets. Creative world
  owners can collect a complete kit through /hunterimmersion uniform <role>.
  There is no survival issuance, NPC item overwrite, auto-equipping, armor
  owner change, gear reward or claim of Epic Fight/custom-body compatibility.
  Native item component tests check the actual stacks, distinct jacket colors
  and no shared mutable stacks. Finish dedicated cosmetic assets, NPC wardrobe
  presentation and physical-duty integration against the selected renderer
  before accepting uniforms. The original license artwork is tracked in the
  restricted asset manifest with an explicit original notice and SHA-256.

The first three development commits have no reported Actions runs at the time
of this batch. Compilation, native and rendered tests, actual NPC equipment and
all publication gates remain pending. No Phase 4 or active pack changes.

## Fifth development batch: basic portable Gate mana scanner

- Registers a single-stack handheld scanner, its original 16x16 icon, generated
  model and localization. Available in the creative Tools & Utilities tab (or
  /give @s huntersgates:gate_scanner). Right-click from an active player in the
  Overworld selects the closest real, loaded deployable Gate within 16 blocks.
- Reads DungeonExpansionCompatibility.gateRank, the existing native threat
  estimate. Standard calibration shows E through S; native threats 7–9 report
  above-range without disclosing the exact rank. Invalid values give unavailable.
  It does not report mana quantities, discover hidden rooms, inspect NPC/player
  private power, guess Gate countdowns, or resolve mistaken assessments. A
  one-second per-item cooldown bounds repeated use. Without optional Hunter
  Society it reports unavailable rather than linking to absent classes.
- The native target validation requires actual server entity identity, distance,
  deployable status, and same level. No entry permission, Gate operation,
  reservation, resource or progression write is performed. Tests exercise the
  real Gate fixture, native threat vocabulary, state conservation, remote,
  missing and removed targets. The standalone Java formatter was compiled and
  exercised locally across 14 valid/over-range/invalid cases; this is not a
  complete addon build or actual scanner gameplay test.
- Asset checks locally verified the existing Hunter license PNG and its three
  exact asset SHA-256 digests. The new original icon was generated as a valid
  16x16 PNG with measured SHA-256. Model/localization hashes are measured from
  their exact UTF-8 contents. Complete asset-library CI still needs execution.
- Survival procurement, automatic NPC equipment, era-specific availability,
  advanced scanner calibration and actual timed Gate assessments remain to
  integrate with the appropriate native/Phase 4 owners. This prototype adds
  no universal equipment grant, no survival recipe and no fake deadline.

No new workflow execution was reported for the previous head. Local git fetch
fails because github.com cannot be resolved; the full native dependency build
and rendered gameplay are still pending. The active pack, food lane and Phase 4
branch remain unchanged.

## Sixth development batch: first professional duties

- The existing biography work cursor now checks active assigned Association Gate
  inspectors only when their real managed body is present, idle, not on another
  operation, in the assigned country and able to see a real deployable Gate
  within scanner range. One actual observed assessment may record a professional
  day using the existing replay-protected work counter. No synthetic deployment,
  item, salary, raid, news or new task scheduler is created.
- The Hunters page has a nearby service action for actual public inspectors and
  reporters. Inspectors provide the standard provisional native Gate reading;
  reporters relay the latest verified local public headline. Server validation
  requires current role, registration, body identity, residence, distance, LOS
  and availability; tournaments and concurrent native activities are excluded.
  No remote service, hidden stats, new news source, private subject UUID or
  repeated reward. Concealment is checked again when providing a headline.
- Maps the existing eight wardrobe previews to persistent career enums. No
  equipment is inserted into a native Hunter slot; real owned equipment remains
  with the native equipment manager. Automatic NPC cosmetic clothing, duty tools,
  patrols, TaCZ firing, extraction, treatment and reporter movement are still
  pending. Loaded eligible native NPCs are required; this does not generate a
  civilian body or building when an assigned worker is offscreen.
- Adds native fixtures for actual Gate inspection, replay/assignment rejection
  and verified/anonymous headline filtering. Both existing license and scanner
  PNGs were decoded locally as valid 16x16 images and matched their recorded
  SHA-256 values. Full addon build/gameplay and optional-mod integration have
  not been executed here: the local runner cannot resolve github.com and the
  previous branch head had no reported Actions run. No activation or merge.

## Seventh development batch: local public emergency alerts and security information

- Reuses the existing detected Gate-break disaster ledger; does not create or
  resolve any incident, add hidden colony information, or change the city relay.
  A public alert is eligible only while a detected incident has actual tracked
  threats and is not in reclamation/recovery/resolved. The origin and occupied,
  previously witnessed territories are the only alert areas.
- Delivers one text advisory and a native bell placeholder to each eligible
  nearby player, including arrivals after the original breach, within the
  previous 512-block advisory radius. Session receipts prevent repeating the
  same incident/phase/episode, including movement between witnessed areas.
  Escalations and renewed episodes can warn again. The receipt map is bounded by
  the existing incident cap and online Overworld players and is pruned; no new
  persisted simulation state, sound assets or chunk tickets. A custom physical
  siren system and rendered/audio acceptance remain pending.
- A publicly registered police officer, soldier, or actually assigned
  Association emergency responder can relay local public emergency information
  through the existing nearby professional interaction. Checks current native
  body, duty, residence, distance, availability, concealment and existing public
  report. No known local incident gives an explicit uncertain answer, not a
  false all-clear. No weapons, tactical AI, patrol movement, invented dispatch
  or evacuation acknowledgements are added in this batch.
- Adds regression tests for hidden/cleared incidents, range, late arrivals,
  duplicate receipts, changed phases/episodes, witnessed areas and current
  security job eligibility. Both previously committed PNGs were independently
  decoded and SHA-256 checked again locally, together with scanner JSON hashes.
  Full addon compilation, CI and actual native sound/gameplay tests remain
  pending. No active pack, other branches or food changes.

## Eighth development batch: native Gate workforce bridge

- Adds actual miner, material collector and porter service projections to the
  existing Hunters page. A worker must be an available loaded native body,
  publicly registered, in the current country and within reach. The viewer
  must be the real operating authority of the worker's current native guild;
  the worker must also be present in that guild's native member roster. Both
  worker and viewer must see the nearby Gate and the saved native mining claim
  must belong to that guild. Entry permits alone confer no resource rights.
- Miner and collector interactions report verified native claim and resource
  type; reserve is explicitly the native **base** table value, never remaining
  stock. Monster drop collection is not treated as mineable crystals. Reading
  status does not award work, salaries, materials or combat XP. The collector
  does not harvest monster materials yet.
- An explicit porter action delegates to the already existing native
  GateOperationsManager.collectCrystals call as the authenticated operator.
  This is a player-requested native collection, not autonomous porter delivery.
  Refuses pending/active raid state; observes the saved operation before and
  after the native call, and does not claim an inventory transfer or generate
  a second payout. Current ownership is checked on every call. Test cases cover
  role projection, real claim, denied foreign entry permit, concealment and
  no mutation on read/rejection. Successful collection/inventory conservation
  still requires native testing with a genuinely stocked mining operation.
- Native mining efficiency, resource depletion, extraction scheduling,
  employer recruitment, actual pickup/delivery and physical collector/porter
  movement remain unfinished. Exact native SLHS jar was not accessible here:
  the previous-upload search found no matching usable jar, no pinned jar was
  mounted locally, and github.com could not be resolved. Do not infer mining
  field names or crew selectors from guessed NBT. The known native collection
  interface is already called by the existing Gate rights fixture. Full build,
  live gameplay and verification remain blocked; no automatic resource grant,
  new economy owner, active pack change or Phase 4 change.

## Ninth development batch: bounded basic medical care

- Public medical workers and actually assigned Association medical alchemists
  can provide a small first-aid service through the existing nearby profession
  action. The existing biography cursor also offers automatic care to one
  eligible real loaded Hunter patient, prioritizing the lowest health fraction.
  Players request their own treatment; ordinary civilian patients need the city
  owner adapter. No new population or injury-system owner is introduced.
- This first prototype is conventional first aid, not magical healing: at most
  two native health points, limited by missing health, and one completed work
  day per medic per native society day. Uses native heal and checks that real
  health increased. No payment, item minting, progression, resurrection, mana,
  native injury-day, illness or raid-state changes. Actual healing potions,
  supplies, hospitals, medical staffing capacity and serious injury treatment
  are deferred; free minor care is an initial balance decision for testing.
- Requires real current native identities, the same country/Overworld, distance,
  line of sight, living wounded patient, an idle worker and no current combat,
  fire, tournament protection or committed Gate session. Managed patients
  must retain their authoritative body and eligible native idle state. The
  existing persisted professional work checkpoint prevents same-day replay.
- Added pure policy tests and a native physical-player treatment fixture for
  full health, native Gate session exclusion, actual healing, repeated requests,
  money/XP conservation, range and concealment. Full compilation and native
  gameplay remain pending: the local runner's git fetch cannot resolve
  github.com, and no previous-head Actions runs were reported. No active pack
  or Phase 4 changes. Eternal Slumber and mana measurement remain separate work.

## Tenth development batch: local mana perception and low-profile rankers

- Adds /huntersense as the first usable deliberate sensory control for natively
  awakened characters. Native perception sets a saturating 8–24-block range;
  checks at most 32 nearby loaded candidates and reports at most eight readable
  visible signals with a five-second native game-time cooldown. No forced
  chunk loading, through-wall vision, glowing, exact NPC levels, identities,
  power families, hidden potential, numerical strength or System data. Reports
  coarse faint/distinct/strong signals for authoritative native Society bodies,
  indeterminate other awakened players, and known classified magical beasts.
  This is an initial command surface, not the final keybind or full monster roster.
- Reuses private current/registered growth fields for rare low-profile original
  independent NPCs: a stable one-in-sixteen subset of already eligible low-
  ambition/high-discipline personalities can defer routine reassessment when
  their actual rank has advanced. Canonical characters, guild members, native
  staff and explicit affiliation overrides are excluded. Deferral is capped at
  28 native society cycles from the last assessment; ordinary seven-cycle and
  explicit reassessment behavior remains unchanged. Basic aura sensing reads
  the suppressed registered band during the deferral. This is a first false-
  ranker-style approximation, not a complete active mana-suppression ability or
  a fake rank certificate. It never lowers actual combat strength, rolls a new
  potential or changes the public-disclosure setting. Existing stored growth
  checkpoints require no migration. Pure and native GameTests added; not run here.
- Gate scanner remains E–S with overrange indication. Era-dependent advanced
  calibration and dedicated human evaluation instrument remain pending; do not
  derive an era from elapsed time without the original-world owner. The previous
  medical head now has a reported queued GitHub Actions run (46950250481), but
  no verified compile/gameplay result. Updating this branch may supersede that
  workflow under its existing concurrency policy. No release, merge, food or
  Phase 4 modification.

## Eleventh development batch: optional Eternal Slumber prototype

- Adds an opt-in, saved condition on existing permanent unawakened adult family
  civilian records. Default off. A stable one-in-512 susceptibility is selected
  by original identity, never rerolled daily. The current isolated branch has no
  physical city civilian owner, so this uses a deliberately limited **regional
  proxy**, not a physical exposure measurement: a detected active Gate-break
  incident with a witnessed area in the recorded country, detected on or after
  the activation world day and within the last world day. No historical
  catch-up, cases on children, awakened Hunters or pending native recruitment,
  new civilian identity, spontaneous deaths, or loss of native stats. Recorded
  onset and cure use the existing society clock; exposure uses world days.
- Family save fields are additive and validated; legacy records load healthy
  and disabled. Turning off new cases retains existing cases and recoveries.
  Private family memories and owner-only medical rows show the condition.
- Registers a craftless Slumber Elixir prototype (original model/icon and
  localization); no loot, creative tab, economy supply or recipes. The explicit
  world-owner treatment action requires the actual held item, an active case
  in the patient's country and a nearby available native medical worker with
  an unused professional appointment. Success consumes one real elixir and
  records recovery; repeated/invalid requests cannot cure a second time. The
  action treats the abstract record, not a physically simulated hospital
  patient; ordinary first aid cannot cure it. The provisional item is available
  through development /give only until approved rare-resource integration.
- Added rarity, migration, clock and condition round-trip/replay unit tests.
  The PNG was generated locally and decoded as a 16x16 RGBA image; model and
  localization SHA-256 values were calculated from the exact text. Full
  addon compilation, native cure testing, automatic NPC procurement, actual
  city civilian/hospital care, animation and normal survival integration remain
  unfinished. The previous mana-sense head had queued Actions runs, not a
  successful build. No pack pin, Phase 4 or food changes.

## Twelfth development batch: instrument calibration and evaluator review

- Adds a distinct Advanced Gate Mana Scanner prototype, original 16x16 purple
  instrument icon, model and localization. Uses the same read-only native Gate
  lookup, 16-block range, and item cooldown. Standard E–S readings are unchanged;
  the advanced instrument uses all nine existing Gate threat labels (including
  SS, NATIONAL and GOD). These are not NPC human ranks. Unknown values remain
  unavailable; neither device reveals rooms, actual hidden enemy strength or
  changes permissions. Creative inventory/development access only; survival
  availability and technology-era gates must use the original-world owner.
- Actual assigned Association evaluation personnel can review a nearby awakened
  player's own existing native assessed rank through the professional action.
  Standard human calibration reports E–S or an overrange reading; it never
  guesses an unassessed rank, leaks another person's hidden strength, registers
  a license, or changes native progress. This is an existing-assessment review,
  not a replacement for native awakening or a fresh physical evaluation.
- Added policy tests and an additional native Gate fixture assertion. New asset
  hashes were computed from the authored exact bytes; the PNG passed local
  decode/verification. No complete build or live test claimed. Before this
  commit, three workflow runs were queued for the prior Eternal Slumber head;
  the repository's concurrency rules may cancel superseded runs. No release,
  pack activation, Phase 4 or food changes.

## Thirteenth development batch: native guild branding

- Derives a stable cosmetic crest from each actual native guild UUID: eight
  contrasting palettes, six motif options, and a short display code. No new
  guild owner or persisted competing record. Different guilds may share a
  motif or color; the display code is decorative, not a security identifier.
  Names are bounded and stripped of formatting controls. The directory shows
  actual guild name, crest and required banner materials.
- A current native guild member may decorate a real blank vanilla banner in
  the main hand using two matching dyes in the off hand. Both layers are
  built from the existing native banner pattern registry before any materials
  change; the original banner is retained and two dyes consumed. No recipe
  grant, extra banner, free resources, or guild permissions. Uses the
  Minecraft 1.21.1 BannerPatternLayers.Builder and BannerPatterns API
  (https://mappings.dev/1.21.1/net/minecraft/world/level/block/entity/BannerPatternLayers$Builder.html).
  No third-party art, additional texture or equipment-slot changes.
- Loaded native Hunter nameplates may append a colored current guild name
  when both their authoritative profile and actual native member roster agree
  and the civic registration is active and publicly disclosed. No marks for
  concealed, retired, deceased, missing or stale membership. Presentation only;
  does not modify actual skins, uniforms, gear, rank or guild statistics.
- Unit regression tests cover deterministic crests and bounded names; native
  fixture covers material conservation and rejection of foreign/repeated
  requests. No native test execution claimed. Prior head had two outstanding
  workflow runs when inspected. Automatic generated-building decoration,
  guild outfit overlays, native renderer compatibility and public merchandise
  integration still require the appropriate world/appearance owners.
  No merge, release, food expansion, Phase 4 or active pack changes.

## Fourteenth development batch: automatic cosmetic wardrobe prototype

- Adds server-authoritative public wardrobe projection for existing idle,
  noncanonical native Hunter bodies: eight profession silhouettes and a guild
  jacket. Association dress requires a real current department assignment;
  assigned medical staff use the medical palette. Concealed, stale, inactive,
  busy, injured and protected tournament actors keep native appearance. Guild
  trim requires the existing verified membership; no new wardrobe ownership.
- Clientbound-only cosmetic update contains only incarnation UUID, entity ID,
  validated wardrobe enum and optional public guild accent color. Existing
  loaded Hunter tick checks are staggered every 40 ticks, send changed looks
  only; new tracking receives a fresh projection. Bounded client cache clears
  on level change and expires unmatched bodies. No profile IDs, private
  growth, powers or equipment stacks in the packet; no new save fields.
- A client-only RenderLayer attaches only if the pinned Hunter renderer
  exposes a HumanoidModel. Separate procedural jacket, sleeves, trousers,
  cap, badge, tie/stripe and pocket geometry follows the parent animated
  parts. Uses a vanilla neutral white texture; no unlicensed art or binary
  assets. Real chest, leg/foot and head items suppress the corresponding
  cosmetic geometry; skin and hand/face presentation remain native. No item
  slot, armor attribute, renderer replacement or actual weapon changes.
  NeoForge 1.21.1 AddLayers, tracking events and PacketDistributor APIs,
  plus ModelPart.copyFrom/render signatures were inspected. This is a
  wide-humanoid prototype, not proven support for the actual pinned renderer,
  Epic Fight patched models, HD/custom-body skins or all animation poses.
  Unsupported renderer types receive no layer; physical rendered acceptance
  and client tracking/rejoin tests are still required before promotion.
- Added unit role/color invariants and native fixture for actual profession,
  concealment, active raid rejection and untouched armor. Full addon build
  and in-game testing remain unverified. Previous guild-crest head had three
  pending/queued runs at inspection. No pack activation or Phase 4 changes.

### Wardrobe follow-up review

First tracking now establishes the initial advertised wardrobe checkpoint if none
exists, while a later single-recipient update cannot replace the prior broadcast
checkpoint. This closes the case in which a newly tracked clothed actor becomes
ineligible before the first periodic check. New professions take precedence over
stale Association assignments during civic reconciliation. Added two role-priority
assertions. These are code changes and test fixtures, not verified native results.

## Fifteenth development batch: profession-specific visible equipment

- Adds original procedural decorative torso-mounted kits: Association document
  pouch, assigned Gate inspector scanner, assigned evaluator tablet, police and
  Association responder radio, military field pack, miner pick/tool belt,
  collector sample case, porter cargo pack, medic bag and reporter camera.
  The existing native public role and current Association duty select the kit;
  no independent employment or material ledger. These are visual props, not
  real equipment items, working firearms, usable scanners or carried resources.
- Extends the clientbound-only wardrobe payload with one bounded kit enum and
  updates its payload registration version to 2. Validates role/kit pair and
  public color before client use. Bakes each small geometry once per layer;
  follows existing body transforms, suppressed for occupied chest slot,
  active item use, passenger pose, or otherwise ineligible wardrobe. No new
  item grants, slot writes, combat logic, asset files or renderer override.
- Corrects a tracking race: if a changed look is delivered to a new viewer
  between periodic checks, existing tracking viewers also receive that change,
  and the shared checkpoint advances. A later return to the earlier look can
  therefore clear every recipient instead of leaving a stale new viewer.
- Adds geometry/role unit tests and actual codec fixture for roundtrip, bounded
  size and mismatched/unknown prop rejection. Full native build, appearance,
  rejoin and Epic Fight/custom-body rendering acceptance remain pending.
  The preceding head had three queued/pending workflow runs; do not interpret
  these as passing results. No Phase 4, food, TaCZ or active pack change.

## Sixteenth development batch: isolated optional TaCZ acceptance profile

- Confirmed the exact selected publisher version and upstream source ABI for
  the cancellable pre-hit event, logical side getter and projectile registry.
  Adds explicit logical-server-side checking and a listener registration
  diagnostic while retaining optional linkage and existing damage fallback.
- Adds a GameTest-only TaCZ trial that accepts an independently verified local
  1.21.1-1.2.0-hotfix JAR and SHA-256, validates the artifact, and uses a
  separate disposable world. No auto-download, unverified lock entry, active
  modpack change or production dependency. The trial cannot report success
  merely because the requested candidate was absent.
- Adds a native optional fixture that posts the actual external event ABI and
  checks the actual external damage registry, attacker independence, ordinary
  targets, server-only policy and conventional projectile attribution. The
  fixture is not a real projectile-flight or armed-NPC test. See
  [TACZ_COMPATIBILITY_TRIAL.md](TACZ_COMPATIBILITY_TRIAL.md) for the procedure.
- The candidate binary and pinned development dependencies were unavailable
  locally (github.com DNS failed), and the preceding head had three queued or
  pending workflows. No actual native test or compiled build result is claimed.
  Armed NPC behavior, physical patrols, full monster classification and the
  real in-game impact acceptance remain open. Food and Phase 4 unchanged.

## Seventeenth development batch: bounded local walking patrols

- Adds native-navigation walking duties for existing public police officers,
  soldiers and actually assigned Association responders. Noncanonical, living,
  available primary bodies only, in their recorded country and an existing city
  plan footprint. No new population, military bases, building generation,
  firearms, tactical response, arrests, forced teleportation or chunk tickets.
- Each loaded incarnation uses a transient local anchor and eight short
  candidate waypoints. Navigation requires loaded surrounding terrain, full
  reachable path with at most 32 nodes, nearby clear supported positions, no
  fluid, obvious hazardous floor or protected tournament area. Conservative
  path search limits may skip patrols on unavailable/complex terrain or large
  native follow ranges. Staggered checks, at most four new searches per tick,
  80-tick rest and 240-tick route timeout. Only stops a path still owned by
  the adapter; preserves native paths, contracts and combat. Publicly known
  active emergencies suppress routine walking instead of inventing a dispatch.
- Records existing once-per-day professional work only after a completed
  accepted path and observed arrival/displacement, never merely on eligibility,
  path creation, or a failed search. No new money, XP or resource rewards.
  No saved route state is required; unloading/rejoining can restart local
  walking, while the existing daily work checkpoint prevents repeat credit.
- Adds pure route bounds/progress tests, a native public-career fixture, and
  fixes a missing SocietyHunterProfile import in the earlier Gate workforce/
  medical fixtures. Verified Minecraft 1.21.1 PathNavigation and Path names
  against the public mappings. Full compilation, real walking, interruption,
  generated-city route and rendered compatibility tests remain required.
  Prior head had three queued/pending workflow runs; none was a passing result.
  Active pack, Phase 4 and food unchanged.

## Eighteenth development batch: dedicated Gate-break warning audio

- Replaces the vanilla bell placeholder with an original 2.4-second swept
  warning sound. Registers the existing sound owner, native sound definition,
  English subtitle and original asset/license record. The sound is delivered
  only to recipients of the existing detected public Gate-break advisory,
  within its established 512-block area; no global sound or new siren entity.
- A per-recipient 100-native-tick sound interval prevents overlapping warnings
  from stacking audio. Each eligible text warning still arrives; ordinary
  incident receipt deduplication remains intact. Changed assessed severity now
  refreshes the public warning even when the reported phase has not changed.
  Session-only pacing is pruned with the existing Overworld recipient set.
- Generated the original mono 16 kHz Ogg Vorbis asset locally. Full FFmpeg
  decoding succeeded, and the remote Git blob equals the locally verified
  exact byte hash. Ran 113 standalone Java 21 sound-throttle checks. Added
  JUnit fixtures for pacing, pruning and severity-only changes; these have not
  run under the complete addon build. Native audio playback/subtitle and real
  encounter tests remain pending. Three workflows were still queued for the
  preceding head; local dependency checkout remains blocked by DNS.
- This is a per-player emergency siren, not a placed siren block, civilian
  deployment, or a change to the existing city evacuation relay. Physical
  emergency personnel response still needs the actual city-life and native
  incident owners. No active-pack, Phase 4 or food changes.

## Nineteenth development batch: local emergency assembly

- Extends the existing noncombat walking controller rather than creating a
  second NPC movement owner. Eligible police, soldiers and assigned emergency
  responders suspend ordinary patrol when public incident geometry is nearby
  (512-block advisory radius plus a conservative local-route margin). They may
  instead attempt a bounded, reachable assembly waypoint farther from the
  reported areas. Uses the existing country/city, loaded terrain, native path,
  equipment, duty and contract safeguards. No tactical dispatch or firearms.
- Reuses the public report projection already produced by MonsterCivilDefense
  every 20 ticks. Unavailable/stale snapshots with an existing healthy ecology
  record defer movement; no per-officer full disaster-ledger traversal. Only
  publicly witnessed affected areas qualify. Every planned segment must stay
  at least as far from each included reported site as the route start, with
  at least two blocks of improvement from the nearest site at the destination.
  Conflicting reports or inaccessible routes may prevent any assembly.
- At a verified physical arrival, an eligible worker may hold its local
  assembly position. Native paths, combat, invalid terrain and changes to the
  nearby witnessed footprint take precedence. The public nearby duty interaction
  can report that the worker reached such a point, explicitly not a certified
  shelter. Only completed real walking can use the existing daily work receipt.
  No simulated rescued civilians, invented safety certification, raid entry,
  new response roster, attack targets, or incident-resolution writes. Ordinary
  city civilians and actual hospital/evacuation destinations belong to the
  parallel city-life owner and remain to be integrated.
- Added JUnit geometry regressions and ran 419 standalone Java 21 geometry
  checks against the exact authored EmergencyStagingPolicy source. Full addon
  compilation, real in-game walking, interruption, emergency assistance and
  city-life integration remain unverified. Previous-head workflows were queued
  or pending at inspection. No active-pack, Phase 4 or food changes.

## Twentieth development batch: earned public Hunter spotlights

- Adds up to eight local Hunter Spotlight rows in the existing News page,
  derived only from the capped existing verified named public records over
  the last 30 society days. Subjects must be actual active native NPCs and
  currently disclosed active registrations in the local country. Prototype
  fame threshold: five recorded clears, two rescues, three discoveries, or
  a verified actual competition win (not a draw). Weighted selection favors
  repeated achievements, not hidden power, canonical identity, or raw rank.
  This is a bounded recent-report excerpt, not a complete fame simulation.
- A nearby available real reporter can convert one plain book or paper plus
  one real ink sac into a physical readable native written-book magazine or
  a named native paper collector card. Uses the existing once-per-day
  professional work checkpoint for printing capacity. No additional money,
  XP, items or authentication rights. Written copies are explicitly dated
  historical souvenirs and do not refresh when a subject conceals their
  identity; current concealment rejects new named prints. The card currently
  uses vanilla paper and tooltip lore, not an illustrated portrait.
- Adds unit tests for score/threshold, bounded counts and report dates, plus
  a native material-backed print fixture using controlled verified/unverified
  ledger records. The fixture does not itself run five actual raids.
  Verified Minecraft 1.21.1 WrittenBookContent, Filterable and ItemLore API
  signatures. Ran 1,689 standalone Java 21 publicity policy checks, with
  source blob verification. Full native print/render tests, illustrated
  posters, advertisements, automated NPC procurement/shops, pricing and
  placement in generated buildings remain unfinished. Previous head had
  three queued workflow runs; local github.com DNS still fails. No live
  pack, food or Phase 4 changes.

## Twenty-first development batch: illustrated physical Hunter posters

- Extends the existing public Spotlight and reporter printing service with a
  poster edition. The News action requires one actual empty map in the main
  hand, one ink sac in the off hand, a current eligible publicly disclosed
  local subject and an available local reporter with an unused daily work
  checkpoint. Invalid or repeated requests do not create a map ID or consume
  supplies. No new currency, privilege or achievement is awarded.
- Generates original bounded 128x128 pixel artwork with a symbolic Hunter
  silhouette, registered rank, rank-accent palette, recent named verified
  achievement counts and the society print day. Bitmap lettering uses a bounded
  Latin/digit fallback; the full public name remains in the native item name
  and lore. The artwork does not claim to reproduce the character's face or
  reveal their private strength. No third-party artwork or textures.
- Uses the native server MapId allocator and MapItemSavedData locked-map
  storage. Prepare artwork and item components before spending the existing
  professional work receipt; allocate the native map ID only after the receipt
  succeeds. No terrain rendering, chunk loads, custom renderer or second save
  owner. Native filled maps can be hung in player-placed item frames. Already
  printed maps remain historical souvenirs; no new print for a concealed
  subject. Normal vanilla map copying remains available.
- Compiled the exact pure artwork source locally with Java 21, passed 4,008
  standalone checks across names/ranks/dates, and inspected a generated preview.
  Added JUnit tests and extended the native print fixture with material debit,
  missing ink, replay rejection, locked map data and native save/load assertions.
  Confirmed the 1.21.1 MapItemSavedData, ServerLevel map storage, MAP_ID and
  MapColor API names from public mappings. Full addon compilation, actual map
  placement, save/rejoin and rendered client testing remain pending.
- This adds displayable promotional posters, not automatic city billboards,
  actual NPC skin portraits, merchant purchasing, guild advertising or
  commercial ad scheduling. The prior head's three workflows were still
  queued/pending at inspection. No active pack, Phase 4 or food changes.

## Twenty-second development batch: guild recruitment notices

- Adds public, dated guild-directory notices to the existing guild overview.
  A real native guild must have a recorded home region or an actually funded
  local regional office processed on the current society day and still lawful
  under the existing travel policy. No assumed openings, promise of salary,
  guild-issued endorsement, hidden member data, or new recruitment owner.
- Artwork uses the stable native guild crest motif, palette and display code,
  bounded name, local region, home/office description and print date. The
  native item retains the full bounded Unicode labels. Existing local reporters
  print for any visitor using one actual blank map and one ink sac; the shared
  daily work checkpoint prevents a second edition from bypassing capacity.
  Reuses the existing native locked-map storage and standard item frames.
- Compiled the exact pure artwork source and shared typography with Java 21;
  23,060 standalone checks passed across all crest families, names and dates,
  including existing spotlight layout regression. Verified the two exact Git
  source blobs. Added unit and native fixture coverage for shared appointments,
  missing guild rejection and actual locked-map creation. Native compilation,
  real printing, office funding transition and rendered placement tests remain
  unverified. No automatic city placement, NPC purchasing or actual recruitment
  contract changes. Prior head had a running compatibility workflow and pending
  addon workflows when inspected; no passing result is claimed. No food,
  Phase 4 or live pack changes.

## Twenty-third development batch: paid merchandise commissions

- Adds local press listings in the existing Market page. Players may order a
  magazine or collector card from an available real nearby reporter with one
  actual plain book/paper and ink sac. Initial labor is 10 native gold, one
  later society work day, at most three pending orders per reporter. Existing
  commerce order/payment capacity, wallet and material escrow are authoritative.
  The Services page handles collection/cancellation; Market handles refunds.
  Immediate material-only printing remains available through News.
- Additive validated print specification stores subject, local country and
  edition in the existing order record. Legacy orders retain prior behavior.
  The normal bounded commerce cursor performs later work even if the customer
  is elsewhere/offline, provided the original reporter remains eligible.
  Reuses the same persisted daily professional work receipt as immediate
  printing. Rechecks current spotlight, residency and profession before one
  native item is produced; lost eligibility cancels with original inputs and
  whole unused labor refundable. Busy reporters defer. No premature product,
  new map ID, money creation, or independently stocked merchandise warehouse.
- Compiled exact PublicityOrder policy with Java 21; 1,721 standalone checks
  passed over bounds, dates and escrow states. Added JUnit tests and extended
  the native fixture for real payment/material escrow, save roundtrip,
  same-day rejection, concealment cancellation, refund and one-time claim.
  Native build and GameTests remain unexecuted here; prior CI was queued or
  pending. Prices are provisional. This is automatic completion of funded
  commissions, not autonomous shops, NPC purchasing or automatic billboards.
  Those require a real supply and shop owner. No active pack or Phase 4 change.

## Twenty-fourth development batch: material-backed collectible circulation

- New Hunter Press magazines and collector cards carry bounded historical
  print metadata (subject, edition, print day). This classifies the real item
  for commerce only; the marker is not authentication, a license or private
  strength data. Previously printed unmarked items keep their existing use.
  Single marked books/cards can enter the existing auction escrow even when
  their vanilla base item is not ordinarily eligible. At most 64 live marked
  lots share the existing 512-lot warehouse; no independently stocked shop.
- The existing bounded NPC bidding cursor now considers actual marked prints.
  A stable one-in-four subset of noncanonical native NPC identities is
  provisionally interested. They must be available, use the current society
  day and their real native wallet, and retain at least 100 gold. Conservative
  price limits: at most 5% of available gold, maximum 15 for a card or 30 for a
  magazine. At most three owned or actively bid-on collectibles; duplicate
  subject/edition and self-portrait bids are declined. All normal settlement,
  outbid refunds, exact stack transfer and payment claims remain authoritative.
- Existing NPC-owned prints are decorative, never selected as equipment.
  Their actual settlement day is retained using the existing closed-auction
  clock; after 14 society days, available owners may list the original stored
  copy at an 8-gold card or 15-gold magazine reserve. Unbid stock waits another
  retention interval rather than immediately relisting. Historical physical
  copies do not become new public records or authorize anything. No map
  inventory, automated raw-material purchase, new NPC wallets or free copies.
- Compiled the exact CollectorMarketPolicy source locally with Java 21 and
  passed 5,132 standalone checks over stable interests, balance bounds,
  duplicate descriptors and retention/overflow edges. Added JUnit and native
  fixture source for real item/payment escrow, price ceiling, duplicate
  rejection, settlement, retention, resale and save roundtrip. The fixture
  exercises the shared NPC bid API, not a completed autonomous gameplay run.
  Full native compilation and gameplay still need verification; previous-head
  CI was queued/pending. Price and collector-interest rules are provisional.
  Physical shop supply/distribution, map-poster trading and city billboard
  placement remain open. No active-pack, Phase 4 or food changes.
