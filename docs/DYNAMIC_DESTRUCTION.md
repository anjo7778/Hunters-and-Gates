# Dynamic destruction and reconstruction

> Development implementation for Minecraft 1.21.1 / NeoForge 21.1.259.
> This guide covers the recorded-damage core and optional city funding bridge.
> Current validation and integration status are tracked in
> [PR #202](https://github.com/anjo7778/Hunters-and-Gates/pull/202).
> This work does not activate a new release in the live pack.

## Enable it for a world

Destruction is opt-in. Existing saves and the default new-world policy start in
`OFF`. Open **Hunters & Gates Settings → Destruction** from the pause menu, or
the corresponding Destruction tab during world creation. Choose a mode, the
supported attack sources, property behavior, automatic public repairs and repair
delay. Use **Apply changes** in a running world or **Use for this world** during
creation. Closing the screen does not apply an unfinished draft.

The saved policy belongs to the world. The world owner or an operator with
permission level 2 can change it; other players can inspect it. Server replies
include the current revision, and a stale draft must reload before applying.
The creation draft is bound to the selected save and creating player.

| Mode in the UI | Command value | New attack terrain effects |
| --- | --- | --- |
| Disabled | `off` | No destruction requests admitted. |
| Visual only | `visual` | Bounded impact particles; no attack-driven block writes. |
| Limited | `limited` | Reduced physical impacts: hardness ceiling 3 and at most 24 changed blocks per request, subject to the profile's smaller limit. Registered collapse is disabled. |
| Realistic | `realistic` | Physical impacts use the attack profile's material and block limits; registered sections can collapse. |
| Unrestricted | `unrestricted` | Hardness ceiling 100 and up to twice the profile's block limit, capped at 512. Ownership checks, excluded blocks and finite server budgets still apply. |

The default source switches are **Player: On**, **Hunters: On** and
**Monsters: On**; none can change terrain while the mode is Disabled. Registered
private property starts **Protected**. Automatic public repairs start **On**,
but require the actual city services and money described below. The default
repair delay is one Minecraft day: 24,000 game ticks, about 20 minutes at 20 TPS.
The screen offers no extra delay, a quarter day, a half day, and one, two, three
or seven days. Time advances while the world runs.

Changing to Disabled or Visual only stops new physical attack work and
interrupts active structural work. It preserves existing damage, conflict
records and repair jobs. Eligible repairs can still proceed.

Policy and screen contracts:
[`DestructionPolicy`](../addon/src/main/java/com/huntersandgates/destruction/DestructionPolicy.java)
and [`DestructionScreen`](../addon/src/main/java/com/huntersandgates/client/settings/DestructionScreen.java).

## What causes damage

The core receives explicit impact points or fired beam segments. Terrain force
is separate from damage to an entity's health. A dungeon break supplies an
incident identity and actual attackers; announcing a break does not itself
erase an area.

The implemented integration paths are:

- Actually fired single and formation beams, including routed legs and paid
  Sans/Gaster attacks.
- Projectiles at their real collision, and committed Colossus strikes.
- Successful MonsterGuard melee/fire hits.
- Supported escaped native monsters' successful melee attacks and bounded
  contact breaches when obstructed while pursuing a nearby living target.

The monster adapter requires a supported body/profile. Ordinary Hunters and
gate responders do not become wall breakers merely because they are mobs.
Native escaped monsters need the gate-break identity and a matching entity
tag. Managed guards select profiles from their actual species and do not breach
while retreating. Unhooked attacks and arbitrary third-party explosions are not
automatically converted into this system.

Profiles distinguish fragile breaches, heavy impacts, beams, fire and Colossus
strikes. Materials accumulate partial damage before crossing their resistance.
A partial hit uses Minecraft's crack overlay; a completed hit may leave air,
low rubble or scorched masonry. Fragile materials have reduced resistance and
reinforced materials have increased resistance. The block tags
`huntersgates:destruction_immune`, `huntersgates:destruction_fragile` and
`huntersgates:destruction_reinforced` provide the data-driven classifications.
Fragile defaults include glass and appropriate wooden doors, trapdoors and
fences; iron doors are not classified as fragile.

Terrain work is restricted to loaded Overworld positions inside the world
border and build limits. It does not request distant chunks. The server checks
the actual actor, current policy, block permissions and griefing hooks before
a write. Tournament containment and explicit protected zones apply in every
mode. Containers and other block entities, fluids, unbreakable blocks, immune
blocks, portals and spawners are excluded. The damage path does not harvest
the original building materials into drops.

Implementation:
[`DestructionService`](../addon/src/main/java/com/huntersandgates/destruction/DestructionService.java),
[`DestructionProfile`](../addon/src/main/java/com/huntersandgates/destruction/DestructionProfile.java)
and [`DestructionMonsters`](../addon/src/main/java/com/huntersandgates/destruction/DestructionMonsters.java).

## Protecting property

The private-property switch uses the enabled city's actual property records.
It does not infer ownership from a building's appearance or remember who placed
every existing block. The feature branch includes the city services accepted
into main at `86bfb683`; the initial core was built before that integration.

Use `/hgdestruction protect <radius>` for a player build or another area that
must be excluded independently of city ownership. This registers a saved square
around the player's current X/Z position, covering every height in that
dimension. Radius is 1–128 blocks; a world can hold 128 zones. Explicit zones
remain protected even when private-property damage is enabled. They also pause
restoration inside the zone.

When city ownership services are present, registered private/rented property
is excluded unless its damage switch is enabled. An unavailable property
answer from an installed city bridge blocks that work even when private-property
damage is enabled. An unused city lane is recognized only from healthy disabled
or absent generation checkpoints and empty native city records. A city footprint alone
is not treated as proof of public ownership. Restoration of private property
additionally requires an eligible owner or administrator as sponsor.
Sponsorship retains the city's native alteration rules, including restrictions
on shared public passages inside a purchased building.

## Damage records and later edits

The world stores `huntersgates_destruction.dat` in its saved-data directory.
The checkpoint contains policy, damage entries, partial material damage,
attack identities, gate provenance, repair jobs and receipts, protected zones
and registered structural sections. Each damage entry records its incident,
actor, dimension, position, original block state and exact damaged state.

A write is first staged, then confirmed. On later processing, a staged entry
is reconciled with the actual loaded block: the damaged state confirms the
write, the original state cancels an unwritten entry, and another state marks
a conflict. Repair only operates on a damaged entry that still owns its
position and whose exact expected damaged state remains present.

The external-mutation hook gives later block changes priority. A player or
another system replacing a tracked block marks a conflict. Placing a block
and subsequently removing it does not give the old repair job ownership
again. Conflicts are kept for inspection and are not silently restored.
Block entities and inventories are never captured for replay.

This is restoration of individually recorded blocks. It does not regenerate a
chunk, replace a whole city template, or roll a build back to an old world
snapshot. Active impact queues are transient; completed damage and structural
cursors are saved. An unloaded position waits instead of forcing its chunk
to load.

Invalid, future or unreadable checkpoints are preserved and disable this
subsystem's writes. They are not replaced with an empty journal. World-seed
mismatches also prevent normal operation.

Persistence contracts:
[`DestructionLedger`](../addon/src/main/java/com/huntersandgates/destruction/DestructionLedger.java)
and [`DestructionSavedData`](../addon/src/main/java/com/huntersandgates/destruction/DestructionSavedData.java).

## Registered structural collapse

Structural collapse requires an explicitly registered section. There is no
automatic structural scan of every building or free-running physics simulation.

Register an Overworld box with
`/hgdestruction section <min x y z> <max x y z>`. Its lower corners must be loaded
solid supports without a block entity or fluid. The command needs at least
two distinct support corners. The saved section model allows 2–16 supports,
sides no longer than 32 blocks and a total volume no greater than 4,096 blocks.
Sections cannot overlap, and a world can hold at most 64.

In Realistic or Unrestricted mode, an accepted destructive hit on a recorded
support reevaluates the section. Losing at least half of its recorded supports
triggers bounded work through the registered volume, from the top down. Every
candidate still passes the normal block, property, actor and event checks.
The collapse can leave static rubble; it does not spawn a falling-block swarm.

The section keeps its incident, source, actor and cursor across saves. The
actor must remain a valid loaded permission-bearing source. Losing that
authority, disabling physical destruction, disabling the source or switching
to Limited interrupts the job. An owner/operator can explicitly resume an
interrupted section with their own current player permissions. Unloaded target
cells wait. Restoring all supports rearms the section for a future incident.

## When rebuilding is allowed

The repair scheduler checks existing journal entries, rather than creating
buildings on a timer. It requires the configured delay, a loaded target whose
damaged state still matches, a restorable block that can survive there, no
occupant in the target cell, and no nearby active combat threat. It also waits
for that incident's queued damage and active structural work to finish.

Gate incidents require a known native record whose escaped population is
accounted for and whose native response has actually resolved. An unloaded
monster is not counted as dead. An unknown gate incident stays pending, and a
new escape can make a previously clear incident unsafe again. Gate provenance
is persisted so a missed callback cannot turn gate damage into ordinary
local repair work after reload.

Damage without a gate identity is grouped into local combat incidents.
Player-sponsored repair can process these after the delay and local safety
checks. Local incident grouping does not manufacture a native gate-clearance
record. Automatic public repair requires confirmed gate clearance.

The two funding paths use existing money:

| Funding path | Requirements and transfer |
| --- | --- |
| Player sponsorship | `/hgdestruction repair <incident UUID>` creates a saved sponsorship job. The sponsor must be online with the actual Hunter Society wallet available and enough funds when a block is repaired. Each restored block costs one native currency unit. Private-property and placement permissions still apply. |
| Automatic public repair | The optional city bridge must identify a ready, unrented public facility, an eligible existing engineer workshop in the same city, and available money in the actual country's public fund. One native unit transfers from that fund to the workshop's existing cash balance for each restored block. |

Public quotes bind the journal identity, position, facility, property version,
workshop and fee and are revalidated before payment. Missing city classes,
incompatible APIs, unavailable property data, no eligible workshop or no money
leave work pending. The automatic public pathway requires enabled city services
and actual eligible records in the running world.
The bridge does not create a workshop, worker, wallet, reserve or replacement
currency to make a repair succeed.

Payment is reserved immediately before one authorized restoration. A denied
write is refunded when the final block state permits a safe refund. If a
callback or rollback leaves an uncertain result, the debit remains an explicit
pending refund instead of granting both a free restored block and returned
money. The saved journal records payment identities once, tracks spending and
retains unresolved amounts. Sponsorship is not a lump-sum charge for the whole
incident.

Before a public debit, the checkpoint reserves the exact originating country,
workshop, quote and incident against the repair job. An unmatched public credit
cannot replace or discard that origin. After reload, a refund can draw only
from that same workshop back to that same country fund. A changed quote age or
property version does not invalidate a legitimate reversal, but missing native
accounts, insufficient cash or an unsafe block result keep the credit pending.
There is no fallback workshop or synthetic reimbursement. Schema 2 adds these
bounded origin records; an older checkpoint with unmatched public credit and
no recoverable origin is preserved read-only.

These checks cover ordinary in-process settlement and saved-state
reconciliation. They do not provide a crash-atomic transaction across
Minecraft's independent player, chunk and saved-data files.

### Coexistence with the existing city repair owner

The existing city module has a reconstruction observer for explosion
blocks. The new core's direct impact writes do not emit that explosion event.
The bridge refuses automatic public quotes for a cell already owned by a
legacy repair job, or when legacy ownership cannot be established.

The city explosion observer filters its observation copy through
`legacyObservationCandidates` to omit positions owned by this journal.
The exclusion does not alter the explosion's actual affected-block list.
Existing city jobs retain their repair ownership; the destruction scheduler
waits for those positions instead of paying a second repair owner.

Funding and clearance contracts:
[`DestructionFunding`](../addon/src/main/java/com/huntersandgates/destruction/DestructionFunding.java),
[`DestructionCityBridge`](../addon/src/main/java/com/huntersandgates/destruction/DestructionCityBridge.java)
and [`DestructionGateRules`](../addon/src/main/java/com/huntersandgates/destruction/DestructionGateRules.java).

## Commands

The command root is `/hgdestruction`; with no argument it shows status.

| Command | Purpose |
| --- | --- |
| `status` | Show mode, pending blocks, edit conflicts and incident count. Owners/operators also see protected-zone and section IDs. |
| `incidents` | Show up to 20 tracked incident IDs with pending, restored and conflict counts and gate provenance. |
| `repair <incident UUID>` | Sponsor recorded repairs using the calling player's native wallet; it does not bypass clearance or ownership. |
| `mode <off\|visual\|limited\|realistic\|unrestricted>` | Owner/operator: change the saved mode. |
| `player_property <true\|false>` | Owner/operator: allow or exclude damage to registered private city property. Explicit zones remain protected. |
| `protect <radius>` | Owner/operator in world: register a protection zone around the current position. |
| `unprotect <zone UUID>` | Owner/operator: remove a registered protection zone. |
| `section <min x y z> <max x y z>` | Owner/operator in world: register a bounded structural section using its actual lower-corner supports. |
| `resume_section <section UUID>` | Owner/operator in world: resume an interrupted section under the caller's player permissions. Physical player destruction must be enabled. |
| `acknowledge <incident UUID>` | Owner/operator: retire settled history only after pending damage, active jobs and unreturned money are gone. This is not a gate-clearance override. |

Source: [`DestructionCommands`](../addon/src/main/java/com/huntersandgates/destruction/DestructionCommands.java).

## Visuals and the custom resource pack

The mod includes the block models, block states and supporting resources for
`huntersgates:disaster_rubble` and `huntersgates:scorched_masonry`.
Rubble is a low static shape using the vanilla gravel texture; scorched masonry
uses vanilla polished blackstone. Impact debris, smoke, cloud effects and
crack overlays use Minecraft's built-in rendering resources.

The addon supplies these defaults even when no optional resource pack is active.
The visual starter's source and ZIP inventory include matching copies of all
four new blockstate/model files. A later custom art pass can replace their
gravel and blackstone appearance. Changing resource-pack visuals does not alter
server damage, ownership, payment or repair rules. Bespoke destruction art,
larger cinematic effects and a coordinated pack refresh are separate work.

Block definitions:
[`DestructionBlocks`](../addon/src/main/java/com/huntersandgates/destruction/DestructionBlocks.java).

## Work limits

These are admission and scheduling limits from the implementation, not a
measured TPS guarantee.

| Work or storage | Bound |
| --- | --- |
| Default per-server-tick block inspections / mutations | 512 / 64, shared by damage, collapse and restoration |
| Maximum configurable inspections / mutations | 4,096 / 256 per tick |
| Geometry sampling | 4,096 candidate positions per request; impact radius at most 8; beam radius at most 3 and length at most 256 |
| Pending impact work | 128 jobs and 32,768 candidate positions |
| Request admission | 16 per actor per tick and 64 submissions per server tick |
| Impact lifetime | Pending requests expire after 200 ticks |
| Effect emissions | 16 admitted effect groups per server tick |
| Repair scheduling | Every 20 server ticks, scanning up to 32 journal entries and sharing the block budgets |
| Persisted damage / partial damage / attack IDs | 8,192 / 4,096 / 8,192 |
| Repair jobs / payment receipts | 256 / 16,896 |
| Encoded damage ledger | 16 MiB |
| Protected zones / structural sections | 128 / 64 |

The ledger reserves capacity for settlement records. When limits are reached,
new work can be refused instead of evicting unresolved damage or payment
history. Settled incident history can be retired with `acknowledge`.

## Remaining Phase 4.17 work

This branch implements a bounded destruction/reconstruction core. It does not
complete every disaster, city-life or recovery feature in Phase 4.17.

| Follow-on area | Integration still needed |
| --- | --- |
| Infrastructure downtime | Feed damaged road, rail, utility and facility state into the existing city/service owners; close affected routes, schedule detours and reopen only after verified recovery. |
| Civilian response | Connect actual disaster locations to evacuation, shelters, emergency dispatch, hospital care and household/business consequences through the city branch. |
| Physical rebuilding workers | Assign and route existing workers, represent work at the site and coordinate their material/service demands. Selecting an existing workshop as payee does not spawn or animate a construction crew. |
| Insurance and building liability | Define covered property, policies, responsibility, claims and payouts using the existing economy's contracts. Existing death/injury insurance is not repurposed for building damage. |
| Distant simulation | Integrate bounded offscreen incident and recovery summaries with city lifecycle records. The current core changes only loaded Overworld blocks and does not simulate unloaded structural collapse. |
| Automatic structural registration | Register supported sections from real generated buildings and ownership records; ordinary buildings are not scanned into a global physics model. |
| Combined city acceptance | Verify the bridge on the integrated Phase 6 source, including repair ownership exclusions, real budgets and property changes, without replacing existing service owners. Current native and rendered results are tracked in PR #202. |

## Verification status

The branch incorporates accepted Phase 6 main commit
`86bfb6838065cc5703cf5fb989d1bc70b76e7c15`. That integration adds the real city
services, preserves both world-creation settings handoffs and requires a new
combined-source validation. Results below describe the earlier isolated core;
current integration results are tracked in
[PR #202](https://github.com/anjo7778/Hunters-and-Gates/pull/202).

The merged source's 1,127 production Java files and all five destruction native
test holders compile against the exact pinned dependencies. Seven new city
cases cover native ownership, a missing plan, ordinary wilderness, explosion
observation, real gate clearance, conserved public payment and veto/refund
recovery. Their native execution requires the integrated CI run; compilation
alone is not gameplay acceptance.

The runtime and settings implementation was verified at commit
`722e020c27e4beb580a8fc5ece553c52bc109646` in
[CI run 47235976792](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47235976792):

- The full addon build, all 602 unit tests, pack validation and asset verification passed.
- All 740 native tests with Hunter Society passed. All 24 destruction native
  tests appear in the native XML report with no
  failures or skips, including actual paid casts, native wallet restoration,
  external block edits and public-refund NBT preservation.
- All 490 native tests with optional Hunter Society absent passed, including
  all 18 applicable destruction tests. The six native-wallet/gate tests are
  deliberately excluded in that mode.
- The focused pure Java suite contains 41 passing tests. The 20 asset tests and
  the complete 82-record asset verifier also passed.

Settings use a session revision that advances only when the immutable policy
changes. Ongoing attacks, block journals and payment records cannot make the
owner's form perpetually stale during combat. A separate native settings test
checks this behavior and passed in both native modes.

The independent [PR client run 47235985676](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47235985676)
used merge commit `cd166a3e40b4d8986a16b01fa6397d9eb80cb21a`, whose complete Git
tree matches `722e020c`. Its rendered gameplay suite passed 5,465 checks,
including the Sans Eye probe that timed out in the push run. Its later optional
ZIP assembly exposed the starter builder's stale file inventory. The builder
now explicitly includes the four destruction blockstate/model files and retains
the exact runtime-copy checks. That packaging correction changed no Java code
or runtime resources. The subsequent Phase 6 integration is a separate source
change and does not inherit the earlier commit's runtime acceptance.

These results establish the tested initial core. Public workshop integration
requires the combined-source acceptance, and the other city follow-ons listed
above remain separate development work. No live release is implied.
