# Living Nations — isolated Phase 4 extension

Status: planning foundation only; not a production world generation policy. The existing country, city, save, currency, property, travel and pack authorities remain untouched. Project Earth and planet-wide pregeneration are explicitly out of scope.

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
