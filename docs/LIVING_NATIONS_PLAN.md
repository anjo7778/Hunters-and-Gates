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
