# Hunters & Gates â€” Modern City Generation Overhaul

Repository: `anjo7778/Hunters-and-Gates`

Minecraft: 1.21.1
Mod loader: NeoForge
Branch: `feature/modern-city-overhaul`

## 1. Objective

Replace The Lost Cities with a realistic modern city-generation system inspired by the world of Solo Leveling.

The current cities do not resemble functioning modern civilizations. I want realistic, populated, visually impressive cities resembling Seoul, Tokyo and other modern metropolitan areas.

Do not simply replace one mod dependency with another. Fully integrate the new generator with the existing Hunters & Gates ecosystem.

## 2. Investigate CityWorld ReForged

Primary candidate:
https://www.curseforge.com/minecraft/mc-mods/cityworld-reforged

- Verify Minecraft 1.21.1 NeoForge compatibility.
- Inspect its source code, license, generation APIs and configuration.
- Investigate custom schematic support.
- Evaluate building quality, generation performance and NPC navigation.
- Test compatibility with the existing modpack.
- Identify limitations before committing to it.
- If necessary, extend or replace its generation components, subject to its license.

## 3. Modern city architecture

Generate visually distinct, realistic districts:

- Downtown financial districts.
- Modern skyscrapers with accessible interiors.
- High-rise apartment complexes.
- Residential neighborhoods.
- Shopping malls and commercial streets.
- Convenience stores and supermarkets.
- Restaurants and cafes.
- Entertainment districts.
- Industrial districts.
- Warehouses and logistics centers.
- Government districts.
- Hospitals and medical centers.
- Schools and universities.
- Parks and public spaces.
- Luxury residential districts.
- Hotels.
- Underground parking.
- Rooftop helipads.
- Suburban communities.
- Rural towns and agricultural regions.

Cities must not resemble abandoned, medieval or repetitive vanilla Minecraft structures.

Prioritize modern Korean and Japanese architectural styles while supporting regional variations between countries.

Use high-quality, appropriately licensed building schematics and assets whenever possible. Avoid relying exclusively on simplistic procedural rectangular buildings.

## 4. Realistic city planning

Implement coherent urban planning:

- Different city sizes, from small towns to megacities.
- Variable population densities.
- Proper zoning.
- Realistic street layouts.
- Building entrances connected to sidewalks.
- Wide multilane roads.
- Pedestrian crossings.
- Traffic lights.
- Streetlights.
- Road signs.
- Bridges and tunnels.
- Highway interchanges.
- Underground infrastructure.
- City outskirts transitioning naturally into countryside.

Avoid endless urban generation, disconnected roads, inaccessible buildings and buildings overlapping infrastructure.

## 5. Preserve and integrate Phase 4

Inspect all existing Phase 4 systems before modifying anything.

Integrate the new generator with:

- Hunter Association headquarters and regional offices.
- Guild headquarters.
- Hunter academies.
- Awakening and rank evaluation centers.
- Hunter management agencies.
- Equipment shops.
- Blacksmiths and workshops.
- Enchantment and alchemy facilities.
- Crystal and material stores.
- Auction houses.
- Insurance companies.
- Hospitals.
- Research laboratories.
- Training facilities.
- Tournament arenas.
- News agencies.
- Police and military facilities.
- Gate containment facilities.

These facilities must be naturally incorporated into the appropriate city districts rather than randomly placed.

Preserve existing facility IDs, ownership data, service APIs, economic systems and gameplay contracts.

Do not regress previously completed phases.

## 6. Transportation integration

Preserve all existing transportation systems:

- Cars and taxis.
- Public buses.
- Trucks and freight.
- Trains.
- Underground metro systems.
- Airports and aircraft.
- Ferries and ports.

Ensure that roads, stations, airports, ports and logistics facilities connect to valid transportation networks.

Cities should be connected through regional, national and international transportation infrastructure.

NPCs must be able to navigate and use these networks autonomously.

## 7. Living cities

Connect city generation to the existing autonomous population and economy systems.

Generated buildings must have functional purposes, including:

- NPC residences.
- Employment.
- Businesses and ownership.
- Shopping and consumption.
- Food production and distribution.
- Hunter activities.
- Police patrols.
- Medical services.
- Public transportation.
- Emergency response.
- Freight and commercial deliveries.

Do not create purely decorative buildings where functional buildings are expected.

Avoid introducing a competing economy, NPC simulation or property system. Reuse existing authoritative Hunters & Gates systems.

## 8. Countries and regional identity

Integrate with existing country and region generation.

Support:

- National capitals.
- Major metropolitan cities.
- Regional cities.
- Small towns.
- Rural settlements.
- International airports.
- National Hunter Associations.
- Regional architecture.
- Cross-border transportation.
- Regional economies and populations.

Cities should have persistent identities, names, boundaries and administrative ownership.

## 9. Gates, destruction and reconstruction

Integrate Gate generation with the new city layout.

Support Gates appearing in:

- Streets.
- Parks.
- Commercial districts.
- Industrial facilities.
- Underground areas.
- Residential neighborhoods.
- Rural regions.

Preserve existing Gate containment, dungeon breaks, monster intelligence, civilian evacuation, emergency dispatch and destruction systems.

Ensure damaged infrastructure can be identified, repaired and reconstructed through the appropriate existing systems.

## 10. Story and era integration

Maintain compatibility with all existing and planned story eras.

Cities should reflect the progression of civilization before and after the First Awakening.

Hunter-specific facilities should appear or become operational at appropriate points in the world's historical progression.

Preserve story-critical locations and progression requirements, including the Double Dungeon.

## 11. World-generation architecture

Introduce a clean city-generation abstraction so Hunters & Gates does not become permanently dependent on a single third-party generator.

Provide:

- A modern city-generation provider.
- Stable city and district identifiers.
- Facility placement APIs.
- Road and transportation interfaces.
- Building metadata.
- Population capacity metadata.
- Property registration.
- Persistent generation records.
- Deterministic generation from world seeds.
- Configurable generation density and city spacing.
- Lazy generation and performance safeguards.

Allow future support for real-world geographic generators such as Tellus without rewriting the entire infrastructure system.

## 12. Testing and migration

Before removing The Lost Cities dependency:

- Audit all direct and indirect dependencies on it.
- Replace generator-specific integrations.
- Verify dependency compatibility.
- Compile and run automated tests.
- Test native Minecraft world generation.
- Inspect multiple generated cities using different seeds.
- Verify transportation connectivity.
- Verify NPC navigation and facility functionality.
- Verify save and reopen behavior.
- Test Gate spawning and dungeon-break scenarios.
- Benchmark world-generation performance.
- Check for regressions across completed phases.

Do not silently modify existing player worlds. Document whether migration is supported or a fresh world is required.

Capture screenshots of generated downtown areas, residential districts, streets, interiors and transportation infrastructure for visual review.

## 13. Development requirements

- Work on the dedicated feature branch.
- Do not merge into main yet.
- Do not overwrite parallel development branches.
- Reuse existing authoritative systems and APIs.
- Preserve stable IDs and save compatibility wherever possible.
- Do not mark untested functionality as completed.
- Do not substitute placeholder buildings for finished architecture.
- Use legally redistributable assets.
- Provide a complete dependency and installation manifest.
- Update the technical documentation and roadmap.

Continue implementation through all required stages. Do not stop after producing a design document.

The final objective is a realistic, functioning modern civilization resembling Solo Leveling, not simply a Minecraft world containing skyscrapers.
