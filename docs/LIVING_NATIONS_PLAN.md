# Living Nations — isolated Phase 4 extension

Status: experimental implementation on the isolated Living Nations branch; not a production world generation policy. The latest checkpoints below supersede earlier implementation and verification status. The existing country, city, save, currency, property, travel and pack authorities remain authoritative. Project Earth and planet-wide pregeneration are explicitly out of scope.

## Agreed gameplay targets

New-world opt-in profile (not the current active defaults):

| Setting | Target |
| --- | --- |
| Countries | 8 |
| Country nominal width | 16,384 blocks |
| Provinces | 3 default, 2–4 configurable |
| Capital | 1,536 blocks nominal width |
| Major city | 1,024 blocks |
| Regional cities | 2 per country, 512 blocks each |
| Town | 256 blocks, future placement |
| Village | 128 blocks, future placement |
| Optional megacity | 4,096 blocks, subject to stronger admission and performance gates |

CountryModel uses inclusive radius, so the underlying full footprint is nominal width + one block before chunk admission. The agreed target is four initial city sites per country (32 total); towns/villages must not be mistaken for additional placed sites. City size is not the population count. Buildings, roads, station platforms and vehicle dimensions remain human scale. Large airports, industrial facilities, farms and logistics infrastructure use terrain-validated external reservations.

## Foundation in this branch

- LivingNationsPlan exposes a pure fresh-world preview using the existing CountryModel and CountryConfig. Existing country/city identities, seed-based names and coordinates are reused within the chosen configuration; only preview radii change.
- SettlementTier classifies capital, first regional site as major city and other existing sites as regional cities. Town and village tiers define future sizing only.
- Province overlay partitions a country into bounded non-overlapping bands, with stable country/province keys, full coverage and explicit city membership. Cuts cannot split any existing city footprint. It prefers north–south bands, then east–west; rejects a profile if its bounded greedy partition cannot find a valid cut. This is an administrative overlay, not natural geographical borders or a terrain-aware province generator.
- No world/chunk access, no runtime registration, no legacy default change, no save write. Province data currently derives from input geometry; a persisted policy and migration are still required.
- JUnit tests cover deterministic previews across seeds, full province coverage, footprint preservation, legacy fingerprints and default settings, configurable megacity size, invalid profile rejection. These tests require execution; source alone is not acceptance.

## Next implementation gates

1. Audit the current CitySitePlan, CityTerrainSurvey, native city atomic batch and generation coordinator against the proposed footprint sizes. A 1,536-block capital is about 9,216 chunks, versus about 144 in the old 192-block footprint; a 4,096-block megacity is about 65,536 chunks. Exact counts depend on coordinate alignment. Do not simply enlarge a single atomic batch.
2. Design immutable district-level reservations and deterministic shared road/street/utility/rail topology with stable city IDs and district IDs. Plan first, generate local blocks on demand. No per-country chunk loading, whole-city startup pregeneration, or duplicated transport authority. Budget work and validate native generation order with independent seed/order tests.
3. Persist an explicit versioned province/settlement policy and opt-in world creation configuration. Existing saves retain their original city radii, generation fingerprints, facilities, property ownership, citizenship, routes and balances. A province overlay must be admitted transactionally without relocating any saved settlement. Fail closed on invalid or unsupported geometry; don't reroll old worlds.
4. Add national and provincial identities, regional architecture template families and a map/settlement UI. Terrain-informed province names and industries come after geography validation. Natural country polygons and continents remain deferred.
5. Integrate real cities and suburbs using district templates; reserve civic, residential, commercial, Hunter, industrial and transit districts. Validate every required facility against full footprints and existing terrain. Terrain may reject a planned site; don't report a rejected site as physically built.
6. Gradually add town/village sites using an explicitly extended stable settlement ID model. Existing country/city limits and transport assumptions must be audited before adding new settlement counts. Never silently repurpose old city IDs.
7. Connect province-level queries to existing national Hunter Society, Gate emergency, economy and transport services. Use the existing world payment authority (including saved legacy balances); do not create another currency or ownership registry. Distant NPCs, public services and economies use bounded metadata simulation; loaded entities use existing native controllers.
8. Native acceptance: ordinary and Society-absent runs, city generation in forward/reverse exploration order, district seams, dense capital and optional megacity stress, all existing road/metro/rail/ferry/air travel assertions, old-save reopen, new opt-in save/reopen, and performance/memory/disk measurements. Preserve existing timeouts and behavioral assertions unless reviewed evidence justifies a change. Test the actual new city generator integration rather than presuming Lost Cities compatibility.

Keep this branch independent from active integration branches until the owner accepts exact-source verification. No release, main merge, Test Studio activation or managed pack changes are authorized by this design step.


## District planning checkpoint

The native source audit established a hard incompatibility with simply increasing city radii. `CityGenerationDomains` caps writers at 2,048, prepared coordinates at 8,192 and activation coordinates at 12,288, using write/read/activation aprons of 1/8/10 chunks. It merges interacting city footprints to avoid cyclic native waits. `CityGenerationCoordinator` holds the domain's terrain and write tickets until its atomic generation completes. `CityTerrainSurvey` retains nine selected sample points per city, not sufficient terrain evidence for an expanded district layout. `InfrastructurePlan` currently reserves facilities using bounded search near the city center, which needs district-aware reservations for larger footprints. No existing caps, survey policy, transport logic or native batch code are modified.

`LivingDistrictPlan` adds an immutable on-demand subdivision of the canonical complete-chunk city footprint. It uses balanced half-open core rectangles, no more than 16 × 16 chunks (256 × 256 blocks) per district, with stable country/city/row/column IDs and a geometry-fingerprint-bound deterministic zoning policy. Canonical adjacent street/utility crossing candidates have identical boundary coordinates on both sides. They are candidates only, not physically generated streets, metro lines or approved routes. The existing road/transport owner must validate and reserve them. No per-chunk persistent index is allocated.

| Default settlement | District grid | District count |
| --- | --- | --- |
| 1,536-block capital | 6 × 6 | 36 |
| 1,024-block major city | 4 × 4 | 16 |
| 512-block regional city | 2 × 2 | 4 |
| Optional 4,096-block megacity | 16 × 16 | 256 |

The agreed eight-country initial profile has 480 district records if every planned city is admitted. Individual district cores have at most 256 chunks, 324 with radius-1 writer apron, 1,156 with radius-9 prepared apron and 1,296 with radius-10 activation apron. These are arithmetic bounds, not measured live memory budgets. Shared aprons overlap; treating adjacent districts as independent native batches would be incorrect. The existing merge policy could join all adjacent districts back into one oversized domain.

Next: implement and prove an ordered local dependency/ownership contract for district seams (including original terrain snapshots, native mutable writes, lighting, shutdown and reopen), district-level terrain admission, and transport-authority reservations. Only after that can the expanded physical generation opt-in be exposed. Both the preview and district planner remain unregistered. The new focused JUnit tests exercise exact coverage, nonoverlap, size caps, boundary crossing endpoints, deterministic zones, maximum megacity and legacy fingerprint preservation; execution and native validation remain separate gates.


## Terrain and local dependency checkpoint

- `LivingDistrictTerrain` uses the existing native height-pair validation and nine-point terrain suitability policy on the complete-chunk district core (corner, midpoint and opposite edge per axis). It records the exact geometry fingerprint, canonical district and sample coordinates; malformed, missing, reordered or foreign evidence fails validation. This is an intentionally conservative sampled preview: it does not flatten terrain, approve all lots or represent actual foundations. The sampler must be supplied from immutable original terrain, and that native adapter is not connected yet.
- A canonical crossing candidate can be sampled at the two immediately adjacent blocks on opposite sides of its boundary. Unsuitable district evidence, water, or a native grade/height discontinuity prevents a flat-crossing candidate. A flat candidate is not a physically passable road: wider corridor, slope, structures, terrain and native road/rail authority still require validation.
- `LivingDistrictDependencies` reuses `ModernFeatureOrder.orderedWritersForTarget` exactly, rather than replacing native ordering with a district-level DAG or dropping exterior dependencies. It retains all 108 ordered native origins and the union of radius-eight original-CARVERS preparation coordinates (943 unique coordinates in the existing policy). Each origin has one canonical coordinate identity and an optional district owner label; an overlapping request across a seam refers to the same writer, including origins outside urban cores.
- This is a one-target dependency preview, not a native scheduler or measured retention guarantee. Adjacent target closures share writer identities but native deduplication, ticket lifetime, backpressure and the original snapshot/lighting contract are not implemented by this class. The existing atomic city gate must remain intact until city foundations, generator callbacks and facilities prove compatible with the radius-one mutable contract and the actual local native execution is qualified.
- New focused tests cover bounded sampling, wet/relief rejection, grade changes, exact crossing geometry, foreign evidence, cross-district writer identity, exterior writers, all nine phase residues and the maximum megacity. Tests have been authored, not yet executed on this exact source.

Next: bind terrain sampling to the native original-height authority, persist versioned district decisions, and build a proven local native execution path for city writers and foundations. Audit wider writes before changing any existing atomic gate. Reuse the current transport owner for admitted crossing corridors, and never publish an expanded city as ready based on sampled preview alone.


## Persistence and native base-height adapter checkpoint

- `LivingNationsCheckpoint` encodes schema and the three policy versions, the canonical city geometry fingerprint, the configured province count, the exact province bounds and memberships, and an ordered partial set of district sample records. It validates all saved province records and district keys against supplied canonical country geometry on restore, without calling a terrain sampler, modifying a country, or regenerating a city. Missing samples remain unsurveyed. Limits: 128 provinces, 73,728 possible district records, 16 MiB payload. Unknown policies, invalid dimensions/coordinates, duplicate keys, mismatched geometry, extra bytes and truncated data are rejected. A saved province partition is never silently replaced by a new one.
- `LivingNationsSavedData` is a separate native SavedData envelope with an exact schema and SHA-256 integrity check. It preserves invalid envelopes and refuses to overwrite an unreadable file. Envelope validity is not world-binding validity; callers must restore successfully against the authoritative saved geometry before using the records. This class is not registered with a world lifecycle or storage factory yet; no existing saves are written by installation. Checksums detect corruption, not malicious forgery or native generation readiness.
- `LivingDistrictNativeSurvey` provides explicit server-thread overworld methods for inspecting an existing active city or a hypothetical fresh-world expanded layout. It reuses the actual generator and RandomState through the existing supported-generator-only `CityTerrainSampler`. A district costs nine distinct coordinate pairs/eighteen native base-height calls per successful invocation. This is **raw pre-feature base-height evidence**, not the later original-CARVERS terrain snapshot; no chunk tickets, flattening, building placement or native admission occurs. A preview uses the current world's generation settings and seed; it is not saved geography. The saved-city path requires an already active authoritative plan and never initializes country data.
- Tests cover deterministic round-trip and ordering, partial surveys, duplicate/foreign records, name/policy changes, legacy geometry, modified version/province/sample/count, truncated/trailing data, native NBT envelope corruption and save preservation. They are authored, not yet verified on the exact source. Actual server save/reopen and adapter execution on the native noise generator remain unverified.
- Next: introduce an explicit opt-in metadata lifecycle and actual native save/reopen fixture, bind the checkpoint to the frozen generation settings and surveyed district decisions, audit native city foundation/write scopes and qualify localized physical construction before exposing expanded cities. Keep existing transport, economy, world generation activation and managed pack files unchanged.


## Explicit administrative metadata activation checkpoint

- `LivingNationsMetadataService` reads the already-existing overworld country authority from native storage, checks seed and active city geometry (if present), and validates any existing Living Nations checkpoint against that authority. No country initializer is called by the read path. Missing metadata is disabled; corrupt, unreadable, mismatched or indeterminate file state is an error, never authorization to recreate a checkpoint.
- The actual single-player world owner can explicitly opt in to an administrative overlay of 2–4 provinces per country. The service validates the entire partition and encoded checkpoint before publishing a new, separately dirty SavedData object. Repeating the same count is idempotent; changing the saved count is rejected. This applies to **existing** country bounds and city footprints only. It does not relocate cities or select the expanded profile. Dedicated-server policy editing is not implemented.
- Experimental commands: `/livingnations status` (read-only), `/livingnations here` (actual player's overworld location, country, numbered province and optional planned city footprint), `/livingnations enable_metadata 3` (owner-only explicit activation). The last command creates only administrative metadata, never terrain, property, population, transport or physical cities. All commands still require qualification before release.
- Native GameTests exercise compressed-NBT disk write/read of an isolated temporary file, exact checkpoint bytes, corruption preservation and read-only status against actual native country storage, including unchanged country ledger and loaded chunk count. This is a disk-reopen fixture, **not** a complete native server stop/rejoin acceptance or an actual owner command activation test. No test intentionally writes the production Living Nations save slot. Full server restart, authorized command execution/replay, and native expanded city construction are remaining gates.
- Terrain evidence remains preview-only at runtime; metadata activation does not invoke the height sampler. Persisting and using native survey results for physical admission requires a frozen generation-settings identity, native snapshot contract and qualified execution. No changes to the existing native generation scheduler, saved generation policies, transport or currency.


## Existing road authority integration checkpoint

- `LivingDistrictStreetAdapter` converts complete, consistent, flat-candidate district seam evidence into the existing `RoadConstructionPlan.LocalStreet` format. It checks the exact geometry and terrain fingerprints against the existing road graph and requires an admitted city. District centers are joined across canonical boundaries; the connected grid attaches to the graph's actual city junction through at most two orthogonal segments. Reversed observation order produces the same candidates. Missing, duplicate, foreign, conflicting or wet/uneven crossing evidence is rejected; no fake or disconnected road is published. An uneven seam still needs a separately designed graded alternative.
- The adapter has no server registration or world-generation hooks. It does not change the native road graph, route IDs, passenger services, infrastructure reservations, payment, rail or property authority. Additional centerlines are candidates for the existing physical construction plan, not automatically new navigable transport graph edges. The existing grade solver and corridor survey remain authoritative; the flat evidence cannot by itself approve every block of a corridor.
- Native GameTest fixtures construct a one-country, 1,536-block capital preview using a controlled flat height source. They submit its 60 shared seams and junction connection to the existing `RoadConstructionPlan.create` / restore methods, call the existing `RoadConstruction.build` on two detached native CARVERS ProtoChunks and check collision continuity, unchanged generation-order output, write budgets and no additional live loaded chunks. Negative evidence cases check incomplete, duplicate, wet and foreign observations. These are **authored tests, not passing results**; the fixtures do not prove actual live city generation or vehicle travel.
- The source audit identifies a remaining hard blocker for real enlarged city startup: `CityFoundations.prepare` captures original CARVERS anchor bitsets for every protected chunk of a legacy atomic domain; `CityFoundations.begin` admits only a protected native invocation with that captured terrain. `CityConstructionProtection` retains construction volumes until domain completion. `CityGenerationCoordinator` explicitly rejects partially saved atomic domains and saved exterior FEATURES beside unfinished writers, and `ModernFeatureCoordinator` deliberately excludes legacy city writers from its local nine-phase exterior path. Simply splitting the district reservations into native batches, bypassing the city gate, or changing the writer limits would violate these contracts.
- Next: qualify the existing road authority seam fixture; audit the native city generator and protection callbacks, then design per-chunk original anchor provenance and durable construction protection with bounded dependency execution and a separate generation policy. Prove partial exploration, forward/reverse chunk order, interruptions, native server save/reopen, grade alternatives and actual route/facility compatibility. Preserve existing world policies and all prior gates. No expanded cities enabled.


## Chunk-owned foundation provenance checkpoint

- `LivingChunkFoundation` introduces a separately registered, dormant native chunk attachment. It captures the existing `ModernTerrainBaseline` and an exact original `CityFoundations.Terrain` anchor mask together, once, at the required original CARVERS publication boundary. An existing baseline without the matching receipt, a previously generated chunk, or an invalid height envelope is refused. No live capture hook is installed. CARVERS status alone cannot prove original terrain; the future scheduler must call capture before any neighboring FEATURES writer runs.
- The versioned native attachment binds chunk position, vertical bounds and canonical city geometry, retains the bounded original anchor mask (at most 32 KiB of mask words for the maximum supported 1,024-block vertical span), and checks a SHA-256 checksum over the receipt fields. Invalid or moved attachments are preserved unusable rather than dropped or recaptured. The existing legacy foundation kernel is unchanged apart from package-local anchor export/restore helpers.
- Explicit construction stages are CAPTURED, WRITING, COMPLETE, EMPTY and FAILED. The caller enters WRITING before native construction, then the existing `CityFoundations.support` kernel validates and fills foundations using the original saved anchor mask. Completed construction retains the inclusive vertical protection range from original support anchor to the native construction maximum. An empty outcome claims no building. Interrupted, failed, mismatched or replayed writes are rejected; a completed saved receipt must agree with native FEATURES-or-later status on reopen.
- This attachment is not a durable write-ahead log or a crash-atomic transaction. A process interruption before the dirty chunk is saved still requires a separate native save/quarantine protocol. Its protection query is not wired into generation-region writes or player actions. The local scheduler must enforce actual feature scope, ordering, neighboring receipt availability, failure propagation and native publication; the legacy domain protection remains authoritative for existing worlds.
- Authored detached native GameTests exercise the real original CARVERS capture, NeoForge attachment serialization/reload, new native support blocks anchored beneath a later stone pad, protection persistence, native status consistency, incomplete and failed writer refusal, empty results, checksum/schema corruption and foreign coordinates/geometry. These are unexecuted fixture sources, not a passed native build or actual server restart. No expanded city or existing save is activated.
- Next: bind the receipt to an opt-in local native generation policy, prove ordered foundation capture and feature-write protection across district seams, and qualify safe interruption/reopen before enabling a larger city. Preserve the current atomic city policy and all existing verification gates.


## Local feature write isolation checkpoint

- `LivingLocalFeatureGuard` is an explicit, worker-confined admission and write-check contract for a future local native FEATURES execution path. It checks the exact 25 retained chunk instances within radius two of the actual origin: original CARVERS baseline provenance, lower-phase completion, later-phase nonpublication, height/position identity and canonical city foundation receipt/status agreement. Exterior chunks must have an original baseline and no urban receipt. No chunk requests or tickets are made.
- Within the radius-one mutable envelope, natural feature writes are checked against the actual receiver and world coordinates and are denied inside completed city protection volumes. Only an explicit native own-city construction callback may use the own-origin WRITING receipt permission; neighboring chunks never receive that bypass. The origin's completion gate rejects unfinished construction before the caller publishes FEATURES.
- Authored detached native GameTests cover real foundation protection on opposite sides of a planned district seam, exact chunk identity, missing dependencies/baselines, premature later writers, exterior access, radius limits, closed scopes, and completion-before-publication. These fixtures use actual native chunk objects but deliberately do not install a live generation hook. No passing results claimed.
- This guard is not the native scheduler, immutable radius-eight read adapter, or complete mutation interception: direct palette/section writes and actual native callback ownership still need reviewed coverage, all chunk lifetime and concurrency guarantees remain the caller's responsibility, and interruption needs durable quarantine. This checkpoint neither enables expanded physical cities nor modifies legacy generation, transport, infrastructure, or player block permissions.


## Local write recovery marker checkpoint

- `LivingLocalWriteJournal` supplies a separate, exclusive, 96-byte filesystem crash marker for a future native local writer. Creation uses CREATE_NEW, the exact canonical geography and signed origin coordinates, a unique nonce, file synchronization and directory synchronization. An existing, malformed, inaccessible or interrupted marker blocks subsequent admission. No dirty chunk or FEATURES status is accepted as evidence of durable commit.
- The initial protocol deliberately admits only one writer at a time in a world data directory. An explicitly trusted native persistence callback must flush and verify **all** affected chunk/attachment results before the marker can be removed. It is checked before and after that callback; failure or abandonment retains the marker. This is a conservative quarantine primitive, not an automatic repair or a native persistence implementation. It assumes the caller holds the native exclusive world session lock and the required retained chunk set; external concurrent filesystem edits are unsupported.
- Directory synchronization is mandatory. On an unsupported filesystem or platform the operation fails closed; Windows support is not established. Power-loss durability depends on the filesystem and hardware honoring synchronization. No automatic deletion or replay is implemented for unresolved markers, and no production call sites or activation hooks are installed.
- `LivingLocalWriteJournalSmoke` is a standalone Java 21 filesystem fixture for exact marker identity, exclusive admission, callback order, success, abandonment, failed flush, changed/malformed markers. It uses disposable directories and a simulated flush callback, not Minecraft region-file persistence. Run with javac/java on the two exact source files. A successful smoke does not qualify native interrupted-world recovery or the full CI suite.
- Remaining gates: native affected-chunk flush/readback and actual process-stop/reopen evidence, Windows/filesystem qualification, immutable read and complete mutation hook coverage, and integration of the local native scheduler. Keep the old generation policy unchanged.


## Native local transaction admission checkpoint

- `LivingLocalFeatureTransaction` explicitly composes the existing native original-terrain baseline, foundation receipts, local write guard and recovery journal. Admission requires exactly 289 retained native chunk instances in the radius-eight read envelope, validates coordinates/height/status and original snapshot ownership, rejects mismatched city/exterior receipts, and derives the exact nine affected chunks in canonical Z/X order. The radius-two guard checks phase dependencies before journal creation. No live chunk requests, native hook or status mutations are installed by this class.
- The native caller must intercept all writes, complete its real construction receipt, and pass the prepublication gate while the origin is still CARVERS. Only after Minecraft sets FEATURES on the exact origin (and before public future completion) can the trusted persistence callback receive the full affected native chunk list. It must synchronously flush and verify the terrain, statuses and attachments; setting a dirty flag is insufficient. Neighbor status changes, invalid receipts or failed verification refuse commit. Abandonment keeps the marker; an unlink/directory-sync error after successful durable verification is still a failed transaction and must stop the caller rather than authorize further work.
- Authored native GameTest covers exact preparation bounds, missing baseline and mismatched actual receiver rejection before marker creation, with no native world mutation. It is not a successful native transaction/region-file recovery test. The remaining blocker is the actual native persistence adapter and generation-future/mutation-hook integration, including Windows filesystem support. Expanded physical cities stay disabled.


## Native Anvil readback verification checkpoint

- `LivingNativeChunkReadback` captures a bounded, exact witness from the actual 1.21.1 `ChunkSerializer.write` for the nine affected native chunks after the origin reaches FEATURES. It validates canonical positions, native height/status, original baseline and urban receipt consistency. It additionally requires that the native serializer really includes the original attachment compound; it does not manufacture a shadow copy in saved NBT. Duplicate/missing chunks, foreign evidence and oversized tags fail closed. Witness limits are 16 MiB per native tag and 96 MiB aggregate; these are conservative NBT size bounds, not measured heap usage.
- A persistence owner can verify every full native compound against an independent durable reader. Comparison is deliberately exact, including status, sections, native attachment data and other serializer output. No selected-field success shortcut, dirty flag, or asynchronous cache read is accepted as proof of a save. The owner must freeze serialization inputs until completion, coordinate real region storage/flush and handle any mod-specific save event differences. The witness itself does not implement live flushing or establish fsync.
- The new detached GameTest writes independent native serializer output for nine real ProtoChunks to an isolated Anvil region using Minecraft's RegionFile, calls flush, closes and reopens the file, verifies all nine complete NBT records, then rejects missing data and a changed FEATURES status including an actual disk mutation followed by another reopen. It exercises real foundation support and neighboring block changes. Fixture storage is temporary and is not the active world's region cache. Test source is authored, not yet executed. No whole-server restart, crash/power-loss, Windows journal or live generation acceptance is claimed.
- API references: https://mappings.dev/1.21.1/net/minecraft/world/level/chunk/storage/ChunkSerializer.html and https://lexxie.dev/neoforge/1.21.1/net/minecraft/world/level/chunk/storage/RegionFile.html . Next qualification must prove exact native serializer/attachment behavior on the pinned NeoForge runtime; the production persistence callback and native scheduler remain disconnected. Keep the existing city generation policy and active modpack unchanged.


## Exact-source verification and composed native transaction checkpoint

- The artifact for Actions run 47395406869 (source 57a6d440489162e0c9168425aedf5aeb7ae72463, artifact 15878055992) records 967 unit tests and 1,022 general native GameTests passing. All 16 Living Nations unit test cases and 11 Living Nations native cases passed, including the native region-reopen witness. The independent NPC-first Aegis acquisition fixture failed its bounded post-discovery custody assertion; the Society-absent step was not run. This is not full CI acceptance and no causality with Living Nations was established. No unrelated test was altered.
- The transaction now closes its actual write guard at the successful prepublication gate, not just when the journal completes, so a retained guard reference cannot authorize further mutation after FEATURES publication. Guard resources close exactly once through the transaction.
- Added two composed native GameTests using the real 289 prepared ProtoChunks, exact 25-neighbor order checks, original foundation anchors, a real own-city floor and adjacent exterior write, recovery marker, exact nine-chunk serialization witness, and native temporary Anvil write/flush/close/reopen. A successful exact readback clears the marker; the negative fixture writes a genuinely incorrect saved origin Status and expects abandonment with the original marker still blocking reopen. Tests are authored, not yet executed on this new source. They use a one-complete-chunk city for bounded fixture cost, not a large-capital runtime benchmark. The explicit native status assignment is a detached test stand-in for actual ChunkMap publication.
- Remaining production gate: the real native scheduler must control all affected holder claims, capture original CARVERS inputs before neighboring FEATURES, intercept the actual mutations and call a qualified native storage owner before publishing its future. The isolated Anvil fixture is not permission to open the active world's region cache separately or bypass vanilla saving. Existing generation and modpack activation remain unchanged.


## Native worker-to-server persistence handoff checkpoint

The existing native generation coordinators dispatch their original FEATURES call on a generation worker, then route completion to the owning server thread. The previous experimental transaction bound its recovery permit to the worker for the entire lifetime, whereas the native chunk serialization witness requires the server thread. This mismatch must be resolved before live scheduling.

- Added a one-way, one-time `LivingLocalFeatureTransaction.handoffTo` after the successful prepublication gate, transferring the unresolved journal permit to a designated live thread. Both owners are published through volatile thread identity fields. The write guard is already closed and is never transferred. Premature, repeated, foreign-thread or closed access is rejected; the former worker cannot close or commit after handoff. The server caller still owns the actual native holder retention/status/future contract. The handoff method does not itself verify a Minecraft server identity or publish native FEATURES.
- The journal now also rejects recursive commit, handoff or close from inside its own persistence callback. Its marker remains until the sole accepted durability callback completes.
- The standalone real-filesystem smoke adds an actual worker-to-recipient handoff, former-owner rejection, reentrant-close/commit rejection and marker retention. A Linux-only JUnit wrapper makes this smoke part of the ordinary Gradle test suite without claiming Windows directory-force support. A separate native fixture prepares detached native chunks, completes an actual worker receipt, hands off to the server thread and calls the existing native Anvil readback fixture. It remains a detached test, not a live ChunkMap scheduler or production save integration.
- At the start of this checkpoint Actions run 47406841250 was queued; the previously accepted 57a6d44 source evidence is unchanged. New tests require exact-source execution. No native test bounds, legacy generation policy, active save, modpack or integration branch were changed.


## Bounded local writer scheduling kernel checkpoint

- `LivingLocalSchedule` adds a server-thread-confined queue around the unchanged `ModernFeatureOrder` dependency policy. It distinguishes native single-origin FEATURES demand (only that origin's lower-phase closure) from a final-target demand (all incoming writers and their transitive prerequisites). This distinction avoids requiring a native origin to wait for later writers that themselves depend on it. Duplicate requests share one logical demand and overlapping closures share one coordinate identity with reference counts.
- Initial experimental limits are eight simultaneous distinct demands and 864 logical writer entries. The journal still permits only one active writer. A demand exceeding the bound returns backpressure without probing or partially changing the queue. New work is selected in canonical topological order among currently admitted demands; later arrivals may change the set, not the dependency rule. These are scheduling metadata limits, not actual chunk-ticket, RAM or throughput guarantees.
- A trusted native storage probe may establish previously durable writers; the queue rejects a durable writer with unresolved lower-phase dependencies and admits nothing on a failed probe. The driver must reject unreadable or interrupted saves, not label them new. Each claimed origin accepts exactly one matching durable-completion or terminal-failure notification. Ready demands require every writer in their closure to have committed. Shared logical entries are dropped only after the last demand is collected. The driver still owns native future publication and holder/ticket retention; duplicate callers must share the same native future. A failed session refuses further scheduling/publication.
- The exact standalone Java 21 kernel smoke ran successfully in a Linux container against the unchanged repository ModernFeatureOrder source (blob df1eb0f8f2176b236c31fd2133c907fe8154f1a9); it checked deduplication, canonical order for simultaneously admitted demands, backpressure, stale claims, single writer admission, terminal failure, durable-prefix reuse, inconsistent saved evidence and foreign-thread access. A JUnit wrapper includes it in normal unit testing. Its durability probe and commit calls are controlled test inputs, not native storage evidence.
- This is an operational scheduling kernel but not a registered Minecraft scheduler. The remaining native driver must connect actual retained holders, validated native storage evidence, worker handoff, write journal, full mutation hooks and real publication. Do not activate expanded generation, change legacy scheduler caps, or weaken the broader Aegis regression gate. At the beginning of this checkpoint run 47410042835 had no completed build-and-test job.


## Native save owner and actual completion integration

The local transaction now has a concrete Minecraft storage implementation and a
native worker/status/completion owner. This completes the previously missing
save callback and native publication integration for an explicitly admitted
origin. It does not select a new world policy or automatically schedule city
construction.

- `LivingNativeChunkPersistence` accepts only the owning overworld server
  thread, verifies the actual native world session lock, and acquires nine
  generation references to the exact live chunk holders. It captures the full
  serializer witness, calls Minecraft's actual `ChunkMap.save`, and observes
  the actual `ChunkStorage.write` futures. A save refusal, changed save-event
  payload, nested write or live-chunk mutation refuses the transaction. A
  rejected nested save poisons the whole attempt even if another callback
  catches Minecraft's save error. The witness now checks the exact serialized
  status as well as position and attachment identity.
- The native `IOWorker` drains those writes, flushes its storage and performs
  cache eviction, close and reopen on its own serialized mailbox. Only affected
  region cache entries are evicted. Readback therefore cannot echo an in-memory
  pending write or reuse an old region header. The same native owner reopens the
  files; no second region writer is created. Synchronization includes `.mca`,
  any external `.mcc` payloads, the region directory and its parent. Directory
  support is checked before saving, NBT decoding has the existing strict size
  budgets, and the waits share one 30-second I/O deadline. Exact disk and
  reserialized live witnesses must agree before the journal can clear.
- `LivingNativeFeatureCompletion` validates an active scheduling claim before
  acquiring all 289 actual preparation holders. It dispatches exactly once on
  the real `ChunkMap` worldgen mailbox. A dormant `ChunkStep` hook verifies and
  closes the transaction guard immediately before Minecraft sets FEATURES;
  the bridge does not synthesize that status. The worker then hands its journal
  to the server thread. The native save callback runs before the schedule is
  committed or the public future completes. Private references and active-call
  state are cleared before notifying inline completion listeners, allowing a
  listener to submit subsequent work. Consumer cancellation cannot release the
  private claims. An unsupported asynchronous FEATURES provider fails closed
  and retains claims until its actual callback returns.
- Native completion uses the chunk-source main executor. Explicit calls are
  drained through Minecraft's normal shutdown loop, with at most 64 main tasks
  polled per pass; native generation references keep holders in `ChunkMap` until
  their callback can release them. The shutdown hooks return immediately when
  there is no admitted Living call. Their dedicated required mixin configuration
  does not depend on Lost Cities or Hunter Society. This is an implemented drain
  path, not yet an interrupted-process/restart acceptance result.
- Failed commit preconditions now permanently abandon the transaction and
  retain its unresolved journal instead of leaving a retryable transaction.
  Documentation distinguishes failure before journal unlink from a directory
  synchronization failure after verified durable terrain and successful unlink:
  both are terminal, but the latter cannot promise that a marker still exists.

### Qualification and remaining boundaries

The new live fixture requests and captures 289 real CARVERS chunks, verifies
their actual native holder identities, performs a bounded nine-chunk feature
body through the real `ChunkMap.applyStep`, observes Minecraft's status change,
and verifies all nine saved NBT records. It asserts one private generation claim
per holder during execution and none when the result publishes. Separate native
fixtures reject detached holders, terminal commit failures, reentrant commits,
invalid storage sets, closed storage and oversized NBT. An incompressible
1.2 MB payload exercises native external `.mcc` storage in a fixture spanning
four regions, followed by a second cache-reopen cycle. These are explicit fixtures in
disposable worlds; the live feature body is not a generated capital.

The final-source verification receipt is retained with this branch. Earlier
source `8226e8f881e95112e6d23000f2a2efc9e357e680` independently passed 969 unit
tests and 1,025 general native tests in Actions run `47412068898` (artifact
`15892968256`), including 18 Living unit and 14 Living native cases. Its separate
NPC-first Aegis test failed the unchanged finite native combat bound, recording
80 attacks and 4,049 unavailable altar-geometry observations; the Society-absent
step was skipped. This is a different failure from the older post-discovery
custody checkpoint and has no established Living Nations causality. No broader
CI acceptance is claimed and no unrelated assertion was weakened.

The caller still must supply exclusive scheduling, preparation tickets,
authentic saved-writer admission, original CARVERS capture before any neighbor
FEATURES, immutable reads and complete mutation interception. Generation
references provide lifetime, not exclusivity. Automatic dependency acquisition,
real city/facility callbacks, palette/section mutation coverage, new-world
selection and a complete production driver remain gated. Whole-process crash
and reopen, in-flight shutdown, Windows directory synchronization, forward and
reverse expanded-city exploration, existing transport acceptance and measured
capital/megacity performance are still required before enabling the profile.
No main merge, release, active save, Test Studio or managed-pack activation is
part of this change.

### Native regression fixture correction

The first local ordinary regression exposed an existing alignment-dependent
setup error in `nativeTournamentReturnMovesOnlyAfterSectionTraversal`. At the
recorded structure X coordinate `-5900273` (residue 15 modulo 16), its fixed
chunk-center actor and westward return placed the destination at `-5900273.5`,
inside Minecraft's arena barrier column `-5900274`. The native standability
check correctly refused that obstructed destination. The setup now selects a
cross-chunk return whose complete actor bounding box stays inside the actual
arena and verifies native standability after installing the supporting floor.
The same fixture checks all 16 X alignments, including the previously failing
eastward-selection case. Its original movement, return-tag, cleanup, health
and witness assertions and its 100-tick timeout are unchanged; runtime
tournament code is unchanged.

That ordinary run was later terminated with JVM exit 137 before it produced a
complete report; the cause of termination was not established. Its original
partial XML and the failure diagnosis are retained rather than presented as a
passing run. Verification after the correction used explicit local JVM heap
bounds, without changing repository runtime defaults. The corrected-source
focused run passed all 23 selected native cases (21 Living cases and both
departure cases). The separate complete Society-absent run passed all 616
native cases, including all 21 Living cases, with normal save and shutdown.
All 969 ordinary unit tests passed. A second ordinary native attempt with the
bounded heap also exited 137 before completion, with no assertion failure
recorded in that retry. The full 1,032-case ordinary native gate therefore
requires exact-source branch CI; neither progress markers nor a missing final
report count as acceptance. The verification receipt and original XML bundle
are retained at `docs/verification/living-native-completion.json` and
`docs/evidence/living-native-completion/reports.tar.gz`.
