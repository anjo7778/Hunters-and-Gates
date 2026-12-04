# World power settings and NPC mastery candidate

**Future policy amendment:** [Infinite Evolution](INFINITE_EVOLUTION_EXPANSION.md)
accepts earned beyond-X NPC progression and separately configurable rare NPC
System users. It preserves family availability, ownership and saved mastery
controls. Statements below about the X ceiling and player-only System describe
the earlier runtime; this design branch does not alter its implementation.

This is part of the combined source candidate on PR #5. The repository manifest
and lock now pin the starter-kit pack to `0.4.0-alpha.1`; merging, release publication and pack activation are
separate gates. This document describes implemented contracts. Exact completed
validation is recorded on the PR, not inferred from a successful compilation.

## Three independent controls

The native world-creation screen has a Hunters & Gates tab. In a running world,
ESC > Hunters & Gates Settings opens the same three-page editor:

| Page | Controls | Effect on existing characters |
|---|---|---|
| Power availability | Shared, Worldwide Unique, Player Exclusive or Disabled; owner reservation for Unique; explicit restricted NPC opt-in | Existing saved families remain owned. New acquisition and explicit replacement must pass the current rules. |
| Awakening odds | Separate player/NPC rarity pools and family weights; owner first-awakening mode | Existing families, native classes, ranks, XP and potential are not rerolled. |
| NPC mastery | Global Restricted/Balanced/Unrestricted mode and per-family overrides | Earned stages remain saved; newly disallowed NPC abilities and their ongoing effects are suspended. Player powers are unaffected. |

The editor follows the catalog. It shows all 74 family entries and identifies
unimplemented entries, whose controls are disabled if later added. All current
74 families have authored executable kits. New default rules give zero random
weight to families marked `automatic_awakening=false`, preserving the original
four-family random pool with its availability restrictions. The owner can select
an implemented family explicitly or configure positive weights, subject to
availability/ownership and NPC capability; existing saved rules are preserved.
Managed NPC Kinetic uses confirmed native blocks and the fatigue/action adapter.
Adding a settings row alone never implements an ability.

Creation drafts are associated with their exact screen, confirmed save directory
and player UUID. The integrated server consumes a draft before initializing a
new overworld. It cannot replace the settings of an existing world or spill into
a different world. Leaving the creation screen cancels its draft.

In-game edits remain local until Apply. The server checks the owner UUID, the
policy and the submitted revision. A stale edit keeps the user's unsaved draft
and asks them to explicitly reload current settings. The same revision also
tracks ownership changes, so an acquisition while editing can produce a
conflict. That conservative behavior prevents an obsolete ownership view from
being silently accepted. A paused singleplayer editor can still exchange the
request/reply packets with its integrated server.

## Authority and acquisition

Only the integrated world's actual owner UUID may edit these settings. A LAN
operator does not gain ownership by having permission level 2 or 4. Dedicated
servers expose a read-only view in this singleplayer-first candidate. Diagnostic
assignment commands also require world ownership and ordinary command permission;
there is no client-supplied owner identity or bypass through the editor.

The common server policy is used by:

- First player family assignment after native SLR awakening.
- Managed Hunter Society profile binding.
- Unmanaged native hunter entity enrollment.
- Explicit player-family replacement.

Future copying, theft, dual awakening and fusion must enter this authority too;
those acquisition mechanisms are not implemented by this checkpoint.

A valid old raw family identifier is imported before considering a new draw,
even when the catalog no longer contains it or its acquisition is now disabled.
Unknown families stay saved and inactive. Ambiguous legacy holdings are
preserved instead of choosing a winner. Empty eligible pools leave the actor
unassigned; they do not fall back to Sans, an unavailable kit or a weaker rarity.
Later normal enrollment can retry an unassigned actor if settings change.

### Availability

- **Shared:** multiple eligible holders may acquire the family.
- **Worldwide Unique:** one indexed holder across the save. Owner reservation
  additionally excludes NPCs and other players from a new claim.
- **Player Exclusive:** players may acquire it; NPCs may not. This is independent
  of uniqueness and does not mean only the singleplayer owner's UUID.
- **Disabled:** no new acquisition. Existing ownership and usable player skills
  are retained.

Sans, Predator, Ultra Instinct, Limitless, Probability, Reality, Time, Ability
Theft, Copy, Cursed Energy, Shrine, Ten Shadows and Saiyan default to Player
Exclusive and require explicit NPC opt-in even if their rarity is edited. Their
NPC family weight also defaults to zero. Both eligibility and a positive weight
are needed for a random NPC draw. Planned kits remain unavailable regardless of
these values.

### Two-stage awakening odds

First filter by implementation, actor capability, availability, restricted
opt-in, uniqueness and reservation. Draw an eligible rarity pool, then draw a
family within that pool using its configured actor-specific weight. Sorting
stable IDs and deriving the draw from world seed plus typed character UUID make
the result independent of catalog iteration order. Rank, current strength and
hidden aptitude are not draw inputs.

Default raw rarity weights are:

| Pool | Player | NPC |
|---|---:|---:|
| Common | 6000 | 7000 |
| Uncommon | 2500 | 2400 |
| Rare | 1000 | 500 |
| Epic | 400 | 95 |
| Restricted | 100 | 5 |

The corresponding full-pool proposals are player 60/25/10/4/1 percent and an
NPC restricted pool of 0.05 percent. **Actual odds renormalize over eligible,
nonempty pools.** With the original default random pool, configured family weights and actor
capability limits, those proposals are not exact observed percentages. The editor displays
base eligible odds, including claimed/reserved unique families, and states that
native class eligibility further filters NPC draws. Zero is a valid weight, and
zero across the eligible pools means no random assignment.

For the pinned runtime, new managed Kinetic assignments require native Tanker,
Fighter or Assassin: only these classes have a verified block producer. Native
Mage/Healer wards and Ranger dodges cannot charge it. Unmanaged NPCs have no
verified Kinetic guard integration and are excluded from new Kinetic draws. These
capability checks happen before selection and ownership claims, including pending
migrations with no family. Existing and legacy families, plus previously committed
ledger holdings recovered after a missing character save, are preserved. This
capability restriction can expand when another real guard source is implemented.

The owner can choose Random, a selected Rarity, or a selected implemented Family
for their first assignment. A chosen rarity still uses positive family weights;
a chosen family bypasses random weights. Both remain subject to availability
and ownership. None of these settings changes native starting rank or grants
awakening, the System, XP or mana.

## Persistent worldwide ownership

`huntersgates_world_powers.dat` in the overworld holds one versioned policy and
one typed ownership ledger for every dimension. Keys distinguish player UUIDs,
stable Hunter Society profile UUIDs and unmanaged hunter entity UUIDs. A proven
transition from a temporary presence to its stable native profile transfers
that identity without inventing another holder. Logout, dimension travel,
presence disposal and death do not automatically release claims. An authorized,
validated replacement releases only that holder's prior claims.

A normal world save/rejoin retains the policy, revision and holdings. Acquisition
commits on the server thread before character assignment, allowing a missing
character-side assignment to recover from the ledger without a second draw.
Managed native bindings and assigned migration records are also observed at
server startup without materializing NPC entities.

For worlds predating this ledger, unloaded player/entity/chunk tags cannot all
be proven absent by inspecting loaded hunters. These worlds preserve existing
powers but **block new Worldwide Unique claims** and say so in the editor.
Duplicate legacy unique holders remain recorded; the addon does not silently
pick one, delete another or advertise a complete old-world census. An explicit
complete reconciliation/reset workflow is future work.

Malformed, future-version or capacity-incompatible saved data is preserved in
quarantine. New acquisition, policy changes and NPC custom effects pause. The
original raw tag is retained; a compressed file that cannot be read is left
untouched. Catalog additions get defaults without erasing configured/retired
rows. If their combined count exceeds the 256-family bound, loading preserves
the original policy instead of crashing startup or dropping old settings.

This candidate does **not** provide a crash-atomic transaction across the world
ledger, native profiles, player saves and region chunks. A hard crash or disk
failure between Minecraft's separate saves can leave those records at different
checkpoints. Normal save/rejoin and conservative upgrades are tested; a durable
journal or complete recovery census is needed before promising uniqueness after
arbitrary partial-save failures. Do not describe the current in-memory atomic
claim as a cross-file crash guarantee.

## NPC mastery without another XP system

Managed hunters use their existing authoritative native level. The addon records
only the highest earned stage observed; it never grants a separate mastery XP
currency or changes the native level to satisfy a power requirement.

| Stage | Native level first earning it | Balanced aptitude needed to permit it |
|---|---:|---:|
| Beginner | 1 | 1 |
| Intermediate | 21 | 21 |
| Advanced | 41 | 41 |
| Expert | 61 | 61 |
| Master | 81 | 81 |
| Transcendent | 100 | 95 |

Balanced uses the hunter's captured native mastery aptitude from the growth
extension, not current rank or the human rank ceiling. Restricted uses the
configured Beginner-through-Master cap. Unrestricted removes that aptitude cap
but still requires an earned stage. A per-family rule overrides the world
setting; otherwise it inherits the global default, Balanced. Unmanaged entities
without authoritative managed training remain at Beginner.

The original seven abilities retain these NPC requirements; other authored
starters declare their required stage in the catalogue:

| Ability | Required NPC stage |
|---|---|
| Bone Barrage | Beginner |
| Shortcut | Intermediate |
| Gaster Blaster | Advanced |
| Lightning Mantle | Beginner |
| Arc Lightning | Intermediate |
| Spirit Arsenal | Intermediate |
| Kinetic Release | Beginner; requires energy from a confirmed native block |

The same checks guard native AI choice, direct casts, shared runtime helpers and
active constructs, visuals, defenses, buffs, debuffs, summons and pulses. Lowering
a cap removes only newly disallowed addon effects; allowed lower-stage effects
and another source's potion contributions remain. Restoring a cap restores
eligibility without deleting earned mastery or granting a fresh cooldown.
Native fatigue, global action delay, targets, costs and cooldowns still apply.

An XP callback can occur synchronously inside an attack. Its newly earned stage
is merged into the cooldown/resource commit, so a killing blow cannot overwrite
progress or skip payment. Schema-1 native power state migrates to the versioned
earned-mastery field while preserving family, potential and saved deadlines.

Power mastery is independent of Hunter rank. Human NPCs still stop at X, and
NPCs never receive the player's System. A Transcendent stage marker is not a
Transcendent ability kit: autonomous Sans defense, primordial flames, advanced
spatial control and the other family-specific evolutions remain planned.

## Verification and remaining scope

The candidate adds focused coverage for deterministic eligible draws, exact
policy codecs and network bounds, typed conflicting ownership, corrupt/future
save quarantine, catalog growth, stale revisions, owner authority, safe family
replacement, native earned mastery and selective effect cleanup. Native tests
also run without optional Hunter Society.

The rendered fixture drives the actual fourth world-creation tab and editor,
starts its confirmed world, opens the pause-menu entry, edits native widgets,
submits real Apply/Reload payloads, rejects a stale edit while preserving its
draft, and saves/rejoins the world. It captures all three settings pages and
retains the existing player/NPC combat evidence. Test-only controlled server
mutations create the revision conflict; they are not production client APIs.

Remaining work includes individual family design catalogues and ability kits,
family-specific Transcendence, fusion/dual awakening, more autonomous behavior,
player mastery design beyond the existing native skills, color/effect controls,
full old-world ownership reconciliation, crash recovery, large-population
profiling and human camera/combat acceptance. This checkpoint does not declare
all of Phase 2.5 or Phase 3 complete.
