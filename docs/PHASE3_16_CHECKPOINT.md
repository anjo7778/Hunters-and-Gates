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
