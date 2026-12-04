# Infinite Evolution expansion — implementation status

**Checkpoint: complete accepted design package; runtime implementation pending.**

Branch: `planning/infinite-evolution-living-time`

Source baseline: `86bfb6838065cc5703cf5fb989d1bc70b76e7c15`

User approval: add everything discussed in this conversation on its own branch.

The [overview](../../INFINITE_EVOLUTION_EXPANSION.md) and its three detailed
contracts record all proposed systems. [defaults.json](defaults.json) stores
the intended future new-world preset. Its location under `docs/` is deliberate:
neither the addon nor Test Studio consumes it as a live configuration.

## What this checkpoint completes

- Records all 25 feature groups in the overview, including the original
  supernatural-gameplay suggestions and the later NPC, monster, criminal,
  time and history discussion.
- Records the selected **60/35/5/5-minute clock**, totaling **105 minutes**.
- Specifies uncapped earned NPC/monster progression, separate rank and mastery,
  talent without a permanent ceiling, and eligible progression beyond X/God.
- Specifies ordinary NPC growth separately from optional rare NPC System users.
- Records all three mastery policies, monster difficulty modes, offline modes,
  and independently configurable conflict settings.
- Preserves player-exclusive powers, selective Authority eligibility and
  discovery-only Omega/God equipment.
- Specifies normal elapsed combat/vehicle timing, offline progression disabled
  by default, campaign participation and availability protection, and bounded
  time-skip processing.
- Audits existing growth, codec, transport, workshop, ecology and history owners;
  identifies the migration from X-capped growth and multiple source clocks.
- Defines staged implementation and native acceptance requirements. Earlier
  illustration numbers and unverified story/voice claims are not treated as proof.

## Feature status

| Feature group | Specification | Runtime integration for this expansion | Gameplay verification |
| --- | --- | --- | --- |
| IE-01..04: NPC progression, learning and lives | Recorded | Pending | Pending |
| SU-01: Optional NPC Systems | Recorded; off in intended preset | Pending | Pending |
| ME-01..03: Monsters, Gates and difficulty | Recorded | Pending | Pending |
| RS-01..04: Evil people, guilds, conflicts and rivals | Recorded | Pending | Pending |
| SE-01..02: Supernatural combat and techniques | Recorded | Pending | Pending |
| LE-01 / PD-01: Legendary encounters and personal dimensions | Recorded | Pending | Pending |
| EQ-01 / DG-01: Artifacts and dungeon rules | Recorded | Pending | Pending |
| LS-01 / AV-01: Lifestyle and presentation | Recorded | Pending | Pending |
| BG-01: Beyond-God development | Recorded | Pending | Pending |
| LT-01..02: Clock, skips and offline modes | Recorded; exact clock selected | Pending | Pending |
| HS-01 / WS-01: History and simulation | Recorded | Pending | Pending |

Existing components may already implement portions of related gameplay. These
rows describe **acceptance of this expanded scope**, not a claim that existing
NPCs, transport, history, equipment or the player's powers are absent.

## Settings interpretation

The four clock durations are the user's explicit numerical selection. The
remaining booleans and policies are intended defaults derived from the accepted
design. They remain configurable where the contracts say so.

NPC System users are included as an optional feature and default off. Rarity
and population limits remain uncalibrated. Complete NPC Authority eligibility
is permitted by the intended expansion preset for compatible families and
earned trials; existing saved restrictions stay effective until adoption.

`null` has a field-specific meaning:

| Field | Meaning |
| --- | --- |
| NPC/monster `level_cap` | No designed level cap; native numeric representation still requires validation |
| Offline `max_catch_up_calendar_days` | No cap selected; enabled offline processing cannot start until a positive finite cap is chosen |
| NPC System probability/population limit | Not selected; the enabled option requires both to be specified |
| Calendar schema, talent/evolution/conflict balance, simulation work budget and maximum skip duration | Design/measurement still required; no runtime value is implied |

An unselected runtime budget is never interpreted as infinite CPU work. A
runtime implementation must validate the capability, units and range of each
setting in addition to any structural schema checks.

## Validation of this design checkpoint

Completed checks for the design files:

- Parsed both JSON files with duplicate-key and non-finite-value rejection;
  the JSON Schema is valid and the intended preset satisfies it.
- Verified the exact 60/35/5/5-minute selection, 105-minute sum and 126,000-tick
  nominal cycle, plus disabled offline progression, uncapped NPC/monster design,
  optional NPC Systems off, no player-relative scaling and campaign protection.
- Checked all 25 unique feature-group identifiers and 55 relative document/source
  links in the new Markdown package.
- Reviewed the complete discussion scope and cross-document consistency;
  included the annual-tournament and daily-service scheduling details found
  during that review.
- `git diff --cached --check` passes. The twelve changed files are confined to
  `README.md` and `docs/`; no source/configuration deletion is included.

These are documentation and settings-snapshot checks. No new Minecraft runtime,
full build, native test, rendered gameplay, installed-world migration or release
acceptance was executed or claimed for this checkpoint.

## Next implementation gate

Begin with E1 in the [implementation sequence](../../INFINITE_EVOLUTION_EXPANSION.md#7-implementation-sequence):
audit exact native numeric ranges and owners, define a versioned NPC migration,
map calendar consumers and protect actual campaign dependencies. The clock and
progression adapters then receive separate focused implementations and real
Minecraft verification before combined integration.

The source branch is a reviewable checkpoint. A merge, release, managed-pack
activation and changes to an existing world are separate later operations.
