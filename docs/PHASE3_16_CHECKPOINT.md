# Phase 3.16 development checkpoint

Status: **started; not playable, integrated, released or accepted.**
Base: `0ee7d04ae382e763f98d4ac86c9cdd319c1bb141`.
The accepted scope is [ROADMAP.md](ROADMAP.md), including 3.16.10.
The active pack remains 0.5.0-alpha.5.

## First slice: 3.16.1 / 3.16.9

- Added an immutable versioned generation plan and deterministic, domain-separated
  field draws keyed by a stable native founding slot. Explicit seed overrides
  include zero; legacy plans reject generation. The population values are design
  targets, not supported runtime capacities.
- Added standalone unit regression tests, including frozen seed vectors and
  order independence. Java 21 standalone smoke of the generation class passed;
  the repository Gradle/native/rendered-client gates have not been run locally.
- No native roster, save, settings, identities, powers, rewards, ranks, or
  organization records are modified by this slice. It is not a second population
  ledger and no runtime hook invokes it yet.

## Second slice: 3.16.9 — founding settings persistence

- Added a fixed-size (25-byte), versioned generation settings codec with explicit
  stable field IDs. It includes the resolved seed, era, population target,
  original/legacy mode, growth/death/guild/awakening switches and event intensity.
  These are founding inputs, not an alternate mutable policy owner.
- Added an independent native saved-data tag through the existing
  SocietyServicesSavedDataMixin. Missing settings remain absent (not proof of a
  new world); unknown or corrupt data is isolated, retained on save and exposes
  no valid configuration. Native services continue to load independently.
- Java 21 standalone smoke passed all 10,240 valid combinations of settings and
  extreme seeds, a frozen binary vector and malformed/unknown input rejection.
  Added JUnit regression coverage and three native GameTests for round-trip,
  legacy preservation and quarantine isolation; the native tests are not yet
  executed. No new-world settings screen or actual roster generator is enabled.
- Pinned SLHS binary could not be retrieved in this execution environment.
  The remaining upstream bootstrap/replacement audit and actual native
  verification must precede activation. No guesses at new native mixin targets.

## Third slice: 3.16.1 — deterministic identity candidates

- Added original person and guild name candidates plus ordinary ambitions.
  Within one country and domain, the naming permutation provides 65,536
  distinct person slots and 1,024 distinct guild slots without retry loops.
  Different seeds and domains produce independent permutations, but names may
  repeat across countries/domains. Native IDs remain authoritative; this is not
  a roster, a canonical exclusion filter, or a population allocator.
- Standalone Java 21 smoke passed all 65,536 person slots and 1,024 guild slots,
  seed variation, repeatability and invalid input rejection. Added matching
  JUnit regressions. Native GameTests and rendered gameplay remain pending.
- Added a hash-verified native bootstrap symbol inventory tool using the
  existing dependency downloader. It inventories bounded candidate classes,
  descriptors and relevant symbolic references without retaining native
  bytecode or string constants. It is not an exhaustive behavior audit:
  nested classes, other names and capped references need follow-up review.
- Dedicated read-only branch CI is proposed for running the inventory against
  actual pinned dependencies; no release or gameplay activation.

## Fourth slice: 3.16.9 — guarded native founding handoff

- Native bootstrap inventory passed on d832e0f; see
  [PHASE3_16_NATIVE_FOUNDING_AUDIT.md](PHASE3_16_NATIVE_FOUNDING_AUDIT.md).
  Canonical seeding occurs during initialization and finalization. Periodic
  guild repairs and replacement factories are separate; no canon suppression
  or roster mutation is enabled.
- Added a one-shot world/owner-bound creation draft, seed resolution at the
  authoritative level, and an optional-dependency guarded fresh-level listener.
  Existing/populated/loaded native save owners reject founding initialization.
  Quarantined and previously configured data cannot be overwritten.
- Added handoff unit tests and expanded native GameTests. Full addon and
  rendered-client verification remain pending. No creation UI stages drafts,
  so current gameplay and current managed pack are unchanged.

## Fifth slice: 3.16.2 — human growth and awakening controls

- Existing NativeGrowthState now separates the permission to earn human rank
  progress from permission to unlock new capacity through rare reawakening.
  Disabled outcomes are consumed once; re-enabling the setting cannot replay
  them. Existing absolute potential, delayed public evaluation and native XP
  ownership remain unchanged.
- The existing native award and bounded reconciliation hooks read valid,
  original-world founding settings only for the registered native identity.
  Existing/legacy/quarantined settings preserve the published growth behavior.
  These switches govern the addon rank extension only; native XP, ordinary
  skill mastery and native economy progression are not yet disabled by them.
- Added deterministic regression tests for disabling growth and exceptional
  awakenings independently. Full Gradle/native/client tests remain pending.
- Expanded the pinned-native audit to include nested classes, definition/name
  generators and constant-pool reference candidates outside obvious class names.
  The scan is bounded and emits symbolic names only; it is not proof of actual
  call flow or canonical exclusion. The expanded inventory must be run in CI.

## Sixth slice: 3.16.1 — native guild definition identity projection

- Expanded native symbol inventory passed for affe20b
  ([run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46921693459)).
  It selected 56 SLHS and 35 SLR classes including nested definitions and
  nonobvious callers. The native operator revival path also invokes canonical
  registration; changing only bootstrap would miss it.
- Added worldwide unique, bounded founding guild and leader names allocated
  against a fixed set of native definition IDs, excluding supplied reserved
  names and old template names. Java 21 standalone smoke passed 1,024 unique
  guild/leader slots, shuffled enumeration, seed variation, exclusions,
  invalid inputs and exhaustion. The native record adapter retains the
  pinned constructor's IDs, country, ranks, classes, levels, historical
  counters, treasury, strategy and roster fields without modifying the input.
- Added JUnit coverage and a GameTest against the actual pinned native
  definition registry. The adapter is not connected to bootstrap yet; no
  native characters, histories or organizations are created or renamed.
  Complete canonical exclusions, stable persisted identity mapping for
  future repairs, original starting history and creation-path integration
  are still required. Full Gradle/native/client tests remain outstanding.
- Full addon workflows for intermediate commits were cancelled by subsequent
  pushes. This checkpoint is not a release or a claim of gameplay acceptance.

## Seventh slice: persisted guild identities and native creation/repair hook

- Added a bounded, immutable, versioned founding guild manifest. Names are
  allocated once against the complete native definition set and saved with
  the matching generation seed/version. Java 21 standalone smoke exercised
  1,024 identities, byte-stable save/reload, input order, different seed/mode,
  truncated/invalid data, duplicate names and unknown definition IDs.
- Extended the native generation envelope to retain the manifest without
  changing the previous settings-only format. Invalid envelopes are
  quarantined without replacing existing services. Manifest allocation cannot
  overwrite a loaded, populated or already configured native owner.
- The audited native NpcGuildBootstrap.ensureDefinition method now projects
  names from a persisted manifest before native creation or repair, retaining
  the existing definition ID and non-name fields. Unconfigured/legacy saves
  and settings-only drafts retain native behavior. Added a GameTest exercising
  actual native creation, save/reload, repeat repair and quarantine on a
  detached native owner; this native test and mixin compilation have not yet
  been executed in this environment.
- The original-world client handoff deliberately rejects original activation
  until canonical roster, replacement, history and role integration is ready.
  This prevents a partially original world from becoming a playable default.
  The manifest-backed hook is exercised by the dedicated test, not the current
  player-facing creation flow. Full native and rendered acceptance pending.

## Eighth slice: native canon-name exclusions and original elite founding candidates

- Full addon workflow passed for 052b4c4
  ([run 46922776517](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46922776517)).
  This covers the earlier native guild-definition projection, not the later
  manifest-backed creation/repair hook.
- Added a native canonical-name reader from CanonicalHunterRegistry.definitions().
  Original guild allocation automatically excludes the native canonical people
  and guild names in addition to existing definition names.
- Added original elite founding candidates allocated within the planned population
  slots, not an additional roster. Native origins are selected from the actual
  definition/registry set, and names exclude founding guild leaders and canon.
  No profile, rank, national title, reward or progression is granted by planning.
- Provisional balance per million founding slots: 8,000 S, 1,500 SS, 400 SSS,
  90 EX and 10 X candidates; 990,000 slots remain ordinary. Era-specific
  distribution and native power assignment remain to be balanced and verified.
- Standalone Java 21 smoke passed all million rank buckets and produced 529
  candidates in 50,000 planning slots for a fixed test seed. Verified repeatability,
  seed variation, origin enumeration independence, exclusions and slot bounds.
  This is not a live 50,000-Hunter capacity benchmark.
- Added JUnit and native GameTest coverage. The exact-source native integration
  is pending. The original-world handoff still rejects activation; canonical
  registration is not yet replaced, and no elite is materialized in game.

## Ninth slice: native elite founding-vacancy factory

- Added deterministic founding UUIDs and provisional innate power bands using
  the existing human S/SS/SSS/EX/X boundaries; native mastery headroom is
  retained. Java 21 standalone smoke passed 50,000 distinct stable UUIDs,
  250,000 rank-band/headroom checks and invalid input/overflow guards.
  This is not a live population benchmark.
- Added an experimental adapter to the audited native independent profile
  factory. A caller-authorized founding slot can register a native profile
  once, with an existing native class selection, clean raid/training history,
  the actual native save owner and the existing NativeGrowthState extension.
  No second XP system, national title or extra roster scheduler is introduced.
- The narrow factory scope prevents the existing family-adoption hook from
  replacing the explicit founding recruit; ordinary replacement behavior is
  untouched. Duplicate slots, occupied names, started worlds and unsupported
  population targets are refused.
- Added a native GameTest for factory registration, replay and actual native
  save/reload plus unit regressions. These are committed tests, not yet a
  verified full runtime result. The new factory is not called by the normal
  population scheduler; a complete native vacancy budget, canonical role
  substitution and history integration are still required before activation.

## Tenth slice: persisted independent founding slots and actual native batch hook

- The complete addon workflow passed for ac8d90e
  ([run 46923441594](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46923441594)),
  including the native guild creation/repair test, optional-dependency run,
  rendered client and city checks. Later elite factory commits still require
  their own verification.
- Added immutable independent founding names and a monotonic committed-slot
  cursor inside the native society save. Java 21 standalone smoke passed 9,998
  unique reserved names, cursor interruption/reload, wrong-seed checks, invalid
  records and bounds. The explicit budget is not a new population owner.
- The audited native IndependentHunterPopulation.ensureBatch path is now
  adapted for an explicit founding roster. It creates unregistered profiles
  through its own native factory, preserves native class/origin and ordinary
  rank selection, applies a planned elite band where appropriate and advances
  the cursor only after the existing native putHunterProfile succeeds. Legacy
  owners and ordinary post-founding replacements keep native behavior.
- Added JUnit and a native GameTest that invokes the actual scheduler in a
  detached native owner, interrupts after three of eight slots, reloads, checks
  the planned SS slot and verifies exhaustion and corrupt cursor preservation.
  These native tests are not yet run at this source commit.
- The player-facing original-world handoff still rejects activation. Native
  target reconciliation, guild member slots, full canonical role/history
  substitution, ordinary replacement name exclusion and real new-world
  reproducibility remain necessary. A too-small founding budget can leave the
  native bootstrap target unmet; no unsupported population preset is enabled.

## Eleventh slice: canonical creation guard and native population budget preflight

- Verified prior full addon workflow ac8d90e: native runtime logged 200 managed
  guilds, 2,811 Hunter profiles and 420 independent Hunters. That historical
  observed bootstrap is not a universal population target.
- Added an original-world canonical registration guard at the audited common
  native registry entry point (initialize, finalize, operator revival). It
  activates only for the complete experimental independent founding manifest
  or quarantined founding metadata. Legacy worlds are unchanged. This is
  exclusion protection, not yet replacement of functional canonical roles.
- Unknown guild definitions and quarantined founding metadata cannot initiate
  new guild creation through ensureDefinition. Quarantined founding metadata
  also stops independent seeding, preserving existing profile/service data.
- Added native quota preflight reading pinned initial/target guild roster
  sizes, core floors and independent target against current storage capacity.
  Standalone Java 21 smoke passed 134,736 budget combinations, bounds,
  arithmetic and exact/mismatched targets. Native definition totals are
  estimates until actual original bootstrap is verified. Original-world
  activation still refuses all drafts, with the preflight logged.
- Expanded the audit with dedicated per-method budgets for late guild seeding,
  independent batches and history-related methods. Added native GameTests
  for canonical registry, quarantine and budget inspection; the new code's
  native build and runtime checks remain pending.
- Remaining: actual guild-member naming, original functional role substitutes,
  native quota reconciliation, replacement paths and founding history. Do not
  turn on original worlds until these are tested together.

## Twelfth slice: persistent founding guild-member names

- Added an immutable, globally unique member-name reservation, allocated against
  explicit non-leader vacancy counts and existing leader/independent names.
  The combined reservation cannot exceed the planned population. Java 21
  standalone smoke passed 8,000 member names, 200 leaders and 420 independent
  names with byte-stable reload, reversed definition order, seed validation
  and malformed-data rejection.
- Added native generation envelope schema 3 with backward-compatible reads
  of prior settings-only and manifest formats; cursor commits preserve the
  guild-member reservation. Malformed envelopes quarantine rather than reroll.
- Added a guarded pre-registration adapter using native GuildHunter entries.
  It requires a matching founding guild, exact non-leader vacancy count and
  exactly one named leader, rejects registered identities and occupied names
  before mutation, and changes only names. No profile or guild is created by it.
- Added JUnit regression and a detached native fixture GameTest for projection,
  unchanged UUID/rank/class, no partial mutation when a member is registered,
  native serialization and quarantine. These native tests are not yet run.
- No automatic seedNewGuild hook has been added: the prior inventory omitted
  that method's late references, and the targeted audit result is still
  unavailable. Actual native member enumeration, leader inclusion and the
  name-bookkeeping/registration order must be confirmed before wiring it in.
  Original-world activation remains disabled and the active pack is unchanged.

## Thirteenth slice: native founding guild-member hook

- Two full addon workflows passed for 727fb53
  ([run 46926901262](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46926901262),
  [run 46926136091](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46926136091)).
  Those runs cover the earlier elite-vacancy factory. The later independent
  scheduler, guard and member manifest commits are not yet verified.
- Added a return hook at the audited native seedNewGuild signature. It uses
  the existing pre-registration projection only for experimental full-manifest
  founding worlds, rejects mismatched or already-registered rosters before
  subsequent native registration, and reserves projected names in the native
  used-name set. It does not alter legacy/post-founding seeding.
- Added a native GameTest that measures a real guild-only control's member
  count (rather than assuming rosterSize semantics), then runs the actual
  ensureDefinition path with the complete experimental roster, verifies native
  profile and guild identities, name bookkeeping and repeat repair after save.
  This is authored coverage, not executed evidence. The exact ordering and
  normalization behavior still require the native test and targeted audit.
- A rejected experimental seed may leave a partially created native guild;
  that is not a supported world state. The activation guard remains in place
  until the full bootstrap can preflight all quotas and recover safely.
  No release or Test Studio update is proposed.

## Fourteenth slice: deterministic population quota reconciliation proposal

- Added an exact bounded quota allocator with explicit minimum/preferred/maximum
  sizes for guilds and independent Hunters. It preserves the independent
  preference whenever feasible, distributes changes proportionally to available
  guild headroom, resolves integer ties by stable definition IDs and rejects
  infeasible requests without partial allocations.
- Java 21 standalone smoke passed 80,000 exhaustive small-domain cases and
  five synthetic 200-guild scenarios. Verified exact totals, independent
  preference, bounds, deterministic enumeration order and capacity rejection.
  The synthetic examples are not native population or performance benchmarks.
- Native preflight now produces read-only allocation proposals from pinned
  template sizes, core roster floors and the fixed native independent target.
  The existing activation refusal logs the proposal status and limits.
  These are native template units; leader inclusion and actual total live
  population remain to be measured before applying any adjusted quota.
- Added JUnit and a native registry GameTest. No runtime guild quota or
  independent target has changed. The latest independent scheduler,
  canonical guard and member seeding hooks still lack exact-source CI results.
  Last verified full addon workflow remains 727fb53. Do not enable any new
  population preset or original-world creation yet.

## Fifteenth slice: academy qualifications (3.16.5)

- Implemented provisional Foundations, Field and Advanced course qualifications
  in the existing paid academy lesson transaction. Assess only after the real
  native lesson commits; later tiers require earned native raid/win records.
  No qualification grants extra gold, XP, Hunter rank or a gate license.
- Persist the latest earned credential and its evidence on the same biography;
  old saves without credentials do not receive automatic retroactive awards.
  Prevent replay and require valid saved instructor/academy references. Advanced
  graduation frees the mentor slot and prevents automatic reenrollment.
- Expose disclosed qualifications in the existing Hunters and Academies pages,
  including aggregate graduation counts and requirements. Concealed people
  are excluded from the public credential counts.
- Java 21 standalone smoke of AcademyQualifications passed 11,781 cases.
  Added JUnit coverage for the pure rubric and life-state progression/reload,
  plus an assertion against the existing native first-lesson transaction.
  Full native integration and rendered academy checks have not yet run.
- Remaining academy work: curriculum and specialty-specific examinations,
  career placement, physical facilities and full acceptance. The proposed
  qualification requirements are provisional balance choices.
  No original-world activation, release or Test Studio update.

## Sixteenth slice: observed regional auction markets and specialist distinctions (3.16.4 / 3.16.6)

- Added regional price pressure derived only from actual active escrow listings
  and funded bids. Java 21 standalone smoke passed all 131,841 valid books
  up to the existing 512-lot cap and checked monotonicity and price bounds.
- Existing NPC auction bids and automatic resale reserves now use a bounded
  local quote anchored to the native item value. Existing funds, item ownership,
  explicit player bids/reserves, settlement and claims remain authoritative.
  Unknown residence/no local data preserves the native quote. No synthetic
  inventory, money, trade route or physical transport is introduced.
- Market page exposes aggregate local listed units and funded lots only.
  Services page shows earned specialist distinctions from the existing
  professional work history and native reputation. These are provisional
  display thresholds, not new equipment inventions or a new reward system.
- Added JUnit and native GameTest coverage for real escrow and funded price
  pressure; only the standalone quote calculation was executed locally.
  Supply chains, procurement, cross-region physical deliveries, profession
  discovery and agent contract negotiations are not complete. Original-world
  generation remains disabled; no release or Test Studio activation.

## Seventeenth slice: guild recruitment strategy, verified governance news and raid planning (3.16.3 / 3.16.7–8 / 3.16.10b)

- NPC regional-office expansion now samples a bounded portion of the actual
  native free-agent queue and prefers lawful regions with available recruits
  relative to funded competing offices. Existing treasury and recruitment
  acceptance rules still own every transaction. No automatic hostility or
  merger, insolvency or monopoly settlement is introduced.
- Verified guild leadership changes and actual council investigation directives
  now produce public civic reports via the existing event receipt/history
  owner. Initial guild reconciliation is not news. Reports disclose neither
  private motives nor investigation evidence and do not assert convictions.
- Added a provisional tactical planning rubric over actual native power,
  class, availability and fatigue, with separate offensive, endurance and
  reach axes and explicit unknown-intelligence cautions. Java 21 standalone
  smoke passed 74,235 scenarios including fatigue monotonicity, role
  matchups, capable solo and duplicate-participant rejection.
- Guild masters may use /huntergates raidplan <1-9> for their current native
  NPC roster. The server checks actual native ownership; outputs omit
  individual private values. The roster is not a committed team, and the
  native threat power is only a planning anchor. No admission rule, enemy
  mechanics, action scheduler, physical/abstract handoff or reward
  settlement is changed. Actual content-aware tactics are still required.
- Added JUnit coverage. The native command, guild and rendered integrations
  remain unverified at this source. Full 3.16.3/7/8/10 acceptance is not met.

## Eighteenth slice: guild fiscal recovery (3.16.3)

- Observe actual native treasury and member payroll once per processed native day.
  Three consecutive observed payroll shortfalls pause new discretionary
  extension-owned spending. Three consecutive days with two payrolls funded
  release recovery. Missing days do not advance either condition. Current
  spending also protects one payroll before any new optional expense.
- Native branch funding, new regional offers and guild sponsorships respect
  recovery; accepted native contracts, claim ownership, existing escrow, guild
  identity and native payroll/salary processing are retained. Player-managed
  guilds retain their previous controls. No funds are minted, no merger or
  legal bankruptcy settlement is fabricated.
- Persist recovery on the existing organization record, reading absent older
  fields as the initial state. Expose financial status in the Society page.
- Java 21 standalone test actually passed 1,048,576 daily observations, plus
  gap, replay and overflow checks. Added matching JUnit coverage and native
  guild fixture coverage for actual balance, membership, replay and native
  persistence. Exact-source native tests and rendered UI remain pending.
- This implements financial recovery safeguards, not native guild dissolution,
  debt adjudication or mergers. Those must preserve all existing claims.

## Nineteenth slice: autonomous bilateral recognition (3.16.7)

- Owner-opt-in Association summits are integrated with the existing civic
  work cycle and Policies page. Every 14 committed native days, at most
  one bilateral agenda is chosen from recent verified successful emergency
  operations, requiring reciprocal aid, current cooperation, mutual aid
  policies, and a majority of each council (at least two available members).
- The actual civic recognition owner records both directions together and a
  verified public decision. Existing explicit recognition decisions are
  never overwritten; closed borders, warrants and native raid admission
  still prevail. No physical summit, transport, new money or combat outcome
  is invented. The toggle defaults off for preexisting saves.
- Standalone Java 21 test passed 23,328 eligibility/cadence cases plus
  deterministic selection and duplicate checks. Added unit coverage for
  actual civic/country owners, explicit refusals, replay and reload. Native
  integration and rendered settings testing remain pending.

## Twentieth slice: native agent-assisted recruitment (3.16.6)

- Available affiliated civilian/researcher contract managers may propose a
  bounded premium on native signing and salary terms, using the applicant's
  native preferences and the manager's reliability. Native affordability,
  salary health and the existing payroll protection must approve the actual
  proposal; otherwise the funded native baseline is retained.
- Only the registered native offer consumes the agent's professional work
  checkpoint. Existing contract acceptance, gold transfer, membership and
  payroll remain the native manager's responsibility. No additional agent
  wallet, invented staff, immediate acceptance or duplicate award.
- Java 21 standalone smoke passed 1,028,196 cases including cap, extreme
  preference, stable proposal and arithmetic checks. Added JUnit coverage
  and an actual native regional-offer GameTest; full native execution of
  this source remains unverified. Player/guild contract negotiation beyond
  this native recruiting path and exceptional craftsmanship remain open.

## Twenty-first slice: native auction cargo and lawful regional freight (3.16.4)

- New geographically registered listings retain their regional stock location.
  Located NPC purchases require a lawful adjacent-region route before accepting
  a new funded bid. Player purchases and older unlocated listings retain the
  existing compatibility behavior. An accepted funded sale still settles
  exactly once even if a border closes; the buyer's exact item then waits in
  the existing lot as cargo, not as equipment or a duplicate inventory.
- Transit is an explicit persisted lot state. Deterministic shortest routes
  respect adjacent country boundaries and reciprocal ordinary travel policy.
  Each observed native day performs at most one day of work. Closed borders,
  missing registration and replay pause progress. A changed buyer destination
  is reconsidered at the next reached regional stop rather than teleporting
  cargo. Existing wallets, funded bids, payment receipts and lot ownership
  remain authoritative. Local private purchases cannot cross known countries.
- Java 21 standalone smoke verified 3,072 directed-border route cases against
  an independent shortest-path oracle and 49,152 travel-clock observations,
  including blocked legs, skipped days, repeated callbacks and input order.
  The exact first-party routing source was hash checked before the commit.
- Added JUnit and native GameTest fixtures for real funded auctions, closed
  borders, transit, serialization, replay and delivery. Native tests have
  not yet executed on this source. The 4,096-block/day freight estimate is
  provisional abstract transport balance, not a claim that a physical truck
  or railway delivered a crate. Phase 4 physical vehicles and facilities,
  broader procurement/production and performance acceptance remain open.

## Twenty-second slice: applied founding quotas and pre-team original identity assignment (3.16.1 / 3.16.9)

- Targeted pinned audit [46930224201](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46930224201) completed
  against a14d295. The actual seedNewGuild method constructs its native roster
  before organizeNpcTeamsUnchecked, then ensureDefinition registers profiles.
  The independent target is 420 and native registry targets 200 guilds.
- Apply the exact persisted full-manifest member count (including one leader)
  to both native initial and target guild roster fields. Core floors and a
  50-member cap constrain the deterministic preflight. Full coordination
  refuses incomplete catalogs, missing leaders, infeasible population targets
  and mismatched total reservations before installing the native save extension.
- Move original member projection to before native team organization.
  Deterministic member UUIDs are assigned only to unregistered founding
  vacancies; existing leader/native guild ownership identities are retained.
  Java 21 standalone smoke passed 9,800 distinct deterministic member UUIDs.
  Added native assertions for real roster quotas, team membership references,
  exact catalog preparation and no partial activation.
- Added an explicit disposable-world creation editor behind JVM property
  -Dhuntersgates.test.originalSociety=true. The exact-world/owner handoff installs
  the prepared original manifest before bootstrap, with no quiet canon fallback
  if the selected experimental configuration is rejected. Legacy default and
  production activation remain unchanged. Only seed, feasible population
  proposals and extension growth/reawakening controls are exposed. Other world
  settings, canonical functional roles, identity replacement/history and actual
  full bootstrap recovery still need implementation/verification. Do not enable
  the test property for an existing or important world.
- Native and rendered-client tests for the new code have not yet run. The
  targeted audit is not proof of full native startup, correct initial roster
  count after native migrations, or deterministic native guild IDs/classes.
  Massive remains unsupported; actual accepted presets require runtime checks.

## Twenty-third slice: earned national-level recognition and graduate career placement (3.16.1 / 3.16.5 / 3.16.7–8)

- Native civic review may grant at most one new national service distinction
  per country per scheduled 14-day review. Provisional eligibility requires
  S–X registration, 28 days of service, 40 disclosed successful raids, eight
  disclosed rescues, native public reputation, active residence, no applicable
  warrant and an available majority of the actual council excluding the recipient.
  This is a civic title, not native canonical nationalLevel, a vessel role,
  additional power, a gate license or a System award. No canonical roles or
  legacy native national flags are rewritten.
- Persist frozen evidence and council voters in civic schema 3; exact prior
  schemas 1 and 2 migrate with no fabricated awards. Validate saved recipient,
  counters, voters and per-review uniqueness. Public Hunters, Association
  and standings expose only the disclosed title/evidence; no individual
  voter identity or hidden power is sent by the new rows.
- Java 21 standalone smoke passed 10,260 eligibility/cadence cases and stable
  priority/invalid award checks. Authored JUnit tests for the actual civic
  owner, save migration, replay and concealment. Native cycle and rendered
  integration remain unverified.
- Advanced academy graduates can pursue a compatible independent instructor
  placement when local staffing is scarce, or a suitable Association or
  professional career based on native preferences. Existing commitments,
  native staff and affiliation overrides prevent forced career changes.
  Graduates cannot enroll again in the completed program or be charged for
  another completed-program lesson. Specialty-specific exams and physical
  campus/business placement still need development and verification.

## Twenty-fourth slice: native pre-commit tactical decisions and loaded action selection (3.16.10)

- The existing native raidStartChance method now receives the actual
  formed squad's readiness when the owner enables the tactical policy.
  New critically unsafe raids are deferred; high-risk minimum threats
  reduce willingness. Native startRaidPreparation selects a safer threat
  at or below its own proposal. It never changes an active deployment,
  makes a second random roll, bypasses financial/admission rules or
  forces a required class. The existing independent native team selector
  may decline its critically unsafe selected party without replacing IDs.
- Loaded managed Hunters' admitted custom power action windows now use
  real health, current target health/range, bounded nearby hostile samples
  and native fatigue. Prioritize protection/recovery under pressure,
  useful area attacks against nearby enemies and resource conservation
  against nearly defeated targets; equal utility retains native custom
  least-recently-used ordering. All actual casting, eligibility, target,
  movement, cooldown, guard energy and single fatigue commits stay in
  the existing native power bridge. Native support/escape priorities
  are not replaced.
- Added owner-controlled persistent Autonomous raid tactics policy;
  absent legacy data defaults off. The actual runtime hooks operate
  when enabled, not just a GUI risk estimate. Java 21 standalone smoke
  passed 54,243 native preparation cases and 148,176 action observations.
  Added JUnit and real native GameTest fixtures for transformed preparation,
  capable solo, contextual cast selection and unchanged native resources.
  Latest exact-source native execution is still pending.
- Expanded the locked binary inventory to include the remaining abstract
  resolution/retreat/physical deployment paths. The currently verified
  native symbols show resolveRaid selects a native team and pays through
  recordRaid. Do not override the result after that commit or introduce a
  second settlement. Multi-stage encounter resolution, rescue, retreat
  execution and physical/offscreen authority handoff remain unfinished.
  No production release or Test Studio activation is proposed.

## Twenty-fifth slice: committed native debriefs and recovery-aware preparation (3.16.10)

- With the existing opt-in tactics policy enabled, observe the actual native
  recordRaidProfiles transaction once, before and after its original invocation.
  Record only an exact one-raid increase with the matching one-win or one-loss
  increase. Preserve the actual native post-raid condition, fatigue, injury
  days, threat, affiliation and day. No synthetic outcomes, injury roll,
  mastery, payment, completion or presence is produced by the observer.
- The bounded latest-record ledger persists alongside the native society
  services. A duplicate/stale counter cannot extend recovery. Old saves
  without the optional ledger load empty; malformed records quarantine the
  original services envelope. At 16,384 records the encoded size is 1,048,588
  bytes. Additional new identities beyond the cap retain native behavior.
- Future autonomous guild preparation and the independent party-selection
  policy treat recently unsuccessful, fatigued or injured Hunters as resting
  for a bounded number of native days. Provisional policy is through the
  next day after failure/high fatigue and through two next days after injury
  or severe fatigue. Native injury and availability rules remain in force.
  No current deployment, native recovery timer, NPC salary or status is
  rewritten. A changed native raid counter supersedes stale recovery evidence.
- Current authorized guild operators can see the most recent twelve disclosed
  current-roster debriefs in the existing Society overview. No individual
  raw fatigue, power, hidden identity, departed-member record or private
  injury duration is exported.
- Java 21 smoke passed 29,088 outcome/condition/fatigue/threat combinations,
  a full 16,384-record capacity encode/decode, malformed data, replay and
  saturated-clock checks. Added matching JUnit and native transaction
  save/reload GameTest coverage. The exact native integration has not run.
- The expanded native raid lifecycle audit result remains unavailable.
  Direct pinned JAR retrieval failed because the local sandbox cannot
  resolve the dependency CDN. Retreat/extraction and rescue execution,
  multi-stage tactical encounters and physical/offscreen authority still
  require verified native contracts. Do not create a fabricated retreat or
  second settlement path.

## Twenty-sixth slice: native emergency responder readiness (3.16.10)

- Extend the existing tested country emergency selection path, rather than
  create another rescue scheduler. An invocation-scoped context captures the
  actual native open incident and gate threat. The native resolver is called
  once, and the context is cleared even if its invocation throws.
- With the opt-in tactical policy active, review the actual saved squads of
  already-lawful responder candidates. If at least one reviewed, fully ready
  and compatible squad has a guarded-or-better assessment, exclude reviewed
  high-risk or unavailable candidates from this dispatch's selection. Existing
  unreviewed/player/active-deployment/financially distressed/native-recovery
  candidates retain native eligibility. If there is no reviewed ready
  alternative, retain the original lawful candidate list, because emergency
  response is not ordinary optional raid preparation. The native chooser still
  applies all its own eligibility, composition, costs and outcome rules.
- Native emergency operation ownership, existing international response
  attribution, rescue mastery and payments are unchanged. No fabricated
  incident, second random roll, refund or second completion is introduced.
- Java 21 standalone smoke passed 87,381 exhaustive ordered candidate-list
  cases, the 512-candidate cap and duplicate rejection. Exact helper source
  hash verified. Added matching JUnit and a real native emergency fixture
  covering a recently failed strongest guild, rested lawful alternative,
  real settlement, debrief and replay. The native integration has not run.
- This is a provisional preference: native admission may still reject the
  preferred list; fallback applies when there is no reviewed ready alternative
  before native selection, not a second native dispatch after a failure.
  Native fixture acceptance and long-run emergency balance remain mandatory.
  Extraction, reinforcements inside an ongoing encounter, multi-stage
  simulation and physical/offscreen handoff are not implemented by this slice.
  Latest confirmed full addon CI remains 82b8813 (46934708230); subsequent
  builds have been cancelled or are not yet visible. No production release.

## Twenty-seventh slice: disclosed national standings (3.16.2 / 3.16.8)

- Country rankings now use the active, disclosed civic registration and
  its recorded rescues, clear and discovery counts. Nationality remains
  the grouping authority; native identity must still be alive and registered
  in the country ledger. Concealed, unregistered, suspended, retired and
  unreadable records cannot fall back to publishing internal native stats.
- The native internal level is neither a ranking tie-break nor a public DTO
  field. The Countries overview, ranking rows and narration no longer
  display RPG levels. Rank first, then public rescues, clears and discoveries,
  stable names/UUID only for ties. Native rank mechanics, growth, XP,
  nationality and salary are untouched.
- Keep the existing country wire layout: send a constant 1 in the obsolete
  legacy level slot, validate and discard that slot when reading. No live
  Hunter level is serialized by the new writer. Old clients may still label
  that compatibility constant as level 1; matching addon versions are required
  for the updated presentation. No wire protocol change or save migration.
- Exact standalone Java 21 smoke passed 2,002 comparisons against an
  independently written full-sort oracle (333,680 candidate observations,
  including two full 16,384-record inputs), duplicate, rank and immutable
  result checks. Added JUnit and native country fixture/wire tests for
  disclosure, internal-level independence, stale records and old payloads.
  The latest full native/client build is still pending.
- This resolves the addon's country ranking exposure only. The pinned native
  Hunter Society hub and dossier UI still retain the earlier numeric fields
  pending a targeted client-contract audit. Full 3.16.2 acceptance is open.
- Save this implementation on a dependent checkpoint branch while the
  a659ae1 addon builds and c5134a9 native audit are queued. Do not repeatedly
  advance PR #55 and cancel its exact-source verification. Fast-forward only
  after checking the base head/results; no main/release/Test Studio change.

## Twenty-eighth slice: contextual native abstract guild encounter pressure (3.16.10)

- Expanded pinned inventory [46946445578](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46946445578)
  passed for c5134a9. It confirms the distinct GateWorldRuntime.tryStartNpcRaid,
  resolveNpcRaid, setObservedByPlayer, clearGateRuntime and observed-completion
  methods, and the gateTeamPower call in the abstract resolver before native
  recordRaidProfiles and guild settlement. IndependentHunterWorldRuntime has a
  separate resolver. These are symbolic references, not a completed native
  control-flow or runtime test.
- Add a three-stage approach/attrition/objective calculation over the actual
  occupied native NPC guild roster, current role, power, fatigue, injury,
  discipline, reliability and native red-gate flag. Forecast exertion is
  local computation, not another fatigue or cooldown ledger. It adjusts the
  native abstract resolver's team-power requirement within a provisional
  80–160% band. The original random comparison, operating costs, recorded
  casualties, progression, guild money and gate cleanup remain authoritative.
- Only a successfully started native raid while tactics are enabled receives
  the persisted exact gate/guild/start/rank/roster token. An actual native
  observer-entry callback or native runtime clear invalidates it. Existing
  occupations, a stale token, a changed roster, a loaded participant body,
  an active observer or unsupported/malformed data keep native behavior.
  No existing physical outcome or physical boss state is modified.
- Java 21 standalone smoke passed 54,541 scenarios for role/threat/power,
  monotonic fatigue and injury, red-gate pressure, deterministic shuffled
  rosters and duplicate rejection. Exact helper source hash verified. Added
  JUnit and actual native start/observer fixture coverage; these integration
  tests are not executed evidence.
- This applies actual contextual pressure to native unobserved guild outcomes.
  It is not a persistent per-encounter battle engine, and does not yet add
  special power casts, scouting, voluntary mid-raid extraction, independent
  abstract outcome integration or mid-raid reinforcement. Forecast pressure
  is not a report of defeated enemies. Both physical/offscreen acceptance and
  native integration remain pending. The dependent checkpoint branch protects
  the queued a659ae1 native CI from another premature cancellation.

## Twenty-ninth slice: contextual native independent encounter pressure (3.16.10)

- Rechecked the successful pinned symbol inventory run [46946445578](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46946445578).
  The independent runtime's advanceGroups invokes canClaimForIndependentRaid.
  Its separate resolveLiveRaids reads the occupied native Hunter IDs and calls
  gateTeamPower, teamPower, the native probability clamp and random roll, then
  finishRaid. Observed completion and fallback are separate. The audit provides
  symbols and invocation references, not verified local-variable frames.
- Add an invocation-scoped bounded candidate tracker around the actual native
  advanceGroups pass (64 distinct candidates/invalidation entries maximum).
  Only a candidate checked by the original native admission that becomes an
  actual live independent occupation after that pass receives the token. A
  recursive pass invalidates the outer scope; exceptions remove the scope.
  Observer entry and native clear invalidate ownership. No loaded-gate scan,
  native admission override, additional random roll or raid creation.
- Persist the exact gate/group/due/rank and sorted native participant IDs and
  activity start ticks. The existing three-stage pressure calculation uses
  current power, class, fatigue, injury, discipline and reliability at the
  actual independent abstract requirement call. The original independent
  probability, settlement, public contracts, loot, recovery, and physical
  completion remain native. Old occupations, malformed data, player affiliation,
  loaded bodies, changed identity/due and missing ownership retain the original
  requirement. The independent resolver has no audited guild red-gate flag;
  no extra red-gate modifier is invented.
- Added a native portal fixture for default-off behavior, duplicate eligibility,
  unoccupied gate refusal, observer invalidation, fresh scope and recursion.
  These are authored tests, not executed evidence. Full addon compilation,
  MixinExtras local capture and positive actual native independent admission,
  contextual outcome, save/reload, observed handoff, and exactly-once settlement
  tests remain mandatory. No claim that a real independent raid has passed.
- Keep this slice on the dependent checkpoint branch. No PR #55 head change,
  merge, published release or active Test Studio pack change. Persistent
  encounter progression, special power execution in abstract encounters,
  scouting, retreat/extraction and reinforcements are still open.

## Thirtieth slice: persistent deterministic encounter core (3.16.10d/e/f)

- Add isolated `ExpeditionProgress`, a bounded, immutable operation plan and
  resumable encounter state (50 participants, 32 objectives, 8 KiB input cap).
  Each admitted world-tick observation advances at most one tactical turn.
  Seeded per-participant decisions track objective work, condition, fatigue,
  cover, reach and elapsed time across ordered objectives. Withdrawal consumes
  its own turns and hostile pressure. Objective completion, withdrawal,
  incapacitation and a deadline are distinct terminal states. Terminal or
  replayed observations cannot advance the state.
- Versioned strict binary round trip retains the exact operation identity,
  scenario plan, members, condition, fatigue, phase, turn and last observed
  tick. No free recovery, native XP, inventory, mana, reward, injury, death or
  gate-clear commit exists in this class. Caller must preserve malformed
  original bytes on rejection. This is a first-party model requiring reviewed
  actual content and native ownership before activation, not a native saved
  expedition or evidence of actual Minecraft enemy combat.
- Standalone Java 21 smoke passed 4,000 seeded scenarios, 187,120 step
  observations and 3,268 terminal trajectories, including repeat/reload,
  roster order, condition/fatigue monotonicity, withdrawal, deadline and
  truncated checkpoint rejection. The committed model blob
  `16048152ab4fe1f42c7dc9d56f048f25ab14bd6b` matches the tested source.
  Added equivalent JUnit tests (not run in Gradle here).
- Tighten the previous independent candidate tracker: a native observer
  callback before the first eligibility check now invalidates later adoption
  during the same pass, and overflow of the observation set fails closed.
  Extend the native fixture; it has not executed.
- Model limitations: no native world-cycle scheduler or persistent native
  envelope yet, no reviewed enemy/ability descriptor adapters, supplies,
  special casts, leader succession, morale, safe rest, scouting intelligence,
  actual reinforcement/rescue commitments, partial native settlement, verified
  physical handoff, or authorized UI. The local condition model is not a
  separate native HP ledger. Do not feed its simulated outcomes into
  recordRaidProfiles or mark a gate cleared. Preserve the currently native
  outcome and physical authorities until their full contracts pass.

### Completion gate for the entire phase

The accepted roadmap is broader than tactical encounters. The 30 checkpoint
slices do not close any unverified subphase merely by adding a model or a test.
Remaining high-level implementation and acceptance obligations include:

| Scope | Outstanding obligations |
|---|---|
| 3.16.1 | Default original-world activation, complete canon-free replacement and history/role compatibility, original appearance and institutional generation |
| 3.16.2 | Audit/adapt remaining native public and admin level/XP presentations, verify earned growth and private-data boundaries |
| 3.16.3 | Actual lawful guild consolidation/dissolution, claim preservation, configurable political and economic competition |
| 3.16.4 | Broader finite procurement/production and regional stocks; coordinate Phase 6 content and Phase 4 transport |
| 3.16.5 | Validate new specialty curricula, add actual skill-performance evidence where supported, verify qualification-to-career integration |
| 3.16.6 | Validate masterwork commissions; add original design discovery, modded equipment production and broader authorized agent negotiation |
| 3.16.7 | Remaining governance decisions and Phase 5 tournament integration |
| 3.16.8 | Detailed verified news, interviews, archive/history integration, disclosure acceptance |
| 3.16.9 | Remaining creation settings, safe migration, owner authorization, rendered pages, measured population presets and long-run workloads |
| 3.16.10 | Reviewed content/capability adapters, authoritative encounter scheduler and save envelope, real rest/retreat/rescue/reinforcement, conserved native settlement, handoff and UI |

No default change, merge, publication, or activation until exact-source
native, rendered and pack compatibility gates pass. The 50,000 population
target remains explicitly unsupported until capacity and measured workloads
justify it.

## Thirty-first slice: specialty academy assessments and tuition protection (3.16.5)

- The existing native paid academy lesson owner now uses the immutable
  biography specialty to assess seven distinct advanced curricula. Existing
  Foundations and Field qualification requirements remain. Advanced study
  requires fresh paid lessons and actual native raid/victory counters after
  the recorded Field qualification, plus the existing total minima. The
  curriculum thresholds are provisional balance decisions, not evidence of
  individual blocking/healing/accuracy/scouting performance.
- Freeze the prior field qualification's day, training, paid lessons, raids
  and wins in the advanced credential. Verify track consistency with the
  biography and reject invalid, contradictory or regressed counters.
  Old advanced credentials without the optional specialization evidence
  remain earned and do not receive a retroactive specialty examination.
  New native Tanker biographies correctly use the protection curriculum;
  existing general biographies keep their general curriculum.
- Before any native payment, defer the next assessment lesson when its
  study threshold would be reached but field evidence is insufficient.
  Invalid/regressed native counters also defer rather than charge. Resume
  the actual paid lesson when the evidence qualifies. No new reward,
  rank, gold, XP, native raid outcome or alternative academy owner is added.
- The existing Academies page lists all seven requirements and the tuition
  policy. Disclosed Hunter records show earned specialization without
  publishing the underlying evidence or concealed identities.
- Java 21 standalone smoke passed 3,420,144 combinations of specialty,
  field baseline and subsequent evidence, plus legacy, replay, malformed
  evidence and tuition deferral checks. The exact committed model blob
  `78ef63b562c8e22d9cf567e1640f7fa3515a7246` matches the tested source.
  Added JUnit coverage and extended biography round-trip/migration cases.
  Authored a native fixture exercising real tuition and XP transactions
  over controlled day inputs; it checks that the missing field requirement
  prevents payment and that valid seeded historical counters allow
  assessment to resume. That fixture and the full Gradle suite have not
  been executed here.
- Still required: skill-specific actual combat performance evidence where
  the native runtime supports it, curriculum balance, advanced graduate
  career placement and rendered/native acceptance. Physical academies
  remain Phase 4. No changes to main, the open PR head or the active pack.

## Thirty-second slice: exceptional blacksmith masterwork commissions (3.16.6)

- Extend the existing paid native-recipe commission transaction with an
  explicitly selected Masterwork quote. An available blacksmith must have
  at least 60 recorded professional work days and 85 native professional
  reputation; concealed providers are not offered through this path.
- The first supported technique is intentionally narrow: ordinary unmodified
  vanilla damageable equipment from a registered vanilla crafting recipe,
  with native maximum durability between 100 and 5,000. It requires all
  original recipe ingredients and two additional ordinary native repair
  materials, plus two extra paid work days. The output has a visible
  Masterwork name and 15% additional maximum durability rounded down.
  These are provisional balance decisions. Modded Phase 6 equipment, X,
  Omega and God-rank rules, attack attributes, armor, rarity and enchantments
  are not changed. The technique is not a unique invented equipment design.
- Quote acceptance retains the existing authenticated inventory snapshot and
  price/duration recheck. Actual inputs and native gold enter the existing
  escrow; cancellation, completion, native pay and claim use the same
  existing order owner. Prepared output components survive order saves.
  No second wallet, free ingredient source, extra XP, unique item owner or
  automatic NPC reward is introduced.
- Java 21 standalone smoke passed 43,939 qualification, durability, duration
  and boundary cases plus extreme integer checks. The exact committed rules
  blob `6bd547f63a3c971e65877b46edd356ac0142ee57` matches the tested source.
  Added equivalent JUnit coverage and a native fixture for insufficient
  reputation/work, missing ingredients, payment, cancellation, saved output
  components, finite labor and one-time claiming. The native fixture seeds
  historical work-day inputs rather than claiming to simulate 60 real days.
  Full addon compilation, actual native tests and rendered quote acceptance
  have not been run on this source.
- Still required: original equipment design discoveries and finite specialist
  invention/commission integration with the actual Phase 6 material/recipe
  registry, broader autonomous NPC procurement and production, actual
  profession-specific work evidence (the existing work-day counter spans
  careers), durability compatibility and balance testing. Do not treat a
  masterwork name as a Unique/X/Omega/God rarity or claim full 3.16.6 closure.
  No change to main, the open PR head, published release or active pack.

## Thirty-third slice: earned specialist signature designs (3.16.6)

- Ordinary masterwork orders placed after this slice retain the exact smith,
  native recipe ID and native item ID in the existing working escrow. A
  successful paid WORKING -> READY transition can record one study receipt,
  after checking the saved output matches the supported ordinary masterwork
  components. Cancelled, merely quoted, old untracked and signature orders
  grant no study credit. Three distinct paid masterwork completions on
  different native society days unlock the corresponding design for that
  smith only. Receipts cannot be reused across keys; repeated callbacks or
  same-day completions cannot accelerate the same design.
- The optional versioned design ledger is saved inside CommerceState.
  Maximum 2,048 study records, 16 per smith, three receipts per record, and
  640 KiB input cap. Capacity exhaustion leaves ordinary masterwork delivery
  intact. Unknown/future or malformed records follow the enclosing commerce
  quarantine; older saves without the field remain empty and never receive
  retroactive discoveries. The ledger owns no equipment, XP, money or recipe
  registration.
- A qualified available smith with the exact learned recipe and item can
  quote a separately funded signature masterwork. It consumes the original
  native recipe plus four extra compatible repair materials and four extra
  paid work days, and grants 25% additional maximum durability (rounded
  down) relative to the ordinary native item. This is a conservative
  provisional signature technique for the reviewed vanilla equipment range,
  not a new unique rarity or unrestricted modded recipe invention. Ordinary
  15% masterwork remains independently available. The existing commission
  escrow, cancellation, claim, payment and work transaction own delivery.
- Services lists learned designs of available nonconcealed master smiths.
  Enter `Signature: minecraft:iron_sword` (or the listed recipe ID) using
  the smith's Masterwork quote action; the existing quote confirmation and
  inventory checks remain. No new client packet or extra action slot.
- Java 21 standalone smoke passed 200,000 randomized receipt observations,
  1,412,274 total checks, full-capacity round-trip (561,928 encoded bytes),
  cross-smith/recipe isolation, replay, strict malformed/truncated decode
  and durability boundary cases. Exact committed ledger blob
  `3ae0c9a9fd2f18f72aa719f2bc49d6cbb4e95bd2` matches the tested source.
  Added JUnit tests and a native fixture for actual paid orders, same-day
  completion, persistence, the learned signature quote and one-time claim.
  Those Minecraft/Gradle tests and rendered quote interaction have not
  executed on this source.
- Still open: truly original equipment designs and unique rarity integration
  through Phase 6's reviewed registry/material recipes, autonomous NPC
  commissioning/production and procurement, profession-specific work
  evidence, and native durability/equipment balance and acceptance. No
  X/Omega/God or modded item registry changes. No change to main, PR #55,
  published release or active Test Studio pack.

## Thirty-fourth slice: funded autonomous local NPC repairs (3.16.4/6)

- Added an owner-authorized, persisted Autonomous local workshops policy in
  the existing Society Policies page, default off in old and new saves.
  When enabled, the existing bounded lot cursor can arrange a repair for
  a severely worn, unequipped, regionally located owned weapon. Eligible
  independent offscreen NPC customers and blacksmith/engineer providers
  must be locally registered, idle and uncommitted. A bounded rotating
  64-identity window of the existing native actor snapshot finds providers.
- The initial supply market explicitly admits ordinary unmodified iron,
  gold, diamond and netherite repair materials through existing funded
  auctions. A damaged spare can bid for an actual locally listed compatible
  supply if no owned material is available. Native item compatibility
  checks, regional custody and auction rules remain authoritative.
  No stock is generated, and existing materials are held for actual repair
  demand instead of automatically resold.
- Native repair plans consume up to four compatible material units, each
  worth a quarter of the item's maximum durability, without consuming
  unnecessary units. Only equipment at least half worn is eligible for this
  initial policy. New orders use at most a quarter of the available native
  customer wallet; combined supply-bid and proposed labor cost are bounded
  at the time of procurement. These are provisional discretionary-spending
  and durability thresholds, not complete market balancing.
- The existing CommerceState order has a typed customer and an exclusive
  two-lot reservation. Equipment and materials remain their original
  owned lots in IN_WORKSHOP custody, not duplicate input/output stacks.
  The native customer pays once; the existing order cursor completes one
  paid work day, changes only equipment damage, consumes finite material,
  and releases the original lots. Missing/invalid item registries defer;
  busy or physically present actors defer. A dead, retiring, removed,
  migrated or no longer eligible customer/provider can cancel and refund
  without changing the reserved items. Unreadable regional data alone
  defers. Existing funded work/refunds remain valid when the policy is
  disabled. Claims and player UI exclude NPC orders; save decoding rejects
  orphaned, multiply reserved, inconsistent or wrong-owner workshop lots.
- Standalone Java 21 smoke passed 2,308,301 independent arithmetic and
  policy checks over bounded durability/material counts, randomized
  repair and native-wallet budgets, and extreme values. Exact committed
  rules blob `ea8aa545c234f613458dcf5afd2c903927c383ba` matches the
  compiled and tested source. Added equivalent JUnit coverage and a native
  regional auction/repair fixture exercising actual funded lots, typed
  ownership, policy pause, exact item components, one-day work, save/load
  and replay. The fixture, full Gradle compilation and rendered interaction
  have not executed here. The fixture directly books a native order;
  autonomous provider selection, cancellation, migration, long-run supply
  availability and performance still require native acceptance.
- Scope remains initial repairs of owned, unequipped weapons, not full
  autonomous recipe production, physically equipped gear servicing,
  specialist discovery from NPC-crafted equipment, or Phase 6 modded
  equipment integration. Original Unique, X/Omega/God-rank design and
  finite material production requirements remain open. No main merge,
  published artifact or active Test Studio pack change.

## Thirty-fifth slice: funded autonomous NPC ordinary recipe production (3.16.4/6)

- Extend the existing opt-in local workshop policy and lot cursor to an
  initial reviewed iron-sword recipe. Eligible independent offscreen
  Hunters with no owned or funded compatible weapon lot and an empty,
  wooden-sword or stone-sword native loadout can book a local available
  blacksmith. A rotating bounded 64-identity search uses the native
  actor snapshot. Existing stronger or unknown native loadouts defer.
- The initial crafting supply path admits actual ordinary iron ingots
  and sticks into existing auctions. An NPC with one sufficient owned
  ingredient lot may fund a compatible local auction for the missing
  ingredient using native wallet and regional price/admission checks.
  No starting inventory or material is created. Two actual local lots
  containing at least two iron ingots and one stick are required; the
  initial implementation does not aggregate multiple partial iron lots
  or procure every input from an empty inventory. Existing native
  autonomous equipment purchases are deferred during a funded NPC
  workshop order.
- Reuse typed NPC orders and exclusive IN_WORKSHOP custody; persist
  the two exact ingredient lot identities, frozen counts and region.
  Reject overlapping repair/craft reservations or wrong-owner and
  orphaned lots at load. No speculative output is saved. Actual
  registered vanilla iron-sword recipe matching, assembly, standard
  result components and absence of remainders are checked at booking
  and during paid work. Unknown/changed recipes or missing registries
  defer rather than mint a replacement.
- Use existing bounded work duration and native labor pricing; new
  bookings require at most one quarter of the customer's available
  native wallet. Only successful final work consumes two iron ingots
  and one stick and delivers one ordinary sword as a new owned lot.
  Nonempty remainders retain their original identities. A full
  warehouse may reuse only exhausted ingredient slots; otherwise
  completion waits. No duplicate inventory, fabricated XP or additional
  payment owner. Cancellation upon confirmed retirement, departure,
  migration or career invalidation refunds the full fee and releases
  the unconsumed stock via existing regional custody. Unavailable
  actors, unreadable regional records and insufficient capacity defer.
  Turning off new workshop bookings does not cancel funded work.
- Java 21 standalone smoke passed 2,744,021 exhaustive and randomized
  stock/capacity scenarios plus boundary checks. The exact committed
  rules blob `cc1f5037722dce49f55e513f2ed6d628725eebe8` matches the
  compiled and tested source. Added equivalent JUnit coverage and a
  native fixture exercising actual funded auctions, recipe booking,
  duplicate/unauthorized claims, save round-trip, retirement cancellation,
  partial work, exact material consumption and one-time product delivery.
  The native fixture has not executed; full Gradle compilation, automatic
  provider/procurement selection, capacity pressure, migration and
  rendered policy acceptance remain unverified.
- This is the first ordinary NPC production recipe, not a complete
  general recipe/material planner. Remaining specialist scope includes
  broader finite procurement, NPC masterwork and signature production,
  genuine profession-specific invention evidence, Phase 6 equipment
  recipes and balance, and physical workshop interaction. No main merge,
  published artifact or active Test Studio pack change.

## Thirty-sixth slice: NPC-funded masterwork and signature equipment (3.16.4/6)

- Extend the reviewed autonomous iron-sword recipe to Ordinary, Masterwork
  and Signature quality. Masterwork requires the existing earned master
  blacksmith qualification; Signature additionally requires the exact
  smith/recipe/item learned-design record. Use actual compatible vanilla
  iron ingots for the additional materials, the original native recipe,
  and the same durability and labor policy as player commissions. Ordinary
  consumes two ingots and one stick, Masterwork four ingots and one stick,
  Signature six ingots and one stick. The latter two add two/four paid work
  days and 15%/25% maximum durability respectively, rounded down.
- Within the existing bounded 64-identity local provider sample, prefer the
  highest affordable authorized quality available from real stock, then the
  cheaper equivalent quote. Choose the smallest sufficient owned iron lot
  per quality and the smallest sufficient stick lot; this handles capacity
  reuse and avoids ignoring extra materials behind the first ordinary lot.
  The existing quarter-wallet limit applies to labor; the initial procurement
  path still buys only missing ordinary ingredients, not speculative premium
  stock. Native stronger loadouts, active orders, unsupported recipes and
  unavailable providers preserve the existing gates.
- Persist the chosen quality, frozen enhanced base durability and exact
  original lot reservations in the existing typed NPC order. Old ordinary
  reservations retain their previous representation. Save validation rejects
  impossible material counts, quality-specific duration or missing learned
  signature evidence. Actual recipe, item and repair compatibility and frozen
  enhanced durability must still agree at completion; otherwise defer.
  Consume materials only after final paid work and capacity validation.
  Cancellation and policy pause preserve the existing refund/custody contract.
  No additional inventory, currency, item IDs, damage/armor modifiers or
  rarity levels are introduced.
- Actual completed NPC masterworks contribute to the same bounded learned
  design ledger as player orders, using the native order identity and day
  after conserved product/payment settlement. Signature deliveries do not
  grant more discovery evidence. Equipment acquisition messages now describe
  owned equipment rather than incorrectly attributing a crafted item to an
  auction. The owner policy page describes the new available quality choices.
- Java 21 standalone smoke actually passed 400,080 independent quality,
  stock, capacity and budget scenarios, plus durability boundary checks.
  The compiled quality rules blob
  `0ab199d3bc04f5f16fa36713c993f39411e598a6` matches the committed source;
  the existing native pricing and masterwork/design/repair helper blobs
  also match the tested inputs. Added equivalent JUnit regressions and
  a native fixture for three completed NPC-funded masterworks followed
  by a learned signature, real auctions, qualification denial, exact
  ingredient consumption, payment, persisted quality, and replay.
  The native fixture seeds historical professional work-day inputs rather
  than asserting 60 actual days of live gameplay. Neither full Gradle
  compilation nor these Minecraft fixtures or rendered acceptance have run
  on this exact source.
- Still open: production of additional registered recipes and aggregated
  material stocks, procurement from an empty inventory, actual autonomous
  provider/quality selection acceptance, profession-specific earned evidence,
  genuinely new equipment inventions, Phase 6 equipment registry/materials,
  and native durability/market balance. This slice is not Unique/X/Omega/God
  integration. No main merge, PR #55 head change, release or active Test
  Studio pack change.

## Thirty-seventh slice: additional reviewed autonomous sword recipes (3.16.4/6)

- Add stone and diamond swords to the existing iron-sword workshop
  owner. The reviewed recipe descriptor pins exact vanilla recipe/item
  ID and primary material (cobblestone, iron ingot or diamond). Every
  order still verifies the registered native recipe, exact ordinary
  result components, material compatibility and no container remainder.
  Each consumes two primary materials and one stick, plus the existing
  two/four extra primary materials for Masterwork/Signature.
- Prefer higher material tiers among complete affordable local stock,
  then higher authorized craftsmanship quality and lower labor price.
  A bounded 64-identity provider sample is reused across all three recipes.
  Only absent, wooden or known inferior ordinary sword loadouts qualify;
  already owned/funded compatible weapons, unknown/modded or equal/stronger
  native loadouts prevent new orders. This is a conservative upgrade
  rule, not a generalized combat equipment score.
- An eligible customer with partial owned stock may procure the missing
  ordinary material via an actual funded local auction. No stock is
  minted and no new procurement from empty inventory is enabled. Existing
  one-lot-per-ingredient and quarter-wallet restrictions remain.
- Persist the exact selected recipe on new non-iron reservations; old
  iron reservations preserve their prior representation. Signature
  eligibility, native assembly at completion and completed masterwork
  discovery receipts are keyed to that specific recipe and smith.
  Preserve existing order ownership, material conservation, labor,
  refund, capacity and physical/offscreen guards.
- Executed Java 21 standalone smoke: 431,274 recipe/loadout/stock/capacity
  cases passed, and the previous 400,080 quality/stock/budget cases
  passed again. The tested source's git blob
  `8096ffa305cd5ab0794803e0cb55e6ab6ac9566d` matches the committed source.
  Added matching JUnit and a native GameTest fixture for actual paid
  stone/diamond masterwork orders, wrong-material rejection, saved recipe
  identity, finite material consumption and independent design receipts.
  The fixture seeds historical professional qualification evidence.
  Full addon compilation, Minecraft execution, autonomous chooser,
  procurement and rendered policy acceptance have not run.
- No netherite smithing, arbitrary modded recipes, multi-lot aggregation,
  armor/ranged production or Phase 6 new-item registry integration yet.
  Truly original equipment inventions remain open. No main merge,
  published release or Test Studio activation.

## Thirty-eighth slice: funded starter material procurement (3.16.4/6)

- Extend the existing native actor auction decision with an opt-in local
  starter procurement path. An eligible independent offscreen Hunter with
  no owned crafting supplies, no compatible owned or funded weapon, and
  a known inferior loadout can consider the reviewed stone, iron and
  diamond sword recipes. A single bounded 64-identity provider sample,
  valid native recipe, actual local primary-material and stick auctions,
  lawful native bidding and a currently available blacksmith are required.
- Compare complete ordinary ingredient-plus-labor quotes; the combined
  price must fit one quarter of the customer's current native wallet.
  Select the least expensive complete feasible quote, preferring the
  stronger reviewed recipe only on a price tie. Bid on just the primary
  material through the existing native auction owner. An already funded
  supply or in-transit supply defers another starter purchase; the
  existing owned-stock cursor can buy the other ingredient after arrival.
  Every later bid/commission is independently revalidated. No second
  ingredient, provider, price or delivery is guaranteed by the initial
  quote; a closed/outbid/unaffordable listing may leave the first material
  owned until another feasible opportunity. No synthetic stock, money,
  reservation or credit is introduced.
- The native actor backlog now uses the current observed cycle for
  auction expiry, not the older queued cycle. Existing funded bids and
  the prior NPC workshop order owner continue to own settlement and
  crafting. No new save schema or inventory is introduced.
- Java 21 standalone smoke passed 400,000 randomized quote/selection
  and deterministic offer-ordering checks plus budget boundaries.
  The committed pure rules blob
  `9eb1af215af2a35019971af456d428f871660b8b` matches the tested source.
  Added JUnit coverage and a native fixture for actual auction stock,
  missing-offer/budget refusal, one funded bid from empty stock, repeated
  decision, save decoding, separate arrival and later paid native craft.
  The fixture invokes the starter and owned-stock decisions with a
  controlled native actor sample; full scheduler performance, native
  GameTest execution, Gradle compilation and rendered policy acceptance
  have not run.
- Remaining: aggregated ingredient lots, broader recipes including armor
  and ranged equipment, stronger procurement continuity and concurrent
  auction timing, Phase 6 equipment/material integration, and original
  equipment invention. No main merge, release publication or Test Studio
  activation.

## Thirty-ninth slice: aggregate finite owned workshop material lots (3.16.4/6)

- Replace the single primary-material stack requirement for the reviewed
  stone, iron and diamond sword commissions with a bounded deterministic
  allocation across actual compatible local stock. Use smallest stacks first
  with stable UUID ordering. Ordinary/Masterwork/Signature require exactly
  two/four/six primary units respectively plus one stick; at most six
  primary lots and one stick lot can be reserved. No arbitrary recipe or
  material substitution, stock generation or inventory copy is introduced.
- The existing typed NPC order and regional custody remain the owners.
  Persist every reserved lot's UUID, original count and consumed quantity.
  Preserve the exact single-lot save representation and existing booking
  overloads. Validate summed material requirements, unique identities,
  original first-lot fields, quality, recipe and region; the enclosing
  commerce decoder rejects orphaned or multiply reserved stock.
- Before final work, revalidate each actual reserved ordinary stack,
  material registry identity, frozen quantity and owner/location, exact
  native recipe, quality authorization evidence and output capacity.
  Precompute every remainder. Consume only the agreed quantities and
  deliver exactly one item using the existing paid order transition.
  Exhausted lots release warehouse slots; partially consumed lots retain
  their original identity. Cancellation refunds and releases every
  reserved lot without modifying the material. Unknown data defers.
- The autonomous chooser aggregates owned stock by reviewed material,
  evaluates capacity-safe plans per quality, uses the existing bounded
  provider sample and native budget. When sticks are already owned,
  partial primary stock can bid for the remaining ordinary units instead
  of purchasing an unnecessary full two-unit ingredient lot.
- Java 21 standalone smoke passed 600,000 randomized allocation scenarios,
  plus quality/budget, deterministic order, full-capacity and duplicate
  identity checks. Tested helper blob
  `f77ec4c1cb64c59c46bd0d4286118e447bddd315` matches the committed source.
  Recompiled the existing pure commerce helpers and reran all 431,274
  recipe/loadout cases, 400,080 quality cases and 400,000 starter
  procurement checks successfully. Added JUnit regressions and a native
  auction/commission fixture for split masterwork stock, save decoding,
  corrupt duplicates, provider retirement refund, exact residual material
  and one-time delivery. Full addon compilation, GameTests and rendered
  native acceptance remain unexecuted on this source.
- Remaining: broader recipe shapes and multiple ingredient types,
  ranged/armor production, stronger partial procurement continuity
  (an isolated insufficient primary lot with no sticks is not a
  complete procurement plan), physical workshops and Phase 6 materials
  and genuine original equipment design integration. No change to
  the existing main branch, open PR head, published release or active pack.

## Fortieth slice: funded autonomous ordinary bow commissions (3.16.4/6)

- Add the ordinary native bow recipe for independent offscreen Ranger/Archer
  NPCs with absent, wooden-sword or stone-sword fallback loadouts and no
  compatible owned/funded weapon. Existing native safety and role checks
  remain authoritative. Do not automatically replace stronger, existing
  ranged or unreviewed modded equipment.
- Use the actual registered 3x3 native bow recipe and exact ordinary
  result components with no container remainder. Reserve three real
  sticks and three real string units across up to six owned local lots.
  Each material group uses deterministic smallest-stack allocation.
  Revalidate every actual reserved lot, count, material, owner, region
  and warehouse capacity before settlement. The existing paid order
  owner releases exhausted slots, retains exact partial remainders
  and delivers one ordinary bow after native work. No speculative
  owned product, additional XP, currency or inventory owner.
- Extend the owner-opt-in workshop policy to actual ordinary string
  auctions. The native actor cursor can quote missing stick/string
  supplies and labor even from an empty inventory, requiring the
  combined current quote to fit one quarter of native gold. Place
  just one actual funded local bid at a time; existing outstanding
  bids/transit defer additional procurement. Eligible ranged Hunters
  retain their compatible local supplies for a later decision. Subsequent
  purchases and workshop availability are not guaranteed. Existing
  native equipment auction fallback remains when the bow plan cannot
  proceed.
- Persist the two ingredient-group reservations in a distinct typed
  NPC bow order under the existing commerce save, rejecting mixed,
  duplicated, wrong-owner and orphaned reservations. Existing sword
  and repair order representation is unchanged. Retirement/migration/
  career or known loadout invalidation releases all stock and refunds
  the actual reserved fee; unreadable location or unavailable actors
  defer. Disabling new workshops does not cancel funded work.
- Executed Java 21 standalone smoke: 200,000 randomized two-group
  allocations and 200,000 funding quotes passed, plus role, capacity
  and duplicate-lot boundaries. Exact compiled helper blob
  `f598481b5454f0ed8ffd75361eaa56449cb569bc` matches the committed source.
  Recompiled existing pure commerce helpers and reran 600,000 material
  allocation, 431,274 sword recipe, 400,080 quality and 400,000 starter
  procurement scenarios successfully (1,831,354 prior cases).
  Added JUnit regressions and native GameTest fixtures for split-stock
  bow commission, cancellation, exact item and payment delivery, save
  decoding and the starter bid decision with controlled actor samples.
  Full Gradle compilation, the native fixtures, actual NPC bow combat/
  equipment materialization and long-run scheduler acceptance have not
  been executed on this source.
- Ordinary bows only: no crossbow/arrow production, premium bow
  durability, new ammunition behavior, armor equip-slot ownership or
  Phase 6 equipment changes. Partial supply procurement still requires
  a sufficiently large missing-material listing. Waiting stock can
  remain owned while an eligible ranged customer seeks supplies.
  No main merge, release publication or Test Studio activation.

## Forty-first slice: shared bow and crossbow workshop production (3.16.4/6)

- Generalize the existing ordinary ranged workshop path to native bow and
  crossbow recipes. Crossbows consume three actual sticks, two string,
  one iron ingot and one tripwire hook from at most seven reserved
  material lots. Bows retain their three-stick/three-string recipe.
  Each exact ordinary vanilla item and 3x3 native recipe is revalidated
  with the registered result and no container remainder. Existing
  native weapon safety/role checks must pass; no bypass is added.
- Only eligible independent offscreen Ranger/Archer NPCs with absent or
  reviewed basic fallback loadouts participate. Existing bows, crossbows
  or unknown/stronger loadouts are not automatically replaced. The new
  workshop choice considers bows and crossbows as alternatives, not a
  universal combat-power ranking. Prefer complete owned stock, then
  cheaper equivalent labor or complete currently affordable missing
  ingredient quotes, with ordinary bow first on a tie.
- The bounded native actor sample and existing lot market supply actual
  providers and auctions. Missing-material quotes include all still
  missing recipe groups and labor, capped at one quarter of native gold.
  Fund only one real auction per decision and defer while supply is
  already funded/in transit. Later offers and completion remain
  conditional. Iron and ordinary tripwire hooks may enter real workshop
  supply auctions; no new supply generation or second wallet.
- Reuse the typed ranged order and shared final settlement, payment,
  cancellation and exact per-lot consumption. Preserve the existing
  two-group bow save shape. Crossbow reservations explicitly persist
  the recipe and all four groups; malformed, missing or duplicate
  reservations are rejected by the existing decoder. No speculative
  inventory or new equipment ownership ledger.
- Executed Java 21 standalone smoke: 400,000 randomized ranged recipe
  allocation scenarios (both recipes) and 200,000 complete funding
  cases passed, plus exact capacity, duplicate and role boundaries.
  Recompiled all existing pure commerce helper sources; reran the
  previous bow smoke (200,000 allocation and 200,000 funding cases)
  successfully. The exact tested ranged rules blob
  `0e13e5284bff1e6ea2d5f4f614ccb25848af38da` matches the committed source.
  Added JUnit and a native fixture with actual funded crossbow material
  auctions, missing-hook refusal, controlled native automatic chooser,
  four-group persistence, corrupt save rejection, exact finite work
  and single owned product. Full Gradle compilation and native
  GameTests are not executed here. The pinned audit log did not establish
  native crossbow-specific combat acceptance, so crossbow materialization,
  native attack/reload/ammunition behavior and long-run scheduler
  performance still require actual Minecraft verification.
- Still open: arrow and other ammunition production with actual native
  consumption, armor slot ownership/equipment, physical workshops,
  wider equipment and Phase 6 material integration, and genuine new
  equipment invention. No change to main, published release or active
  Test Studio pack.

## Forty-second slice: finite owned ordinary arrow production (3.16.4/6)

- Add autonomous ordinary arrow batches for available independent Ranger/
  Archer NPCs whose known native main weapon is a vanilla bow or crossbow.
  Use the actual registered arrow recipe: one flint, one stick and one
  feather produce exactly four ordinary arrows with native default item
  components and no crafting remainder. Use actual owned local lots and
  the existing paid order owner, not a separate ammunition inventory.
- A provisional 16-arrow owned-commerce-stock target prevents speculative
  unlimited batches. Count actual arrow lots belonging to the customer or
  already funded by them, including regional freight and auction custody.
  Book only when a full batch fits (at most twelve already owned/funded
  arrows). Recheck the stock target before work and refund/cancel if other
  known stock makes the order unnecessary. Unknown item data defers.
  This cap applies to autonomous production, not arbitrary external
  purchases or any unverified native combat ammunition inventory.
- Reuse the opt-in native actor cursor and a bounded local blacksmith
  sample. Missing actual flint/stick/feather offers plus labor must fit
  one quarter of native gold; fund only one existing auction at a time,
  revalidate subsequent offers, and defer while compatible supply is
  already funded or in transit. Eligible NPCs retain their owned arrows
  and relevant materials under the enabled workshop policy. Ordinary
  arrow items and recipe supplies can enter the existing market when
  enabled. No free stock generation, guaranteed subsequent purchases,
  or direct native combat use is introduced.
- Persist the exact three material lot identities and original counts
  under the existing typed NPC order. Shared ranged settlement validates
  each real item and quantity, region, warehouse capacity and the actual
  registered output before final payment, consumption and delivery.
  Exhausted lots release slots; partial remainders retain identity.
  Existing bow/crossbow/sword/repair save shapes are unchanged. Unreadable
  data and unavailable actors defer, while known retirement/migration/
  career or loadout invalidation uses the existing refund and custody path.
- Executed Java 21 standalone smoke: 200,000 randomized arrow allocations
  and 200,000 funding scenarios passed, plus cap, role and duplicate-lot
  boundary checks. Exact compiled helper blob
  `b72d039bfb8b1d34d9023e5d6afb464cc9f3d7a8` matches the committed source.
  Recompiled pure commerce helpers and reran one million previous
  bow/crossbow allocation and funding scenarios successfully.
  Added JUnit and a native fixture for actual funded supplies, twelve
  existing arrows, controlled automatic booking, malformed saved
  reservations, exact batch delivery, residual material quantities,
  stock-target denial and same-day replay.
- Full addon compilation, the native fixture, scheduler performance and
  rendered/native equipment acceptance have not been executed. The pinned
  native audit does not establish a safe arrow-consumption hook. This
  slice produces finite warehouse-owned arrows only; combat transfer,
  shot-by-shot consumption/replenishment, actual crossbow reload, armor
  production/equip-slot ownership, physical workshops, Phase 6 equipment
  integration and genuine equipment inventions remain open.
  No main merge, release publication or Test Studio activation.

## Forty-third slice: finite owned iron armor reserve production (3.16.4/6)

- Add ordinary iron chestplate, leggings, helmet and boots commissions
  using the actual registered vanilla crafting recipe, exact default
  result components and no crafting remainder. Respect the original
  eight/seven/five/four ingot quantities (24 for the complete set).
  Allocate across up to eight real compatible local iron lots, smallest
  stacks first, with deterministic UUID tie-breaking. Each reservation
  records exact lot identity, original count and consumed quantity.
- Existing eligible independent offscreen NPCs can commission one
  missing owned reserve piece per known armor slot. Recognized ordinary
  vanilla armor already owned or funded, including freight and auction
  custody, blocks a duplicate reserve slot. Unknown armor or unreadable
  item records defer. This mask describes actual commerce-owned
  property, not the native combat entity's current armor.
- Reuse the owner-opt-in native actor cursor and bounded local blacksmith
  sample. Prefer a feasible fully owned-stock recipe in chest/legs/
  head/feet order; otherwise quote a real missing-iron lot and labor,
  choose the least expensive currently affordable offer, and fund just
  one native auction. The quarter-wallet limit, regional checks, native
  auction and order authority remain in place. Existing funded or
  in-transit iron defers a new purchase. No material generation, second
  inventory, credit or arbitrary registered recipe invention.
- Persist an exact typed NPC armor order in the existing commerce save.
  Reject mixed or duplicate reservations, unsupported recipes, invalid
  counts, wrong-owner or orphaned lots. At settlement revalidate actual
  owned-slot need, every reserved native ingredient, output capacity and
  registered recipe. Preserve exact original remainders and deliver one
  stored item with one labor payment. Retirement, confirmed migration or
  career invalidation and newly satisfied owned slots cancel/refund
  under existing custody. Retain one locally stored known armor piece
  per slot while the workshop policy is enabled, preferring greater
  native market value and stable ID ties; extra pieces may follow the
  existing resale path. Eligible Hunters with missing reserve slots
  retain their local iron for workshop opportunities.
- Actual Java 21 execution: 400,000 randomized armor allocation scenarios
  and 100,000 funding checks passed, plus recipe grid, owned-slot and
  duplicate-ID boundaries. The compiled pure helper blob
  `c8d0d8f6ce6a56a01ed9199c6b7236ba3d7cace3` matches the committed source.
  Recompiled all pure commerce helper sources and reran 400,000 arrow,
  600,000 bow/crossbow and 600,000 material-allocation scenarios
  successfully. Added JUnit coverage and a native fixture for actual
  funded split iron stock, retirement refund, saved recipe validation,
  all four native recipes, exact 24-ingot total, duplicate-slot refusal,
  and preservation of the native weapon loadout. The Minecraft fixture
  and full Gradle compilation have not been executed on this source.
- The pinned native profile audit identifies main/off-hand weapon
  IDs but does not establish an authoritative persisted armor-slot
  mapping and safe armor equip/capture/removal ownership lifecycle.
  This slice therefore does not assign worn armor, modify native
  armor attributes, change existing combat loadouts, or promise combat
  protection. Native armor equip integration, physical verification,
  armor upgrades/masterworks, combat ammunition consumption, scheduler
  performance, Phase 6 content and original equipment inventions
  remain open. No main merge, published release or Test Studio activation.

## Forty-fourth slice: earned iron and diamond armor reserve variants (3.16.4/6)

- Expand the four reviewed iron armor recipes to matching vanilla diamond
  armor, and support Ordinary/Masterwork/Signature craftsmanship for each
  exact recipe. The original native recipe consumes 8/7/5/4 appropriate
  ingots or diamonds for chest/legs/head/feet. Enhanced orders consume
  two/four additional compatible units and two/four extra paid work days,
  granting 15%/25% extra maximum durability using the existing shared
  policy. At most twelve real primary-material lots are reserved. No
  new attack, protection, rarity or registry-item definitions.
- Retain the old ordinary iron order and save representations. Other
  reviewed recipes persist the exact item/recipe, quality, enhanced
  base durability and all material reservations. Decode strictly and
  reject unsupported recipes, incorrect quality-specific labor or totals,
  wrong-owner/duplicate stock and signatures lacking exact learned
  design evidence. Existing material custody, capacity, refund and
  one-time product/payment settlement remain authoritative.
- New armor reserves fill absent owned slots. Automatic diamond upgrades
  consider already complete four-slot reserves and actually owned local
  diamond stock only. An occupied slot permits a diamond replacement
  reserve only when all corresponding owned armor is ordinary unmodified
  local unequipped iron. Unknown, damaged, custom, enchanted, other-tier,
  nonlocal or funded/in-transit armor blocks that upgrade. Never overwrite
  the old item or debit it as a recipe ingredient. Ordinary iron may
  become surplus after actual diamond delivery and follow existing
  resale. Protect custom and unknown locally stored armor from automatic
  reserve cleanup. Fill missing slots first and purchase only ordinary
  iron for missing-slot procurement; no speculative diamond purchases
  for armor upgrades. Quote actual local providers and select the
  highest affordable earned quality within the reviewed stock/tier.
- Completed paid NPC armor masterworks contribute to the same shared
  design ledger as player commissions, keyed to the exact smith, recipe,
  and item. Three distinct completed masterworks on different native days
  earn a signature; signature production itself grants no further study.
  The existing 60-work-day/85-reputation master qualification applies.
- Actual Java 21 execution: 480,000 randomized armor-tier/quality
  allocation scenarios and 480,000 associated qualification and budget
  checks passed, plus malformed/duplicate, full-capacity and reserve
  boundaries. Recompiled the helper sources and reran all 400,000
  original armor allocation and 100,000 funding scenarios successfully.
  Exact tested helper blob `7c29d65b73ec5140b356cf6efc5d03afcfc7aa2b`
  matches the committed source. Added JUnit regressions and a native
  fixture for actual purchased ordinary iron armor and split diamond
  stock, named-armor protection, frozen enhanced orders, three
  completed masterwork design receipts followed by one signature,
  conserved materials, payment, and repeat-order refusal. Historical
  qualification inputs are controlled fixture evidence, not live
  verification of sixty gameplay days. Full Gradle compilation and
  the Minecraft fixtures have not run.
- Native armor ownership audit remains a blocker to live equipping:
  the pinned profile symbol inventory exposes main/off-hand weapons
  and aggregate equipment fields, not authoritative per-armor-slot
  identities. Existing CommerceEquipmentMixin captures native
  equipIfDifferent/clearHands only for MAINHAND; presence hooks capture
  that same weapon view at native save/discard. Native temporary armor
  sessions also require review. Before adding worn-armor integration,
  obtain exact pinned native bytecode for equip, transformation,
  sheathing, save/rejoin, death/drop, replacement and managed discard;
  demonstrate exclusive per-slot custody, correct native durability and
  no duplicated item/drop or restoration of stale armor. Do not infer
  safe armor lifecycle from the current symbol inventory alone.
  These new armor variants remain warehouse-owned reserves, not worn
  combat equipment. Ammo consumption, full native armor lifecycle,
  Phase 6 content, profession-specific invention and broad native
  acceptance remain open. No main merge, release or active pack change.

## Forty-fifth slice: exact-checkpoint native validation and equipment lifecycle audit

- The accumulated checkpoint 44 production source is
  `dd8a8d78438c96461c559a70cdcad3eac1a41525`. Its checkpoint branch
  does not match the ordinary addon CI push filters; no full native
  acceptance can be inferred from the standalone arithmetic suites.
- Created the separate feature branch
  `feature/phase316-native-validation-20261202` from that exact commit.
  Added a bounded equipment lifecycle symbol inventory
  (`tools/audit_equipment_lifecycle.py`) using the existing locked-JAR
  integrity checks for both native dependencies. It explicitly inspects
  HunterEquipmentManager, HunterPresenceManager, SocietyHunterProfile
  and HunterEntity, and ranks other candidate classes by relevant
  equipment/ammunition references. The report contains method
  declarations, descriptors, ordered matching symbolic references and
  aggregate branch/exit counts, not raw disassembly, offsets, local
  variables or string literals. It is an inventory, not proof of
  complete behavior or a safe combat hook.
- The validation branch's audit workflow is scoped to that branch;
  normal bootstrap audit behavior on the original feature branch
  remains intact. Exact validation source commit:
  `9297dd1b0e9ac46923b816b148241f994b8b3675`.
  Its production addon source is unchanged from checkpoint 44.
  GitHub accepted the following push-triggered runs:
  - full addon, native GameTests and rendered/city validation:
    https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46987393212
  - pinned native equipment symbol inventory:
    https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46987393147
  Both runs were queued at the last inspection. Neither is a passing
  native test result. Only release branches can invoke the existing
  publication job; this isolated feature branch is not a release.
- Recompiled the available standalone Java 21 commerce, academy and
  expedition helpers and executed fifteen smoke suites successfully:
  academy qualifications, original and expanded armor, arrows,
  expedition progress, masterwork policy, multi-lot allocation, bows,
  ordinary crafting, crossbows, procurement, quality, sword recipe
  selection, repair and learned-design persistence. These are
  standalone tests, not Minecraft integration. The audit script
  passed Python syntax checking and an actual compiled Java 21
  synthetic equipment fixture for method association, call references,
  aggregate control counts and exclusion of bytecode/literals.
  Committed audit script blob `9c8d952f443a43ad01f7f559c2a651f6810074c5`
  matches that tested local script.
- Next: inspect the real job logs and fix compiler or native GameTest
  failures on an isolated validation source, without relaxing any
  gameplay acceptance assertions. Examine the actual pinned equipment
  and ranged call-site inventory for authoritative armor and projectile
  owners. Only after establishing the native lifecycle and validating
  capture/materialization/drop/temporary transformation and ammunition
  consumption should combat integration be enabled. No new gameplay
  behavior, main merge, PR #55 modification, publication or Test Studio
  activation in this slice.

## Forty-sixth slice: first real native failures and corrective implementation

- Exact checkpoint-44 production source was compiled in the isolated
  validation branch's CI commit `9297dd1b0e9ac46923b816b148241f994b8b3675`.
  The full build/unit-test step passed. The full-pack native GameTest
  run completed 475 tests with five required failures (470 passed).
  The city-enabled native run completed 509 tests with the identical
  five failures (504 passed). The actual city native XML report
  (artifact 15663934627) identifies:
  - crossbow and arrow fixture save decoding: hunter_cursor out of range;
  - starter procurement: final complete local stock did not book;
  - masterwork/signed sword sequence: exact output/payment assertion;
  - diamond armor design sequence: finished reserve piece not delivered.
  These results are from run 46987393212, jobs 143844766460 and
  143844766991. No city-generation assertion is relaxed.
- Fixed actual commerce defects exposed by these failures. A lot now
  retains its original creation day separately from optional
  `available_since`, set at real arrival, ownership transfer, auction
  return or workshop release. The existing seven-day resale delay is
  measured from available stock, not the original seller's listing.
  Legacy records keep their original age until a real transition
  establishes a new one; no new ownership or materials. The existing
  funded diamond upgrade protects its ordinary local iron reference
  from automatic resale even when new workshop bookings pause.
  NPC/guild payables now skip explicit player proceeds before consuming
  the bounded delivery-attempt budget; unavailable native recipients
  rotate behind other payments while retaining the exact escrow. Added
  an actual native payment fairness fixture. These changes address
  observed failure mechanisms; new native acceptance is required.
- Controlled actor fixtures now replace both the pending provider
  sample and its cursor consistently. The original gameplay assertions
  remain intact, with more specific compound assertion diagnostics.
- The rendered client started and reached the real native tablet,
  but failed the existing national-rankings observation deadline
  (job 143844766951), not because of the harmless missing narrator
  library. The civic registry previously processed a newly added
  native identity only on its next daily sweep. The bounded country
  reconciler now observes first-time actual native civic registration
  for a matching active citizen and healthy existing services. Existing
  registrations/licenses/concealment, quarantine, read-only ranking
  projection, daily council and review cycles are unchanged. Added
  a native first-observation/privacy regression.
- Executed standalone Java 21 stock-age smoke: 200,063 randomized and
  extreme-clock cases passed against an independent BigInteger oracle.
  Exact compiled CommerceRules blob
  `b1972d77f1ae6e58dc640555b45bb9f9f50c22dc` matches the committed
  production helper. The corrected full addon and native regressions
  still require a new CI run. Original equipment lifecycle audit
  run 46987393147 was still queued at last inspection; safe worn armor
  and shot-by-shot native ammunition remain blocked. No gameplay
  acceptance checks removed, no main/PR #55/release/pack update.

## Forty-seventh slice: fragmented whole-auction material procurement (3.16.4/6)

- Keep the isolated checkpoint-46 corrected native run
  (46990588402, source `d1d93ffb5a4aa29ec2e016921baf1324f086d24f`)
  and original equipment lifecycle audit (46987393147) unchanged.
  Both remained queued on the latest inspection in this session.
  Do not infer native acceptance from either run.
- Add a bounded whole-lot procurement optimizer. It covers a missing
  material quantity with the lowest total asking price among actual
  eligible listings, preferring fewer lots and deterministic lot-ID
  tie handling. A saturating 0/1 dynamic program limits its search to
  512 candidate offers and 12 required units per material. Each offer
  is used at most once; the quote contains real whole-lot identities
  and prices, not generated stock or a claim against future inventory.
  A complete quote for up to four material groups plus labor must fit
  one quarter of the current native wallet.
- Reuse the same lawful local market scan, native bid-price limit,
  native escrow, current residence and available provider checks in
  the existing sword, bow/crossbow and ordinary iron-armor supply
  paths. Sword procurement can now begin with several small primary
  material listings or continue from insufficient owned primary stock
  without already owning sticks. Ranged recipes cover each missing
  ingredient independently. Ordinary armor procurement covers the
  missing iron using actual smaller lots; no speculative enhanced or
  diamond purchase is introduced.
- Fund exactly one actual selected auction per successful procurement
  decision, not the entire quotation. Subsequent availability and
  prices are revalidated, and funded compatible supply or transit
  still defers an additional supply bid. These quotes do not guarantee
  eventual delivery, future available funds, or an additional
  per-native-day spending limit. Keep the previous native work,
  warehouse capacity, real material consumption and refund owners.
  No change to the save format or native combat state.
- Executed Java 21 smoke: 100,000 randomized exact-cover scenarios
  compared against exhaustive independent subset enumeration, and
  100,000 four-group funding cases passed, including maximum offer
  count, large prices, deterministic ordering and duplicate boundaries.
  The exact tested optimizer blob
  `f752dfd7f30eb02d3bb54ca7f29ac4471ec1c403` matches the committed
  source. Added JUnit coverage and a native fixture for actual one-ingot
  listings, incomplete quote refusal, one funded bid, actual unsold
  return/relisting, subsequent procurement, split-stock reservation,
  payment and exact sword delivery. Native integration compilation
  and the new fixture have not executed. The previous corrected
  validation branch does not contain this new implementation.
- Native armor materialization/temporary replacement/wear/drop and
  actual shot consumption remain blocked on the pinned equipment
  lifecycle audit and real native tests. Further Phase 3.16 roadmap
  implementation and final acceptance remain open; no main merge,
  PR #55 modification, release publication or active-pack change.

## Forty-eighth slice: full-pack native success and optional dependency correction

- Corrected-source run 46990588402, commit
  `d1d93ffb5a4aa29ec2e016921baf1324f086d24f`, job 143856191990:
  the full addon build/unit-test step succeeded, followed by **all
  477 full-pack native GameTests passing**. This verifies the five
  earlier workshop failures, the added payment fairness regression
  and first native civic observation regression on checkpoint 46
  production/test sources. The new checkpoint-47 fragmented-supply
  implementation is not in that run.
- The actual optional-Hunter-Society-absent test run passed 282 of 283
  GameTests. Its sole failure was
  `fullnativefoundingquotamustpreparebeforeanyregistration`.
  Downloaded artifact 15664819906 and inspected the original
  `gametest-without-society/gametest-results.xml`: the failure is
  `NoClassDefFoundError: com/nexshey/huntersociety/guild/NpcGuildRegistry`.
  The native founding coordinator test's class name does not match
  the existing native-only source exclusion. Extend that exclusion
  to this exact fixture only for `-PwithoutSociety=true`. The
  fixture's original acceptance assertions remain unchanged and
  it still runs in the full-pack test suite.
- Recompiled the available standalone Java 21 commerce, academy and
  expedition source helpers, and executed all seventeen local smoke
  suites successfully (including stock age and fragmented supply
  quotes). These are additional standalone results, not acceptance
  of the current native addon. The native dependency CDN remains
  unreachable from the local execution environment (DNS resolution).
- Preserve the outstanding rendered-client and city jobs on the
  original corrected-source run, and pinned native equipment audit
  run 46987393147. They remained queued on the latest inspection.
  A separate focused server validation branch is used for the
  latest checkpoint, without canceling those jobs or replacing
  the full mandatory integration/release workflow.
- Live armor equipment and native projectile consumption remain
  blocked until the actual pinned equipment lifecycle inventory
  and acceptance tests establish the ownership seams. No invented
  native hook, main merge, publication, or Test Studio activation.

## Forty-ninth slice: finite artisan labor and corrected rendered-client acceptance

- The corrected checkpoint-46 source validation at
  `d1d93ffb5a4aa29ec2e016921baf1324f086d24f`, run 46990588402,
  rendered-client job 143856192534, completed successfully. The actual
  job log reports 2,462 checks and 309 screenshots; the existing strict
  evidence verifier accepted the current source's 216 expanded abilities,
  countries, world settings, public ranks, native NPC combat and
  reconnect. The previously failing national rankings observation
  completed without relaxing its deadline or assertions. This result,
  together with 477/477 native full-pack tests on that source, does not
  certify the later supply or labor changes.
- All autonomous NPC repair, sword, ranged/arrow and armor work paths
  now require one unused professional day from the existing persisted
  LifeState owner. They already record an actual day after validated
  work. A smith with several reserved commissions can therefore progress
  at most one autonomous order per observed native society day. Do not
  consume a work day merely by quoting, reserving, encountering
  unavailable stock or inspecting an invalid order. Existing cancellation
  and refund handling occurs before the labor gate.
- Preserve the existing player commission progress and study behavior.
  An outstanding funded player workshop order for the same provider
  takes precedence over autonomous work; player work recorded earlier
  that day also blocks NPC work. The existing three-order booking
  capacity, native escrow, rotating order cursor and fee rules remain.
  Quoted labor days are required work, not guaranteed elapsed delivery
  time. Sustained player demand can delay NPC jobs. No separate artisan
  labor ledger, second professional reward owner or schema change.
- Added native GameTest coverage for two distinct actual purchased armor
  inputs and two funded autonomous jobs competing with a real funded
  player recipe order. It checks priority, exactly one NPC completion
  per subsequent day under replay, the saved professional-day clock,
  pending order persistence, conserved remainders and one labor payment
  per completed job. This new source and fixture have not yet undergone
  native Gradle compilation or execution. Policy text explains the
  finite autonomous work constraint.
- Checkpoint-48 server-only run 46994354183 and equipment lifecycle
  audit 46987393147 remain queued at this inspection. The city jobs on
  run 46990588402 are also queued. No claims of full phase completion,
  no new armor/projectile integration without the pinned audit, no
  main merge, PR #55 modification, release or active-pack activation.

## Fiftieth slice: exact raid admission and due-tick ownership guards (3.16.10)

- Recovered the complete checkpoint-49 source at
  `471b50c8cc6a03a50f7aa0c2262b42c84a8cdb44`. Preserve the separate
  checkpoint-48 server-only run 46994354183 and equipment inventory
  46987393147, both queued at this inspection. The corrected checkpoint-46
  run 46990588402 has a successful rendered client but its optional-Society
  job failed the already diagnosed native-only fixture exclusion; it is
  not a complete passing workflow.
- New guild abstract occupation tokens freeze the actual native due tick
  in addition to gate, guild, start, rank, red flag and roster. Schema-1
  or rescheduled occupations retain the original native requirement. No
  native schedule, reward, random outcome, gate clear or physical combat
  ownership is changed; do not upgrade legacy tokens retroactively.
- Extract invocation-local independent candidate evidence into a bounded
  identity tracker. Clear or observation before eligibility invalidates
  the gate for that pass. Candidate consumption cannot be replayed. A
  65th distinct candidate/invalidation or recursion fails closed for
  the whole pass rather than selecting an arbitrary subset. This can
  leave heavily populated passes on original native resolution and is
  intentionally conservative. Never create an occupation from the tracker.
- Executed Java 21 standalone: 1,000,000 randomized scope observations
  against an independent indexed identity oracle, plus exact identity,
  capacity and replay cases. Tested helper blob:
  `7bf7ba78208d4d75c2091f9f6fa3c2c70e430700`. Added equivalent JUnit
  regressions and extended existing native fixtures to test not-yet-due,
  rescheduled and legacy guild tokens and clear-before-admission handling.
  The native fixtures have not executed on this exact source.
- No native persistent multi-turn battle activation or new settlement path.
  Content/capability adapters, native progression and persistence,
  reinforcement/extraction, physical handoff and full acceptance remain
  required. No change to main, PR #55, release or active Test Studio pack.

## Fifty-first slice: persisted native gate encounter forecasts (3.16.10)

- New successfully admitted opt-in native guild and independent raids may
  create a bounded unscouted encounter forecast directly on the gate's
  existing persisted entity data. Initial capability units derive from
  the actual native threat requirement, occupied Hunter IDs, native
  power/role, discipline, reliability, fatigue and injury. The three
  generic objectives are provisional workload hypotheses, not claims
  about real dungeon rooms, enemies or individual power executions.
- The pinned inventory 46946445578 confirms both native loadedGates
  method descriptors, guild 400-tick and independent 100-tick runtime
  intervals, and the independent resolver's loadedGates invocation.
  Observe only the existing native loaded-gates lists, with at most
  three guild or five independent forecasts per enumeration. Advance
  at most one forecast turn per elapsed cadence; no offline catch-up,
  additional random draw, global chunk scan or chunk ticket. Native
  entity save data retains the exact occupation token and strict
  serialized forecast. Legacy occupations are not adopted on reload.
- Native observer entry/clear removes the forecast and its block marker.
  A changed occupation, invalid roster, loaded Hunter body, disabled
  policy, clock rollback or invalid schema blocks further progress.
  Malformed forecast bytes remain intact until native cleanup. The
  forecast never adjusts native required power, marks a gate cleared,
  changes native health/injury/fatigue/XP, or grants a reward. Native
  outcome and physical combat remain authoritative. Forecast objectives
  may finish before or disagree with the actual native raid result.
- Actual standalone Java 21 run: 10,000 randomized scenarios, 256,254
  participant normalization checks against a BigInteger oracle,
  176,808 replay/save/restore steps and 9,293 terminal trajectories.
  Exact compiled helper blob `76de62d5099f6ff133abbaf16cda796748d69c17`
  and existing ExpeditionProgress and AbstractRaidPressure blobs match
  the committed model inputs. Added JUnit and extended the actual guild
  admission fixture for persisted forecast creation, one controlled
  observation, replay, malformed preservation, and native observer cleanup.
  Native compilation, transformed loaded-list invocation, actual entity
  save/rejoin and positive independent forecast admission remain unverified.
- Checkpoint 50 CI 46996934547 was queued at latest inspection. Keep its
  job isolated. This is the persistent **forecast** integration, not
  authoritative multi-stage combat, individual ability execution, scouting,
  reinforcements, extraction, or physical state transfer. The new work
  remains on a separate checkpoint; no main merge or active pack change.

## Fifty-second slice: individual reviewed power techniques in persistent encounters (3.16.10)

- On a newly admitted native raid, snapshot at most one offensive and one
  protective technique per exact occupied Hunter from the existing power
  catalog, already-bound character record, effective earned mastery and
  actual current native cooldown/fatigue checks. Use the same cost-band,
  native global delay and ability cooldown helpers as loaded combat.
  Only reviewed pure projectile/formation, beam, chain, area attack or
  barrier compositions are included. Unknown, unassigned, pending,
  quarantined, injured, exhausted, non-NPC or unavailable power records
  receive no extra technique. Player-only Authorities, guard-energy,
  movement, healing, summons and conditional/mixed unsupported powers
  are excluded, rather than fabricating their successful execution.
- Freeze a deterministic single choice per kind from actual ability IDs,
  range, affordability and cooldown. During admitted forecast turns,
  an attack may use its offensive technique and cover may use protection.
  The provisional forecast grants 25% extra attack work plus reviewed
  reach or additional one-third guard on cover, with exact snapshotted
  local fatigue cost and persistent separate individual/global readiness.
  No technique use during withdrawal or incapacitation. The chosen ID is
  carried in the local decision. These are approximate, local predicted
  actions, not actual Minecraft cast events, native damage, injury,
  mana, mastery, kills or loot. The real native profile is never charged.
- Forecast schema 2 adds bounded loadouts and simulated deadlines;
  schema 1 without techniques is retained and written in its original
  format. At most 50 Hunters, two 80-character IDs per Hunter and a
  16 KiB total bound; legacy 8 KiB bound retained. Existing forecasts
  do not receive retroactive techniques. The maximal tested encoded
  two-technique roster uses 11,479 bytes. Frozen snapshots are not
  reevaluated as live power use; a native occupation change or physical
  observation still blocks/cleans the whole forecast as before.
- Actual Java 21 smoke: 10,000 randomized technique encounters,
  323,568 replay/reload steps, 8,344,120 individual decisions, 64,290
  predicted technique uses and 2,721,829 blocked opportunities checked
  against an independent ready/cost oracle. Rejected all 11,479
  truncated maximum-roster checkpoints and trailing/future/duplicate
  data. Reran all 10,000 previous generic scenarios, 256,254 member
  normalizations and 176,808 replay steps successfully. Tested core
  blob `45d9c81cb25391a1c2e2bc27943c1cfd7e0bd172` and technique
  blob `6e427db5eac200e41084de1b4fd1929e4d507bb6`.
  Added JUnit regressions and a native saved-profile fixture for actual
  Beginner Sans, cooldown, mastery, exhaustion and read-only ownership.
  Native catalog adapter, game launch and actual save/rejoin are still
  unverified at this source.
- Checkpoint 51 server run 46998115548 was queued at inspection.
  Actual enemy intelligence, authoritative battle resolution, healing,
  reconnaissance, reinforcement, extraction and native physical handoff
  remain open; no live offscreen cast or outcome replacement is claimed.
  No main merge, publication or Test Studio activation.

## Fifty-third slice: coordinated forecast healing and squad triage (3.16.10)

- The catalog's HEAL operator always includes the caster and defaults to
  radius zero. Only a pure, single-step zero-radius heal with a positive,
  reviewed amount is adapted; it contributes self-only predicted recovery,
  not a guessed distant-ally heal or cleansing effect. It still requires
  actual saved native family, earned mastery, readiness, injury and fatigue
  checks. Native Healer-class characters may instead contribute provisional
  ally-only support, based on their actual registered role, not a fabricated
  custom power assignment or assertion of a ready native Heal Beam. The
  initial local estimate uses the existing MEDIUM fatigue cost, 400-tick
  cooldown and eight condition units. Catalog self healing contributes twice
  its configured amount up to sixteen forecast condition units. This is
  provisional balance, not native health restoration.
- At most one recovery capability per Hunter, in addition to one attack and
  one protection. Self treatments reserve their own valid targets before
  sorted squad healers select the lowest positive condition (UUID breaks
  ties) among the actual occupied roster. Treat only condition 1..75, never
  revive, never over-heal or double-treat a recipient per turn. Each healer
  spends its single action and local fatigue/cooldowns; it cannot attack or
  supply simultaneous generic cover. Withdrawal and incapacitation do not
  heal. Incoming modeled pressure still applies on the same turn. No
  actual Minecraft heal, resource expenditure, injury change or loot occurs.
- Schema 3 preserves the recovery amount, target eligibility and simulated
  cooldowns. The older schema-1 and schema-2 shapes remain canonical and are
  not retroactively given healing. The new total bound is 24 KiB (maximum
  50 Hunters and three reviewed techniques each); previous byte caps remain.
- Actual standalone Java 21 execution on the exact three core source files:
  5,000 randomized triage scenarios, 97,529 observed steps, 2,471,571
  decisions, 76,421 modeled treatments (43,296 ally and 33,125 self),
  430,621 withdrawal decisions, 1,287,184 unavailable/no-target
  opportunities; independent triage oracle, condition conservation, native
  forecast cooldown replay, and all 16,479 truncations of the maximum
  tested three-technique roster passed. All previous 10,000 technique
  scenarios and 10,000 generic forecast scenarios passed unchanged.
  Tested blobs: ExpeditionProgress `d669f280830b7e0d9e0fac0d9174ebfcd3796930`,
  ForecastTechnique `098b99ddefb5def213b1db9bca24bca2ae5eebc0`,
  ForecastTriage `a3a9f75a4793762c95b8fbaa66731ede3e4d3929`.
  Added JUnit and native profile fixture coverage; native adapter compilation
  and gameplay execution remain unverified on this source.
- Verified actual checkpoint-48 server run 46994354183 passed 478/478 full-pack
  and 282/282 optional-Society-absent GameTests. Its collector still logged
  an unsupported annotation inventory in NativeSocietyCommerceGameTests.java,
  so do not infer complete evidence coverage or release readiness. Newer
  checkpoint 50–52 runs were queued at the beginning of this session.
- Enemy-specific scouting evidence, native heal/ability execution and
  authoritative outcome resolution, reinforcement/extraction and physical
  state transfer remain open. No main merge, publication or activation.

## Fifty-fourth slice: visible enemy tactical intelligence and strict raid evidence

- Loaded managed Hunter combat now observes the current actual visible
  hostile's armor and attack attributes, whether it implements the native
  ranged-attack interface, and whether its current Mob target is the Hunter.
  Missing or nonfinite attributes are unknown, not zero. No extra scan,
  chunk load, hidden enemy information, inferred resistance or armor bypass.
  Actual line of sight, native hostility, legal targets and tactical policy
  remain required. Existing admitted ability priorities receive a bounded
  additive protection/control preference for close focused heavy threats
  or a focused ranged-capable threat. Armored opponents can favor control
  as a tactical option, not a claim of vulnerability. Nearly defeated
  targets preserve the previous resource-conservation policy. No native
  cast, resource, timing, reward, damage, status or target authority changes.
- Executed Java 21 standalone: 200,504 observation and extreme-input
  cases; 13,973 contextual bonuses and 99,921 unaffordable action checks
  passed. Exact tested ObservedRaidThreat blob
  `09f2c8fbb577d26343766ca906e9c6fd2b22cc87` and TacticalActionPriority
  blob `90b82961a6d5c8c0ff8afb22c80121ff10255904`.
  Added corresponding JUnit and a real Husk/native Hunter GameTest for
  read-only observation, actual target changes and action preference.
  Native test and transformed runtime remain unverified.
- Corrected the evidence collector's documented annotation failure:
  permit the exact @SuppressWarnings("unchecked") annotation between
  @GameTest and its method, retain exact source counts, unique method
  names and fail-closed behavior for unsupported annotations. Include
  NativeSocietyEncounterGameTests and NativeSocietyCombatGameTests in
  the release-rechecked evidence domains. Five standalone Python parser
  tests passed; inspected all 13 current source domains before this
  slice (118 annotated methods, all matched uniquely). A new regression
  adds one native combat case. Full Python tests and real XML collector
  verification are required on the new source.
- At initial inspection checkpoint 50–53 server runs were queued.
  Preserve their evidence and do not interpret earlier gameplay results
  as acceptance of new source. Local pinned native JAR retrieval still
  fails DNS resolution. The existing native symbol inventory confirms
  gateRank, gateInfo and redGate, but not a reviewed gate-to-dungeon
  instance/enemy-pool binding or lawful interior scouting record.
  The new observation applies only to current loaded visible enemies;
  persistent, disclosed gate-specific scouting and offscreen enemy
  profiles remain open. No omniscient enemy lists or fabricated dungeon
  data, no outcome replacement, main merge, publication or activation.

### Pinned dungeon-content audit preparation

- Added `tools/audit_raid_content.py` to inventory the locked SLHS, SLR and
  SLR Dungeon Expansion gate/session/room/mob-pool linkage symbols. Use
  pinned hash checks, required known entry/compatibility symbols and a
  bounded candidate class scan. Report only declarations, descriptors and
  relevant symbolic references, no native instruction bodies or literals.
  The script passed syntax checks and a compiled Java 21 synthetic
  DungeonSession fixture for method association, required-class absence,
  selection and exclusion of bytecode/literals. The real pinned dependency
  inventory must still execute in CI before any new dungeon-content adapter
  is designed. This is not a claim that offscreen enemies were identified.

## Fifty-fifth slice: uncertainty-aware autonomous raid preparation

- Until actual gate-to-dungeon content and legitimate scouting evidence are
  verified, assess each real squad against the existing baseline plus four
  explicit hypothetical close-pressure, ranged-pressure, swarm and armored
  scenarios. Use the worst risk across those assumptions. They are not
  actual enemy discoveries or a guaranteed worst case of all dungeons.
- The existing opt-in pre-commit guild preparation now selects the best
  squad's conservative scenario risk; the native independent party may
  decline a critically vulnerable party. Never combine separate squads,
  increase a native proposed threat, alter an active deployment, override
  permission or add a native reward. The existing native floor/fallback
  at threat 1 remains. Emergency-response selection is unchanged.
- Executed actual Java 21 smoke on the exact source: 10,000 randomized
  squads, 252,742 member inputs, 321,215 scenario observations against an
  independent integer-axis oracle, 10,000 proposed-threat selections,
  6,004 stricter risk observations and 3,203 formerly acceptable parties
  deferred across the synthetic/random and exhaustive solo cases.
  Verified deterministic enumeration, fatigue monotonicity, duplicate
  rejection, empty-roster denial and viable strong solo. The synthetic
  counts are not measured native raid frequency or balance.
  Tested RaidContingency blob `a1ed71ad67d8a7a6e2e044971f33dd8c014e505b`,
  TacticalRaidReadiness blob `ecba7f32431204efad728cba79a2f9af0086bc78`,
  and unchanged TacticalRaidAssessment blob
  `6197a4345a7d52b8311aa49ed58993043d4e5cf2`.
  Added JUnit and extended the real native preparation regression, which
  still requires execution in Minecraft.
- Checkpoint 54 raid-content audit and earlier 50–53 native runs were
  queued at initial inspection. Actual enemy intelligence, scouting,
  outcome resolution and extraction remain open. The five-context
  calculation is bounded but native long-run workload and balance are
  unverified. No main merge, publication or Test Studio activation.

### Exterior gate reconnaissance and guild planning

- Add `/huntergates raidplan nearby` for the current native guild master.
  Require the actual deployable, alive gate in the loaded Overworld, within
  16 blocks and loaded-terrain line of sight, and current native/civic party
  permission. Read the existing native gate-rank API; no interior or red-gate
  surprise disclosure. Review at most 50 actual saved squads/50 roster
  members, refuse malformed identities, never sum different squads, and
  prefer an entirely available squad when reporting. Disclose aggregate
  readiness, baseline and four explicitly hypothetical risk bands only.
  The numeric roster adviser also labels the same contingency assumptions.
- Neither command starts a raid, purchases entry, makes a new permit,
  changes a native schedule or reads a hidden dungeon spawn list. The
  permission query can perform existing native/civic bookkeeping as before.
  Added an actual native gate-rights fixture for observed rank, saved
  roster, foreign-owner denial, proximity, ownership/profile conservation
  and absence of entry. It has not executed on this source.
- This is exterior reconnaissance, not autonomous interior exploration,
  persisted scouting discoveries or actual enemy-specific offscreen combat.
  The queued pinned content audit is still required for those.

## Fifty-sixth slice: automatic withdrawal and casualty-aware forecast extraction (3.16.10e)

- For newly admitted native gate forecasts only, choose withdrawal on a
  modeled incapacitation, critical condition in at least half the roster
  (condition below 25), severe fatigue in at least half (85 or higher),
  or only enough remaining possible observations for the planned exit.
  These are provisional local policy thresholds, not measured native
  casualty or exit facts. Existing legacy forecast envelopes keep their
  prior policy. Do not change the native due tick or force real retreat.
- During a modeled withdrawal, each existing positive-condition carrier
  (condition at least 25, fatigue at most 85) can attempt to transport one
  exact incapacitated member. Prefer healthier, less fatigued, higher
  guard carriers with stable identity ties. Transport uses the same
  withdrawal action plus three local fatigue units, and does not heal,
  revive or give the casualty another action. Newly incapacitated members
  or failed transport stall the entire shared exit step. The forecast
  can reach its deadline without completing evacuation; it never claims
  a successful full extraction while a member is unaccounted for.
- Persist the first withdrawal reason and latest modeled rescue-needed
  flag in native gate forecast envelope schema 2, using the existing
  encounter byte codec unchanged. Reject inconsistent or unsupported
  metadata while retaining original data until occupation cleanup.
  Observer entry, actual native gate clear, exact roster and ownership
  checks remain in force. No actual injuries, physical body movement,
  rescue dispatch, participant additions, inventory, money, rewards
  or native outcome changes are authorized by these estimates.
- Actual standalone Java 21 execution against the exact checkpoint-53
  core sources: 8,000 randomized scenarios, 5,056,969 assertions,
  55,776 observed turns, 38,589 withdrawal turns, 57,391 modeled
  transport attempts, 14,581 stalled withdrawal turns and 4,850 completed
  modeled withdrawals. Verified conservation, unique transport identities,
  deterministic ordering, replay/reload, expiry, strong solo and
  saturated-clock behavior. Tested ForecastWithdrawal blob
  `e03f2331a63ec7870216a5afa07f4764bde796de`. Added JUnit regressions and
  extended the real native gate fixture with controlled model inputs;
  native compilation, entity save/rejoin and gameplay remain unverified.
- At initial inspection checkpoint 50 server validation was running;
  checkpoint 51–55 jobs including the dungeon inventory were queued.
  Actual authoritative withdrawal, casualty recovery, reinforcement,
  interior scouting and physical/offscreen settlement remain open.
  No main merge, published artifact or Test Studio activation.

## Fifty-seventh slice: tactical reinforcement of existing native gate-break response

- Use the existing SS+ native gate-break coalition reinforcement path,
  only inside the exact active native response context. The original
  incident, law/crossing checks, native anchor transaction, combat, native
  threshold, 24-person coalition limit, 256-candidate scan, 48 attempts
  and response settlement remain the owners. No new rescue registry,
  interior teleport, extra rewards or additional reinforcements beyond
  the original native power requirement.
- With autonomous tactics enabled, rank the existing lawful eligible
  candidates by the weakest estimated offense/endurance/reach coverage
  of the actual current responding roster, using the conservative
  hypothetical scenario demand axes; break ties by aggregate coverage,
  fatigue, then stable UUID. Recalculate only after a successful existing
  anchor assignment. Unknown, invalid, injured, exhausted, resting,
  player-managed or already committed candidates cannot be proposed by
  this optional coalition extension; recheck native identity and
  availability before anchoring. Missing/untrusted snapshots decline
  optional additional recruits, not the original native response.
  Default-off retains previous strongest-power candidate ordering.
- Actual Java 21 execution using exact existing TacticalRaidAssessment
  and new ReinforcementPriority: 10,000 randomized scenarios, 1,281,602
  initial candidate inputs, 455,217 unusable inputs, 37,377 decision
  rounds, 222,551 assertions and 22,020 different choices from the
  strongest-power candidate. These are synthetic coverage tests, not
  native measured results or actual dispatched squads. Verified
  ReinforcementPriority blob `f9d41f6875c19f16d43a53dc5257d99757c09b8f`.
  Added JUnit and real registered-profile fixture for ranking, disabled
  policy, duplicate roster guard and resource conservation. Native
  bridge compilation, transformed gate-break dispatch and gameplay
  remain unverified on this source.
- Checkpoint 50 actual XML showed both abstract occupation tests passed,
  406/406 unit tests passed, 478/479 native tests passed with
  family_npc_spirit_arsenal failing "No functional gameplay outcome for
  spirit_arsenal"; absent run not executed. Checkpoint 51 exact CI
  46998115548 passed 479/479 native and 282/282 optional absent. The
  prior Spirit Arsenal failure did not recur, but no confirmed bug fix
  or deterministic repro is established. Its old collector failure is
  retained; the correction in slice 54 still needs native XML acceptance.
- This advances actual existing exterior incident reinforcement, not
  physical extraction or interior rescue. No new link is invented
  between a provisional forecast's rescue-needed flag and an actual
  native incident. Pending native dungeon linkage, reserve deployment,
  authoritative withdrawal/extraction, handoff and final integration.
  No main merge, publication or Test Studio activation.

### Native response acceptance extension

- Retain the existing SS+ actual native response/closed-border/identity/
  native settlement/reload regression with tactics explicitly off and
  run the same native fixture with tactics explicitly enabled as a new
  required GameTest. Add the existing native gate-break response suite
  to exact release evidence collection. Source inventory recognizes all
  6 annotated methods in that class including the new case; this is
  not a passed native test. Native integration acceptance remains queued.

## Fifty-eighth slice: persisted physical authority watermark and stale occupation revocation

- Native Hunter records now retain a monotonic physical-observation watermark.
  Existing native save/discard hooks and optional native Hunter entity join/leave
  events observe only the exact registered non-player Hunter when raiding or
  in a native independent world activity. The server thread owns updates.
  A same-tick observation consumes the previous watermark; a profile replacement
  retains the strongest existing evidence. Unrecognized saved tags are preserved
  and deny optional abstract authority; saturation also denies it. No new
  health, fatigue, power, loot, death, outcome or native movement authority.
- Fresh guild and independent occupation tokens freeze each member's epoch
  and native presence pointer/last-seen tick. Any loaded native body or
  changed physical evidence revokes the token; a stale/malformed occupation
  or disabled policy cannot resume simply by returning to the earlier state
  after a validation observation. Keep blocked forecast bytes until native
  cleanup. Preexisting schema-2 guild / schema-1 independent tokens remain
  native-only. Actual native observer entry still discards the forecast.
- Scope guild admission to the genuine fresh native tryStartNpcRaid
  invocation, using the same bounded identity evidence used by independent
  raids. No adoption of an already live occupation, recursive invocation,
  or gate invalidated within admission. Never cancel or replace the native
  start. Continue checking tokens even when the forecast is absent or blocked.
- Executed actual standalone Java 21 watermark smoke (exact helper blob
  `8d3449bf2979b67fe25fbcd6c5f35c0a9bc0e9ee`): 10,000 sequences,
  1,000,000 operations, 1,998,481 checks, 166,842 observations,
  333,359 replacements and 1,658 invalid-evidence inputs passed.
  Added JUnit and extended native admission fixture with actual Hunter
  creation, native savePhysicalState invocation, discard, profile save/load,
  stale replacement, malformed evidence and no-replay checks. These new
  native fixtures have not executed yet. The standalone test is not proof
  of native event ordering or physical save/rejoin.
- Checkpoint 52–57 native jobs and dungeon-content audit were still queued
  at inspection. A single-authority transfer of actual interior progress,
  real rescue/evacuation, native outcome integration and final balance
  acceptance remain open. This change prevents conflicting optional
  authority; it does not transfer predicted injuries or simulate physical
  combat. No main merge, publication or Test Studio activation.

## Fifty-ninth slice: native Hunter settlement/forecast comparison receipts

- At the existing native guild resolveNpcRaid recordRaidProfiles call and
  independent resolveLiveRaids finishRaid call (descriptors checked against
  pinned inventory 46946445578), capture only the last already-observed
  forecast from a still-owned, due, unobserved occupation. Require exact
  native gate, current token, frozen roster, physical evidence, rank, due
  tick, forecast codec and withdrawal metadata. No advancement at settlement,
  invented final turn, new success roll, injury, resource deduction or reward.
- Require the actual native settlement participant collection to match the
  forecast's complete unique roster. Snapshot each existing registered
  profile's raid/win/loss counters; call the original transaction exactly
  once, unchanged, then compare only if every native counter changes by
  exactly one consistent committed outcome and the existing native debrief
  ledger contains the corresponding latest receipt. The capture is single
  use, bound to the same service instance and native cycle. A partial,
  replayed, untrusted or missing native commit cannot annotate any member.
- Extend the existing 64-byte-per-Hunter debrief format, version 2 uses
  previously reserved bytes for the last forecast phase, observed turn count,
  modeled condition and modeled fatigue. Version 1 stays byte-for-byte
  canonical without comparisons; total cap stays 1,048,588 bytes at 16,384
  Hunters. New actual outcomes replace old comparisons; previous native
  recovery and outcome logic is unchanged. The current-guild private
  debrief view displays explicitly modeled phase and turns, not private
  raw condition/fatigue or a certified actual clear.
- Executed Java 21 against exact committed helper blob
  `2c37146fb9e7886aef7486a7d32b0a39b8edf7c4` and prior ExpeditionProgress,
  ForecastTechnique, ForecastTriage blobs: 10,000 randomized settlement
  scenarios, 256,247 Hunter rows, 1,261,376 assertions, 20,000 codec
  round trips, 30,000 malformed checkpoint rejections and full 16,384
  row capacity. Verified legacy bytes with an independent old-format
  encoder, atomic invalid batches, native rest invariance, replay refusal
  and replacement by a later actual outcome. Added JUnit and a controlled
  real native guild resolver GameTest with actual native admission,
  observed forecast, due argument, exact counter commit and matching
  comparison. Native compilation, positive independent settlement,
  actual live-world observation and full gameplay remain unverified.
- Actual checkpoint 52 run 46999489018 passed 480/480 full-pack and
  282/282 absent-Society tests; checkpoint 53 run 47001066218 passed
  481/481 and 282/282. Both still report the older commerce annotation
  collector issue; its correction in slice 54 and pinned dungeon content
  audit remain queued. Do not interpret these earlier runs as proof of
  later features.
- This compares actual Hunter counter outcomes; it does not certify
  completed guild treasury/mining settlement, nor replace native success
  or casualty decisions with a generic forecast. Actual reviewed
  dungeon-content simulation and authoritative physical handoff/rescue
  remain open. No main merge, publication or activation.

## Sixtieth slice: bound native dungeon definition forecasts

- Recovered the original user-uploaded SLHS-1.0.11.jar from the Library and
  verified its SHA-256 against the locked dependency
  `f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd`.
  Inspected the actual Java class descriptors and control flow locally.
  The public DungeonExpansionCompatibility.gateInfo(Entity) resolves the
  native DatapackDungeonGateHandler binding in the slrdungeons namespace
  through ContentIndex.dungeon(String) and exposes GateInfo's dungeonId,
  rank, redGate, minLevel, maxLevel, creatureTypes (creatureIds list size)
  and bossTranslationKey. Its failure path returns zero content fields;
  native buildSnapshot also exposes these definition fields. This is not
  a generated layout, list of living mobs, or proof of interior scouting.
- Read those existing public fields directly from the actual gate, with
  rank consistency and server-thread ownership. Freeze exact metadata in
  new guild schema-4 and independent schema-3 occupation tokens. An ordinary
  unscouted gate retains its generic model; an incomplete expansion binding
  retains its identity but no assumed content workload. Changed rank,
  binding, red flag or reviewed metadata invalidates old optional authority.
  Older tokens without the content identity remain native-only.
- Reviewed definitions now vary the local three-stage forecast workload:
  approach up to +20% for creature-pool variety, attrition up to +20% for
  level spread, and objective +10% if the definition lists a boss. The
  definition's red flag informs modeled pressure, including independent
  forecasts; it does not replace the native resolver's independent
  red-gate handling. These are provisional conservative planning factors,
  not actual enemy counts, armor, attacks, boss phases or room layouts.
  Exact metadata equality is required in addition to the deterministic
  model seed. No change to the native encounter success comparison,
  admission, injury, XP, loot, gate clear, or physical handoff.
- Executed Java 21 against exact committed RaidDungeonProfile
  `e2a2c50e701f1e258f2a0958abca91a08d2b7169` and RaidEncounterForecast
  `7b7a242f00a62d6a1e03ee9706a8e9e00ccc0604`, together with existing
  ExpeditionProgress, ForecastTechnique, ForecastTriage and
  AbstractRaidPressure: 10,000 generated definitions, 92,898 observation/
  replay rounds, 561,600 assertions passed, plus the prior 10,000 generic
  scenarios (256,254 normalized participants, 176,808 replay/restore
  steps, 9,293 terminal trajectories). The metadata inputs are synthetic;
  they do not measure actual SLR Dungeon Expansion combat.
- Added native ordinary portal and typed GateInfo DTO regression, updated
  actual native admission token assertion. Native compilation and
  expansion-bound gate gameplay remain unverified. Only SLHS was found
  in the user's available JAR library; the pinned SLR and SLR Dungeon
  Expansion JARs still require the queued full dependency audit to inspect
  actual creature definitions, room/instance ownership and generated
  encounters. No main merge, publication or Test Studio activation.

## Sixty-first slice: observed raid enemy reconnaissance and native elevated-threat tactics

- Inspected the hash-matched native SLHS-1.0.11 GateEntryManager control flow
  locally. The native tick confirms entry, checks return/transition state,
  ensures helpers, then calls tickRaidSquad. Its existing helper rows carry
  actual entity and profile UUIDs, with hs_raid_helper and hs_party_owner
  on the helper. Hook only the new normally returned confirmation and
  the existing squad tick; do not add a new combat loop or dungeon scan.
- Persist a private bounded first-sighting ledger on the native player
  session, bound to exact player UUID, gate UUID, native start/entry
  ticks and current dimension. Require confirmed entry and a valid
  interior-distance check for Overworld sessions; no report near the
  origin. No adoption of preexisting sessions, and no overwrite of
  malformed evidence during a session. Native finish releases it.
  Sample at most eight actual helper rows each 20 ticks, with exact
  owner/profile/native entity identity, current actual hostile target,
  bounded distance, concealment and loaded line of sight. Store at most
  32 distinct hostile bodies with observed type, first-seen tick,
  max-health, armor/attack attribute and ranged capability. No inferred
  death or hidden content disclosure. /huntergates raidintel shows only
  the issuing player's current report and at most twelve sightings.
- Actual pinned DungeonExpansionCompatibility.mobThreatMultiplier uses
  the native expansion mob rank and tier (normal, elite, mini-boss, boss)
  and falls back to neutral on unsupported content. Use only this public
  composite rating (100–189%), not an inference of a specific boss tier,
  damage multiplier or special phase. An elevated focused threat adds
  a bounded 0–17 protection preference on the existing opted-in custom
  tactical path; ordinary targets, wounded-target conservation and
  native cost/cooldown/target checks retain their previous behavior.
- Executed Java 21 locally against exact RaidReconLedger
  `352d33e07d6faa8b0a3d2c4cf563bdb91268a5b5` and ObservedRaidThreat
  `8e7123b9c44c39fdc929c996ca6992a221631a95`:
  5,000 sessions, 160,000 distinct modeled first sightings, 5,000 capacity
  cases, 40,000 save/reload rounds, 80,000 malformed checkpoint rejections
  and 100,000 tactical action samples; 2,620,004 assertions passed,
  including 5,282 nonzero elevated-threat bonuses. These are standalone
  model tests, not actual native raids. Added JUnit, native controlled
  confirmation/helper-spawn/tick fixture and gate-rights/recon evidence
  domain (14 source methods). Native execution still required.
- At initial check, checkpoints 54–60 and full pinned dungeon inventory
  were queued. The other two pinned dependency JARs are not locally
  available. This is session-private physical reconnaissance from actual
  helper targets, not autonomous unobserved interior exploration, a
  shared content descriptor, a boss-phase simulator, or actual rescue.
  No main merge, release or Test Studio activation.

## Sixty-second slice: native group assault targeting

- Rechecked the exact SHA-256-pinned SLHS-1.0.11 class control flow locally.
  GateEntryManager.tickRaidSquad sorts living native helpers by hs_raid_slot;
  for at least four helpers, it reserves two close-range bodyguards and
  uses findRaidTarget(...,28.0) for the remaining shared assault target.
  The 15.0 bodyguard query and native movement/attack calls remain untouched.
  Wrap only the existing native getEntitiesOfClass query in findRaidTarget;
  use its returned already-eligible list, never a new scan or spawn.
- Opt-in tactics, valid current confirmed reconnaissance session, exact
  registered helper/profile/party-owner/slot identities and 4–8 fully loaded
  live helpers are required. With at most 16 original native candidates,
  compare actual current hostile targeting of the party, urgency for
  vulnerable members at 35% health or below, current assault focus,
  observed finishing health band (20% or below), and the reviewed composite
  native threat rating. Urgency dominates focus; require a material score
  improvement over the original nearest target. Preserve original list
  ordering and nearest-target ties if not changing the choice. Unknown,
  concealed, foreign, invalid, oversized or incomplete evidence defers to
  the existing native behavior. Require both chosen and nearest enemies
  to be valid visible hostiles of every assault Hunter (at most twelve
  loaded-LOS checks). No changes to bodyguard duties, target eligibility,
  attack effects, fatigue, cooldowns, movement or settlement.
- Actual Java 21 standalone execution of exact RaidAssaultPriority blob
  `ad19a81d36f6111bc4ffa0121b1f619dabd00865`: 20,000 randomized
  native-shaped candidate groups, 88,364 assertions, 6,156 alternative
  preferences, 5,252 alternatives threatening vulnerable members and
  9,892 unreviewed-baseline fallbacks. Tested independent ordering,
  permutation, duplicate rejection and limits. JUnit and an actual
  native admission/helper/target-query fixture are committed; the
  gate-rights/recon evidence parser recognizes 15 source methods.
  This is not evidence of a finished native gameplay test.
- Exact boss phase mechanics, autonomous interior combat, physical rescue,
  and authoritative offscreen encounter results still require content
  and gameplay verification. A health band is not a scripted boss phase.
  At initial inspection checkpoint 54–61 native runs remained queued.
  No main merge, publication or Test Studio activation.

## Sixty-third slice: actual CI correction and bounded native boss activity

- Checkpoint 56 run 47003860201 reached the native build but failed
  compileTestJava: TacticalDecisionRulesTest declared risk twice in the
  same method. Corrected the inner variable name without removing or
  relaxing assertions. Compiled the exact corrected test and committed
  pure dependencies with Java 21; all three existing test methods
  executed under a local minimal assertion adapter, 803,524 assertions
  passed. This is standalone execution, not Gradle/JUnit/Minecraft CI.
  Tested corrected test blob `9289fb9c258aa293abffb5eeb91994e038cf47ac`.
- The same run completed the full pinned raid-content inventory despite
  the failed test build. Retrieved artifact 15675557872 and inspected
  raid-content-audit.txt (SHA-256
  `acddff847a0961f9825bef8852170d58f72197c4e51e7922fdce92e354e96115`).
  Locked SLHS 1.0.11, SLR 1.3.3 and SLR Dungeon Expansion 0.34.1-beta
  hashes were present. Native BossArrival.fighting references
  DungeonBossEntity.phase(), state(), PHASE_TRANSITION,
  abilityController() and AbilityController.isBusy(). SLR exposes
  ProceduralGateRunSavedData.run(String), an authoritative roster and
  native return/exit decisions; expansion RedGateRuntime references
  SoloCraftCompat.getDungeonInstanceId(Entity). These are symbol evidence,
  not yet proof of the complete instance membership or evacuation contract.
- Introduced a cached optional public-accessor observer for the exact
  native boss class hierarchy and reviewed method descriptors. No hard
  dependency on the optional expansion or private reflection. Missing,
  invalid or throwing accessors remain unknown. On the existing visible
  current hostile path, focused close/ranged bosses in a native phase
  transition add 20 defensive priority; a busy ability adds 10 otherwise.
  These are provisional preference weights, not inferred damage windows,
  invulnerability, forced attacks, phase transitions or new animations.
  Native targeting, cost, cooldown, health and settlement owners remain
  unchanged. Ordinary targets and unaffordable actions remain unchanged.
- Java 21 standalone synthetic public-accessor and tactical tests passed
  200,406 checks (400 phase/state/busy combinations, six fallback cases
  and 100,000 randomized situations compared against the previous score
  and unknown fallback), with 4,138 defensive priority increases.
  Tested ObservedBossActivity `75bfd76e9e67a6a29a7f2bd0b868cc9379a8a3a1`,
  NativeBossObservation `ff1911b5da30ae9e47afe759b3a81b8cf84898a9`,
  ObservedRaidThreat `2ddefb42c307d29a093a77cb876855393957ef1c`.
  Added JUnit and extended real Husk fallback regression. Native boss
  accessor availability and actual transformed gameplay still need CI;
  the synthetic fixture is not the expansion JAR.
- Require focused native boss and procedural-run view classes in the
  next pinned audit, retaining bounded symbolic reports and hash checks.
  The audit has not yet executed with the new required classes.
  No main merge, publication, or Test Studio activation.

## Sixty-fourth slice: verified generated instance boundaries

- Checkpoint 54 native CI 47002191591 completed 482/482 full-pack and
  282/282 optional-absent GameTests, with all 119 required society
  evidence methods recognized and passed. Checkpoint 57 had the same
  duplicate local variable compileTestJava error as checkpoint 56;
  the correction is in slice 63. The new exact source remains untested
  in full native CI.
- Read the hash-matched actual SLHS entryProgress descriptor and control
  flow. It verifies slr_datapack_gate_instance, native generated instance,
  slr_dungeon_instance player binding, destination dimension and proximity
  to the recorded playerStart. The completed pinned SLR/expansion
  inventory confirms DungeonInstanceSavedData.get/getInstance and the
  existing instance id, createdGameTime, dimension, playerStart,
  participants, occupiedVolumes and Bounds.min/max accessors. They are
  read-only evidence here, not a new dungeon generator or exit owner.
- At fresh native confirmed entry, freeze a session-specific exact
  generated-instance proof. Revalidate current native instance identity,
  creation tick, arrival point, dimension, existing authorized participant
  roster and occupied room volumes. Require exact explicit native instance
  marker for observed hostile bodies; existing exact owned helper rows
  may lack the marker but must be inside actual occupied volumes, with
  no conflicting marker. Bound native participants to 64 and volumes
  to 256. Invalid, missing or unavailable data denies optional
  reconnaissance and tactical redirection, not native entry or combat.
  No scanning of dungeon room contents or hidden spawn tables.
- Ordinary non-datapack gate sessions retain the previous bounded
  proximity/session behavior, with no generated-instance claim. Other
  unreviewed datapack bindings stay native-only. Older active reports
  with no new proof cannot be adopted; a fresh real native confirmation
  creates the proof. Native session completion removes it. The private
  raidintel report may show the verified arrival marker, not a certified
  return route or an unlocked exit.
- Executed actual standalone Java 21 model smoke: 10,000 generated
  instance/room layouts, 200,000 point observations, 8,299 accepted and
  191,701 outside-volume refusals, 1,110,000 checks passed (foreign
  participants, reused IDs, dimensions, duplicate/oversized rosters,
  missing/foreign markers). Exact tested RaidInstanceScope blob
  `286ba6fc60b22c7581eac1783e4846b9bae3a5b2`. Added JUnit regressions.
  Extended the existing real native ordinary portal regression with
  missing proof, conflicting instance marker, wrong gate identity and
  cleanup assertions. These are controlled native boundary probes, not
  an actual expansion-generated interior. Native instance proof and
  transformed gameplay are not verified yet; the explicit hostile
  marker may conservatively exclude some real mobs.
- Focus the next pinned symbol audit on EntryProgress and native Instance
  / Bounds as well as the procedural-run and boss APIs. No automatic
  exploration path, real rescue dispatch, return-portal selection,
  settlement or teleport mutation is added here. Actual lawful exit
  linkage and authoritative autonomous interior progression remain open.
  No main merge, publication or Test Studio activation.

## Sixty-fifth slice: actual observed return waypoints

- At inspection checkpoint 55 and 58–64 native validations remained
  queued. The previous duplicate-local compile correction is present
  in the inherited checkpoint-63 source; no new native acceptance is
  inferred from the successful checkpoint-54 run.
- The pinned native GateEntryManager.tick control flow calls tickRaidSquad
  after the existing entry/transition checks and helper maintenance.
  Capture a bounded chronological, loop-erased trail of the actual
  player's sampled block positions at fresh verified generated-instance
  entry and each five ticks at that existing observation boundary.
  No synthetic interior rooms, hidden layout or generated route.
  Only adjacent samples with a gap of at most five ticks extend a
  connected trail. A skipped or distant sample breaks continuity;
  reconnect only when the participant actually returns to a previously
  observed exact block. Retain up to 256 distinct points; no interpolation.
- Persist a strict bounded binary trail in the player's existing session
  data alongside a copy of the exact native-instance proof. Revalidate
  the existing session/participant/volume binding before sampling and
  every report; all reported trail positions must still belong to
  native occupied volumes. Reject missing, changed, stale or malformed
  evidence without overwriting it. Native session cleanup removes it.
  Ordinary or unreviewed portals do not gain this generated trail.
  /huntergates raidroute exposes up to six previous observed waypoints
  toward the confirmed entry observation. It never moves a Hunter,
  promises a traversable current path, or asserts an accessible exit.
- Actual local Java 21 smoke against the exact RaidTraversalTrail blob
  `5217266a226a570d6e1b9ec6895b0c36665c3ebe` and prior verified
  RaidInstanceScope: 3,000 randomized sequences, 300,000 observations,
  2,451,419 assertions, 58,866 extensions, 35,251 reconnections and
  132,324 discontinuity refusals. Codec round-trip/canonical bytes,
  malformed truncation/version, saturation, replay, loop erasure
  and extreme coordinates checked. Added JUnit and ordinary native
  confirmation negative regression; native execution not verified.
- The completed pinned audit documents native ProceduralGateRunSavedData
  recordReturnAnchor, chooseReturnPortal, chooseCartenon and returnRequests.
  Their existence does not certify an exit's current availability or
  linkage to the present native instance. Require ExitDecision and
  ReturnRequest declarations in the next focused inventory. No call to
  those mutating APIs is introduced. Fully autonomous NPC exploration,
  physical rescue, evacuation, verified exit routing and outcome
  replacement remain unfinished. No merge, release or activation.

## Sixty-sixth slice: native assault regrouping before another pursuit

- At initial inspection checkpoints 55 and 58–64 remained queued.
  Do not infer new gameplay acceptance. The duplicate-variable test
  compilation correction remains inherited from checkpoint 63.
- Rechecked the actual hash-pinned SLHS GateEntryManager bytecode:
  findRaidTarget consumes the native eligible query and returns null
  if it has no selected target. In tickRaidSquad, the 28-block shared
  assault selection's null/dead target branch clears assault targets
  and invokes existing native owner-follow navigation beyond seven
  blocks. The independent 15-block bodyguard query and its own movement
  are retained. No new movement executor, teleport, path or exit owner.
- Within the existing opted-in reviewed native assault candidate path,
  defer a fresh pursuit when any assault Hunter has at most 20% actual
  health or at least half have at most 35% health or at least 85 native
  fatigue. Require two to six reviewed assault members and at most four
  original eligible hostile bodies. Refuse deferral for a live current
  assault engagement, an unreviewed target, a target within eight blocks
  of the player or a helper, party focus, a ranged-capable or elevated
  native threat, or any missing loaded visibility/hostility proof.
  Verify every candidate against each assault Hunter only after the
  other checks pass (at most 24 loaded visibility checks). An empty
  optional candidate list then uses the original native regroup branch;
  an already empty native list is unchanged. Real threats, bodyguard
  behavior, native recovery and settlement remain authoritative.
- Executed Java 21 locally on exact RaidRegroupPolicy blob
  `3acc71140740ae777a415a3302dfd36fbfc4955c`: 10,000 randomized groups,
  50,005 assertions, 506 positive deferrals; checked independent
  eligibility oracle, permutation, duplicate/engagement/immediate
  threat refusals and limits. Added JUnit and extended the actual native
  target-query fixture with wounded, immediate-threat, engaged, recovered,
  disabled-policy and untouched-bodyguard probes. These are controlled
  native query boundaries awaiting CI, not physical route acceptance.
- The existing procedural run audit documents return portal versus
  Cartenon decisions and return requests, but does not establish the
  exact generated-instance-to-run linkage or present exit usability.
  No inferred safe exit, automatic player teleport, rescue dispatch,
  casualty movement, new settlement or autonomous interior generation
  is introduced. Full native compilation/gameplay remains blocked on
  the validation queue. No main merge, publication or Test Studio activation.

## Sixty-seventh slice: living native helper handoff at actual transition/cleanup

- Latest check found the seven earlier validation jobs still queued.
  No additional full-pack job launched. Pinned native SLHS bytecode
  confirms updateTransitionTracking calls cleanupRaidHelpers and removes
  the native physical roster, while spawnRaidHelpers later creates the
  replacement bodies from the same assigned native roster. Native
  cleanupRaidHelpers directly discards the physical entities, rather
  than using the HunterPresenceManager save/discard hook. Its native
  HunterCombatAIManager.captureRuntime copies only actual body fatigue.
- Intercept those exact existing calls. Before transition, final or
  interrupted cleanup and transient reset, require the confirmed native
  session, matching assigned profile/body IDs, loaded living native
  helper and party owner, exact registered raiding profile, no conflicting
  loaded presence or player identity. Capture typed initialized native
  fatigue using native captureRuntime and reuse the existing power and
  owned-equipment persistence hooks. Do not write a dungeon location to
  the native profile or invent medical status. After a normally returned
  transition cleanup, remember living health only for an actually
  removed source body. A later real native spawn of the same profile
  may consume the exact pending record once. Never increase HP, and
  cap both absolute HP and fraction of the new maximum. Dead, unknown,
  unregistered or unremoved bodies cannot authorize restoration.
- Persist at most 50 living observations in a strict canonical binary
  record bound to native owner/gate/start/entry identity. Never overwrite
  unconsumed or unreadable observations; require the old source UUID to
  be absent from all loaded levels. Native session cleanup/abandon and
  fresh confirmed admission remove obsolete records; interrupted session
  cleanup now also releases recon and traversal extensions. This is
  physical body continuity, not an extra medical/death, loot or outcome
  owner. No new spawn, teleport, pathfinder or exit request.
- Actual local Java 21 execution: 205,019 checks across 1,000 sessions,
  24,752 living health samples and exact one-time consumptions, 3,000
  malformed checkpoint refusals. Tested exact RaidHelperHealthHandoff
  blob `b421c6a39fe730299388d7372fab4bfac9565518`. Added JUnit and a
  controlled actual native admission/transition/respawn GameTest for
  retained health, fatigue and no repeated restoration or outcome.
  Native adapter compilation and transformed gameplay remain unverified.
- Native exit availability and autonomous interior rescue are still
  unfinished: the procedural exit decisions do not establish a lawful
  currently traversable return route from a generated instance. No main
  merge, publication or Test Studio activation.

## Completion candidate integration corrections (checkpoint 68)

- Review of actual CI: 54 passed 482/482 full-pack, 282/282
  optional-absent and 119/119 required society evidence. Checkpoints
  55–59, 61 and 62 failed compileTestJava on the same duplicate local
  variable; the fix is already inherited from checkpoint 63. At the
  initial inspection 60, 63 and 64 were queued. Do not claim the latest
  source has passed Minecraft or that advanced raids are finished.
- Verified the exact SLHS 1.0.11 JAR hash and the local variable table
  of IndependentHunterWorldRuntime.finishRaid. Its third UUID is gateId,
  and resolveLiveRaids passes gate.getUUID(); previous settlement
  comparison incorrectly required the independent group UUID. Match
  the exact native gate argument while the existing capture verifies
  the actual independent group, admitted roster, due time and physical
  evidence. Preserve original settlement arguments and rewards.
- Rotate the bounded forecast observation budget across the actual
  loaded native list in stable cyclic UUID order, retaining at most
  three guild or five independent candidates per level/tick. Prevent
  repeated same-tick native list calls from increasing that budget,
  and prevent permanently prioritizing the first gates of a stable
  loaded roster. No new chunk loads or scans; current native entity
  identity is checked. Weak level keys avoid keeping closed worlds.
  Guard all forecast NBT access by the actual server thread/level and
  restrict the internal forecast keys. Make the physical transition
  capture single-use, so a replayed callback cannot recreate consumed
  pending health. No new native rewards, death, exit or spawn authority.
- Actual standalone Java 21 execution of RaidObservationRotation
  blob `cfd610aaaabb9a4f092c24875ded6292a2f3cfc8`: 2,000 randomized
  loaded rosters, 107,072 selected entries and 180,474 assertions passed
  against an independent sorted-list oracle, complete coverage,
  duplicate handling and strict budget limits. Added JUnit regression.
  The native rotation/identity correction requires exact-source CI.
- Consolidated candidate acceptance still requires native compilation,
  full/optional-absent GameTests, rendered client and long-run tests.
  Actual autonomous interior routes/exit authorization, casualty rescue,
  and an authoritative reviewed individual encounter outcome path
  remain incomplete. The forecast and receipts are not actual clears.
  Do not merge or publish a release before acceptance.

## Advanced Raids consolidated integration follow-up (checkpoint 69)

- Actual corrected checkpoints 63 and 64 compiled and executed 490
  required native GameTests, with 489 passing in each run. Checkpoint
  64 run 47015618743 artifact 15681328455 reports all 433 unit tests
  passed, 143/144 required society cases passed, and one failed native
  test: nearbyraidplanusesonlyvisiblenativerankandpermittedsquad.
  Optional-absent runtime did not run after the required failure.
- Retrieved the exact native XML and verified the failing combined
  preservation assertion. Reviewed the SHA-256-pinned SLHS JAR's
  GateOperationsManager.persistentOperation: its ownership lookup
  synchronizes the saved mining operation's x/y/z to the current gate.
  The fixture claimed the gate then moved it to y=310 before taking a
  stale operation snapshot. Set the final fixture location before the
  actual native claim and split (without weakening) the exact profile,
  full operation and deployment preservation assertions. The corrected
  test still requires a native rerun.
- The completed checkpoint-64 pinned audit confirms the public
  DungeonInstanceSavedData.Instance exit(), completed(),
  returnPortalDeferred() and returnPortalSuppressed() accessors.
  Read those flags from the same currently verified native instance,
  not a separate operation registry. Suppression and deferral override
  prior waypoint observations. A registered exit outside verified
  occupied volumes or not already in the observed trail provides no
  disclosed coordinates. The existing raidroute command can backtrack
  to a previously observed native return marker, otherwise it retains
  the actual entry observation. Never claim that a saved exit position
  constitutes a present usable portal, authorize an interaction,
  unlock a red gate or teleport a participant.
- Executed Java 21 standalone ExitSmoke on exact RaidExitEvidence
  blob `c2c163197d67385ae78c38bac0d4a64dd3a488a1`, updated
  RaidTraversalTrail blob `96029d766692208827f6c3c8cdedc029baebb253`
  and RaidInstanceScope blob `286ba6fc60b22c7581eac1783e4846b9bae3a5b2`:
  5,000 generated layouts, 765,000 passing checks of suppressed/deferred
  metadata, hidden and outside-volume markers, observed-only route
  selection, stale rejection and trail codec round-trip. Added JUnit
  and an isolated actual SLR saved-instance metadata GameTest. This
  is not native generated-dungeon movement or exit acceptance.
- Consolidated exact-source CI 47026800097 was queued. Actual autonomous
  interior generation and exploration, verified portal interaction
  permission, physical casualty transportation/rescue, authoritative
  individual encounter settlement and rendered/performance acceptance
  remain unfinished. No main merge or release. The branch must not
  be described as complete merely because an earlier subset passed.

## Consolidated raid completion work (checkpoint 70): actual living casualty transport

- The completed consolidated CI 47026800097 compiled all source and
  native test fixtures, then ran 491 required native GameTests; 490
  passed and the only failure was the same nearby raid-planning
  preservation assertion addressed in checkpoint 69. At inspection
  corrected run 47030298040 remained queued. No new full native
  acceptance is inferred.
- The hash-pinned SLHS squad controller calls its existing 28-block
  assault target query before assigning assault targets or native
  follow navigation. Capture the original candidate list during that
  exact native tick, before optional target/retreat preference changes;
  one empty original query is required, not an inferred quiet room
  based on a suppressed pursuit. Existing bodyguard roles are untouched.
- With opted-in tactics, an exact current native session, four to eight
  fully reviewed living helper bodies, no live target assignment and
  bounded native proximity, pair critically wounded assault Hunters
  (at most 20% actual HP) with nearby unengaged healthy assault Hunters
  (at least 65% HP, fatigue at most 50, within 2.5 blocks). Both must be
  in the existing native follow range, and the carrier no farther from
  the party leader than the patient. Use normal Minecraft startRiding,
  never forced mounting, a custom teleport or a second movement loop.
  Carrier navigation remains native. Release only the exact marked
  owned pair on a nonquiet query, changed availability/roster, low
  carrier health/high fatigue, patient recovery or arrival near the
  leader. Before actual native cleanup, release owned rescue mounts
  before the original bodies are discarded and existing resource
  capture runs. No death reversal, fabricated healing, new raid
  rewards, exit permission or hidden dungeon scan.
- Actual Java 21 standalone run of RaidCasualtyTransport
  blob `679d098eedfa827139d7a0bffc2b3007f01c0b9f`:
  10,000 randomized groups, 779 selected pairs, 46,765 assertions
  passed (uniqueness, adjacency, health/fatigue, native quiet condition,
  permutation, duplicate refusal and continuation rules). Added JUnit
  and extended the native squad fixture to require actual mount and
  release of a living helper. Minecraft mount/navigation, generated
  interior extraction and native exit interaction remain unverified.
- Native expansion DatapackDungeonGateHandler.enter accepts a
  ServerPlayer, not an autonomous NPC. Autonomous interior creation,
  remote rescue dispatch, independent lawful exit traversal and an
  authoritative shared-content encounter outcome replacement still
  require additional reviewed integration and acceptance. Do not
  represent this local living-body rescue as completion of those
  roadmap requirements. No main merge or Test Studio activation.

## Checkpoint 71: current native fatigue governs living rescue

- Verified checkpoint 69 consolidated native server validation (run
  47030298040, exact tested commit e8fe2746fe0ec620f39897c8dcfeecc7e3bf3c2b):
  492/492 full-pack and 282/282 optional-absent required GameTests passed.
  The rendered-client evidence is explicitly separate. Checkpoint 70
  run 47035813839 was still queued at inspection; this is not evidence
  of accepted casualty transport.
- Local rescue eligibility and continuation now read current initialized
  native HunterCombatAIManager fatigue from the exact loaded helper body,
  rather than a potentially stale saved profile. The already-reviewed
  native profile is the fallback only for uninitialized AI. Missing or
  malformed initialized runtime fatigue refuses optional transport;
  no native fatigue, resource, health or injury value is written by the
  new read path. All native movement and settlement authority remains.
- Extended the existing actual native squad fixture to challenge the
  stale-ready profile with an exhausted live carrier and a malformed
  initialized runtime, then restore the valid runtime and retain the
  original actual mounting and leader-proximity dismount assertions.
  These new assertions are authored, not yet executed. Preserve the
  current verification branch and its queued job; the new source is
  isolated until exact-source compilation and Minecraft tests pass.
- Autonomous NPC instance entry, lawful exit traversal, remote rescue,
  authoritative shared-content encounter outcomes and final rendered /
  performance acceptance remain open. No merge, publication or activation.

## Checkpoint 72: align casualty dismount with actual native follow movement

- The reviewed SLHS tickRaidSquad assault follow branch requests navigation
  only beyond seven blocks. The previous rescue continuation required the
  carrier to reach four blocks before dismounting, so a successful native
  approach could stall with a living patient still attached. Use the same
  seven-block squared-distance boundary for starting and continuing
  optional transportation; retain the existing 16-block review limit.
  This releases at the native stopping range without new navigation,
  teleportation, health changes or exit authorization.
- Actual Java 21 standalone execution passed 27,466 checks across
  continuation boundary values, health, fatigue, quiet conditions and
  selection/continuation consistency. Tested RaidCasualtyTransport blob
  a641bdc38ff1c20b5f9dda310bb714f47d6b4dbc. Added unit regression
  assertions and changed the native controlled squad fixture to prove
  actual release at six blocks and no immediate remount on the next
  native squad tick. The native fixture has not been executed.
- Checkpoint 70 consolidated run 47035813839 remained queued on inspection.
  Preserve that immutable verification candidate. The exact checkpoint
  71/72 source needs a subsequent consolidated native run. No autonomous
  dungeon entry/exit, remote rescue, native outcome replacement, rendered
  acceptance, release or activation is implied by this correction.

## Checkpoint 73: maximum-coverage physical casualty assignment

- Replace the greedy nearest-carrier selection in actual opted-in native
  quiet squad rescue with a bounded deterministic matching across the
  existing two-to-six assault members. Maximize the number of living
  casualties with a compatible carrier, prioritize the most critically
  wounded if equally many can be carried, then use the existing distance,
  health, fatigue and identity order. At most nine eligible pair visibility
  checks before matching; check loaded line of sight again before native
  startRiding. Preserve all existing admission, health, fatigue, quiet,
  follow-range and exact owned-body restrictions. An obstructed carrier
  no longer consumes a feasible alternative during selection. No extra
  movement loop, healing, exit authority, rewards or new raid roster.
- Actual Java 21 standalone execution passed 14,464 assertions across
  all 512 possible three-patient/three-carrier eligibility graphs against
  an independent maximum matching and urgency oracle, with 1,236 matched
  casualties. Input permutations, edge sampling uniqueness and disabled
  quiet condition checked. Exact tested RaidCasualtyTransport source
  blob: 8e197a1dedbc4cbe22b4c78c40ded004a291d402. Added targeted JUnit
  coverage. Native adapter compilation, visibility and physical riding
  acceptance have not yet executed for this source.
- Consolidated checkpoint 70 run 47035813839 remained queued at initial
  inspection. The pinned native expansion player-only entry contract
  remains a blocker to genuinely autonomous NPC interior creation and
  lawful portal interaction. No release or Test Studio activation.

## Checkpoint 74: focused native entry, exit and settlement contract audit

- Autonomous NPC dungeon entry and exit remain blocked on the actual pinned
  upstream actor/participant contract. The broad raid-content inventory has
  a class-wide reference budget; earlier methods can consume it before
  return requests, cleanup or settlement methods are reached.
- Added a separate read-only focused inventory of ten known lifecycle class
  identities across the same SHA-256-verified native dependencies, including
  the actual DatapackDungeonGateHandler by unique simple class name.
  Missing/ambiguous class identities fail the audit rather than guessing
  packages. Per-method symbolic-reference limits preserve later method
  coverage and explicitly report omissions. Only declarations, descriptors
  and member references are emitted, not native instructions or literals.
- The existing broad content audit is unchanged by default. The new
  --lifecycle-only option and branch-scoped, read-only GitHub Actions job
  produce the focused artifact without a second full-pack validation.
- Three local Python unit tests passed: class discovery/ambiguity, separate
  per-method budgets including late return/cleanup and literal exclusion,
  and actual method-name matching with bounded declarations. The committed
  module and tests match locally tested blobs
  f033184403e9e456e6dbfd4ee13a8a04194cd5d1 and
  af3fd30b0b0e79eebe698014f2ecc78e1bc084f8.
- This is audit preparation, not a working NPC entry or exit implementation.
  Pinned native artifacts are not available locally; the focused audit must
  run on the exact locked dependencies and its results must be reviewed
  before adding new mutation or settlement hooks. The existing checkpoint
  70 server validation was still queued on inspection. No gameplay,
  dependency, release, main or Test Studio changes.

## Checkpoint 75: native physical rescue acceptance and lifecycle CI correction

- Consolidated checkpoint 70 server run 47035813839 passed on exact source
  commit 292ad66b93f7d59f5343ed1c7f68f1b5751e6e54. Actual server logs
  confirm 492/492 full-pack and 282/282 optional-absent required GameTests
  passed; the evidence artifact is 15690165573. This includes the initial
  physical casualty mounting and dismount regression, not checkpoint
  71–73 enhancements. Rendered client acceptance is separate.
- Focused lifecycle audit 47041923014 passed all three parser unit tests
  in CI but failed before native symbol inspection: the default dependency
  fetch omitted slrdungeons-0.34.1-beta.jar. Correct the branch-local
  workflow to use the existing full-pack locked dependency preparation,
  as the successful consolidated acceptance does. Print the bounded
  symbol report to job logs as well as retaining the artifact, so the
  exact actor, participant, and cleanup contracts can be reviewed.
- Revalidate the checkpoint 71–73 rescue enhancements together with the
  full server suite on a new isolated verification branch; preserve the
  already successful checkpoint 70 branch and its evidence. No weaker
  test criteria, dependency lock changes or release permission.
- Autonomous NPC dungeon entry, exit, remote rescue and authoritative
  encounter outcomes are still incomplete. Do not invent native actor
  or participant mutation contracts. No main merge or pack activation.

## Checkpoint 76: generated physical instance authority boundary

- Corrected focused lifecycle audit 47044636474 passed. The actual
  DatapackDungeonGateHandler.enter, teleportEntrants and enterInstance
  use ServerPlayer, native PlayerEntryGenerationGuard and DungeonArrival;
  the generation callback calls DungeonRuntimeGenerator.generate with
  a Collection and records its instance UUID and playerStart.
  enterInstance registers a UUID participant but also restores native
  player completion through DungeonEncounterRuntime.restoreCompletionFor.
  UUID participant storage alone is not proof that an NPC is admitted,
  that encounter completion supports NPCs, or that native returns work.
- The existing optional offscreen occupation token now refuses any
  persisted slr_datapack_gate_instance binding (including malformed
  evidence), even when the native live observer query is false. Guild
  admission, independent candidate collection, revalidation and forecast
  settlement cannot gain or retain optional abstract authority in this
  state. Once revoked, clearing the marker does not restore the token.
  The original native resolver, admission, instance metadata, costs,
  completion and rewards remain unchanged. This does not disable native
  offscreen behavior or create a new physical scheduler.
- Added controlled native gate boundary assertions for valid-shaped
  and malformed binding evidence, no forecast settlement or pressure
  modification, unchanged native profile/schedule, token revocation and
  independent same-invocation re-offer refusal. These are authored
  regression assertions, not actual generated dungeon entry tests.
- Expand the locked lifecycle inventory to the observed downstream
  generator, generation result, encounter runtime, arrival, entry
  generation guard and completion handler. Their actual interfaces and
  consumers are needed for an NPC actor adapter; no fake ServerPlayer,
  instance creation, teleport, participant mutation or payment.
- Checkpoint 75 server run 47044679060 remained queued at inspection.
  The new exact source needs native compilation and execution. No
  main merge or Test Studio activation.

## Checkpoint 77: physical squad evacuation muster

- Count actual native assigned helper identities against their current physical
  roster and reviewed loaded bodies. Missing assignments, unverified bodies,
  out-of-scope entities and malformed evidence do not count as gathered.
  Separate native-reported dead rows from verified living observations.
  Report gathered (within the existing seven-block follow radius), separated,
  unaccounted, critical and engaged counts in the current owner's raid
  reconnaissance and verified generated return-trail reports. A gathered
  squad is not proof of safe terrain, a usable portal, or completed extraction.
- Local casualty rescue now requires the complete assigned roster, not merely
  the available physical rows. No new movement loop, native health or fatigue
  mutation, teleports, participant registration, exit permission or outcomes.
- Actual Java 21 standalone execution passed 40,173 checks, including 10,000
  randomized bounded rosters, shuffled input, missing/duplicate/foreign
  identities and finite health/distance thresholds. The exact tested Java
  source blob 286ef31b24b637b0b1c5397f29873394db259091 matches the committed
  blob. Added JUnit regression coverage and controlled native roster/read-only
  assertions. The new JUnit and native integration assertions have not yet
  executed against this committed source.
- Expanded lifecycle audit 47047909610 and checkpoint 75 server validation
  47044679060 were queued at initial inspection. Autonomous NPC instance
  creation, portal interaction, remote rescue and authoritative outcomes
  remain incomplete. No main merge or Test Studio activation.

## Checkpoint 78: session-bound withdrawal request for native squads

- Consolidated checkpoint 75 server validation 47044679060 completed
  successfully on commit 180837003464b9c7e00dfdb780bbd2e7b85bdc35.
  Actual logs confirm 492/492 full-pack and 282/282 optional-absent
  GameTests passed; artifact 15691213108. This includes checkpoints
  71–73 casualty transport enhancements, not checkpoints 76–78.
- Add the current-owner /huntergates raidretreat on|off control. The
  request is bound to an exact verified native raid session and its
  existing instance proof. It requires the enabled tactical policy and
  four to eight accounted-for living native helpers. Revalidate the
  request at target selection. Missing/foreign/stale evidence, changed
  ownership, unsupported squads, or disabled tactics cannot authorize
  the requested pursuit deferral. Native session cleanup and fresh
  confirmed entry clear the private request.
- An active request permits the existing native assault-follow branch
  instead of another distant pursuit even when the squad is not injured
  or exhausted. Immediate threats, concealed or unreviewed opponents,
  current engagements, ranged or elevated native threats and original
  bodyguard selection remain native. No new navigation engine,
  teleportation, forced disengagement, exit authorization or settlement.
  The current raidintel report displays the order's status.
- Actual local Java 21 standalone smoke compiled the exact committed
  RaidRegroupPolicy blob be6ecfa6d11994ccef5a99723244aea0df3820bd.
  All 80,000 assertions passed across 20,000 randomized groups with
  independent eligibility checks, replayed legacy policy, duplicate
  identities and shuffled order. 908 groups qualified for requested
  withdrawal. Added JUnit and controlled native target-selection
  assertions; the new native integration has not yet been verified.
- Expanded dungeon lifecycle audit 47047909610 remained queued at
  initial inspection. Fully autonomous NPC dungeon creation/entry,
  portal traversal, remote rescue dispatch, authoritative encounter
  outcomes and final rendered/performance acceptance remain unfinished.
  No main merge or Test Studio activation.

## Next integration gate

Audit pinned SLHS-1.0.11.jar (SHA-256
`f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd`)
and native SLR bootstrap and replacement bytecode before adding any new mixin.
Existing source shows that SocietyServices.tick waits for NpcGuildBootstrap
completion and native world age initialization; a post-bootstrap rename sweep
would be too late to prevent initial canon identity/story creation. The existing
LifeFamilyFactoryMixin targets IndependentHunterPopulation.createProfile and must
remain compatible with native replacement and adopted child identity.

1. Identify canonical roster, history, native staff, guild and special vessel
   creation and every replacement path; inventory hard-coded identity consumers.
2. Define a pre-bootstrap new-world-only configuration handoff and versioned
   persistence using native society save ownership. Missing config on an existing
   world must not enable regeneration. Quarantine invalid/future schemas without
   rewriting native records.
3. Establish stable native founding slots and map generated original candidates
   into the native factories before registration, retaining native UUIDs and
   functional roles. Verify replacement, migration and save/rejoin before
   enabling original-world mode.
4. Reuse Phase 3.17's era/history contract; Phase 4 owns physical organization
   placement, Phase 5 owns tournaments, Phase 6 owns equipment and content.
   Current LifeState.MAX_PEOPLE is 16,384, so the 50,000 target cannot be enabled
   without capacity redesign and measured performance acceptance.
5. Complete ordinary-Hunter presentation/progression (3.16.2), then deepen guilds,
   economy, academies, specialist work, government, news and tactical raids.
   Preserve all existing native authorities; don't bypass raid admission or
   activate alternate settlement until 3.16.10 passes its own tests.

Do not merge or activate unfinished gameplay. Coordinate version bumps with the
other development lanes; no dependency lock or published pack change is proposed.
