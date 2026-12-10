# Alpha 1 native preservation corrections

The original hosted native run `4a4e871f-a883-4cff-91ff-2a682cfef4eb` at source
`900930537` reported three class/NPC preservation failures on 2026-12-10. This
review explains the narrow corrections; it does not convert that failed run
into a pass. The complete expanded inventory requires a fresh exact-source run.

## Deferred Soul Warden selection

The failed assertion was the full `Snapshot` comparison after the real native
selector received `huntersgates:soul_warden`. `JudgmentVesselClaim.select` wraps
the native selector and can run before its injected release-admission guard.
Its refusal path called `JobChangeQuestManager.requestSelectionScreen` even
when the Alpha release policy had already made Judgment unavailable.

Inspection of the pinned SLR 1.3.3 bytecode shows that the screen request calls
`selectionOpenReady` for a selection-pending, point-qualified player. That
method calls `persistentPlayerData`, which creates a missing `PlayerPersisted`
compound; it also removes an elapsed selection-open timestamp when present.
The fixture deliberately has native selection eligibility and no such persisted
compound, so reopening the screen is not a read-only refusal.

The wrapper now checks the existing release policy before requesting native
selection UI. It reports the deferred route and returns without calling the
screen helper or the native selector. The original legacy-profile behavior,
native claim owner and historical identity recovery remain unchanged. The same
full capability, persistent data, claim ledger, inventory and legacy attachment
comparison remains required. Its failure message now identifies changed keys
without excluding any field from equality.

## Historical native player identity

The player roundtrip test constructed the restored player with a fresh random
`GameProfile`. In the mapped NeoForge 21.1.259 Minecraft source,
`Player.readAdditionalSaveData` restores the UUID from that authenticated profile
after reading entity NBT. Loading one profile's NBT into a different profile
cannot prove preservation of the original player identity or its UUID-owned
claim.

The test now uses `TestHunters.reopenIdentity(helper, original.player.getGameProfile())`,
provided by the companion fixture correction `fa0184f167c0f7f8c892e26eb6e6b4636a774574`.
This constructs a distinct native Survival player with the same profile and a
fresh native capability; the original player NBT supplies its gameplay state.
No UUID assignment, job assignment or claim repair is used to prepare the
restored object. The original UUID, stored Vessel, complete-state and
login/respawn reconciliation assertions remain intact. This is still an
in-process serialization component, not a whole-process saved-world reopen.

### Historical earned native skill kit

The later hosted source `1a4731c47e7a2a53da4f263cee2190c49198c45d`, workflow
`48629490760`, completed all 68 native components in run
`3a54cecb-c54d-4323-b086-f88f006ec682`: 67 passed and this historical-player
case failed. Its original summary and XML report Christopher Reed's `Plist`
changing from `.` to `Fire Charge,Meteor Rain,Fireflies,` during login/respawn
reconciliation. The original artifact is `16448723117`, ZIP SHA-256
`0fe0dbd00add1590aaba8ccc3942fef8f0383e7d75c21e0102e1fdb05fc7ad1a`.
Those results remain attached to that source and do not qualify a later fix.

Inspection of the pinned `SLR1.3.3.jar` (42,573,194 bytes, SHA-256
`06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb`)
establishes the original ownership chain:

`VesselManager.onPlayerLogin/onPlayerRespawn` calls
`reconcileExistingPlayer`, which calls `assignPlayer(false, false)` and then
`applyDefinition`. That method always calls
`VesselProgressionManager.reconcileEntitlements`; the second boolean controls
automatic authority, not whether earned job skills are synchronized. The
entitlement owner runs native progression reconciliation and
`JobSkillManager.syncJobSkills`. For Christopher Reed, native `unlockedSkills`
includes Fire Charge immediately, Meteor Rain at level 65 and Fireflies at
level 85. A declared level-100 historical identity therefore needs all three.
The job-skill owner merges the current earned kit with existing non-job skills,
removes stale job-owned skills, and writes
`sololeveling:last_synced_job_skills` to native persistent data.

The fixture had supplied the saved identity, level and claim directly but left
the constructor's empty skill list. This is an incomplete fixture for exact
preservation of an already initialized historical save. No production owner,
native entitlement rule or release admission rule is changed. The fixture now
calls the original entitlement owner before the original save, checks the
specific Christopher kit, and verifies that a real previously learned ordinary
Fighter skill and its occupied slot remain present. Nonzero XP, private gold,
mana and inventory contents make the preservation comparison substantive.
During this explicit initialization, the complete comparison permits only the
native skill-list output and its known synchronization marker; all other
native, persistent, claim, inventory and legacy-attachment fields must match.

After initialization, a second reconciliation must preserve the complete
snapshot without any excluded field. The test then requires exact equality
immediately across actual player NBT load, after native login and respawn, and
after the existing same-identity repair API. `Plist`, every equipped slot,
resources, the whole claim ledger and unknown legacy data remain part of every
comparison. The restored object still comes from `TestHunters.reopenIdentity`
with the original authenticated `GameProfile`; no post-load normalization is
performed before the load-preservation assertion. This remains a declared
historical compatibility fixture, not an acquisition or survival receipt.

### Native empty Shadow roster initialization

The later local source `49eb9fc7ef7081d512b29d633623981a327601b6`, run
`2dd35844-b224-463b-8f25-a25d2a57c55e`, completed all 74 native components:
73 passed and this historical-player case failed during its **pre-save
entitlement setup** for Christopher Reed. The original diagnostic reports only
`sololeveling_shadow_monarch` changing in persistent data; native capability,
claims, inventory, family and legacy progression did not differ. Preparation
completed all 65 columns in 278,698 ms with no retained tickets. This failed
source remains historical evidence, not acceptance of the correction.

The same pinned SLR archive establishes that the additional
`VesselProgressionManager.unlockedSkills` observation is read-only: it reads
the capability, computes the level-qualified list and returns an immutable
copy. The initialization comes from the real entitlement path instead:

`reconcileEntitlements` calls `JobSkillManager.syncJobSkills`, whose
`skillsForEntityJob` checks `ShadowMonarchManager.hasAssignedGrandMarshal` for
every server-side player, including non-Shadow jobs. That public native owner
calls `ensureRoster` and `root`. With this fixture's zero legacy shadow counts,
they create empty `shadows` and `formations` lists, set `rank_schema` to 3 and
derive `shadow_level_cap` as 40 from native level 100. No Grand Marshal is
assigned. This compound is the native roster container, not a Shadow Vessel
identity, earned shadow, job claim or free skill.

The fixture now calls that same public native owner before taking its
entitlement baseline. It first requires the declared fixture to have no roster
to replace, then checks that the owner returns false and creates **exactly**
those four expected fields. A complete snapshot comparison permits only that
specific initial compound; it does not copy an arbitrary observed compound
into the expectation or write the fixture's persistent data directly. Every
other native field, claim, inventory item and unknown legacy field must remain
identical. The existing vanilla XP, health and food checks span this setup too.

The subsequent entitlement, repeated-reconciliation, actual NBT load,
login/respawn and same-identity recovery comparisons retain the **entire**
initialized Shadow compound with no field exclusions or normalization. The
Christopher unlocked-skill observation now has an additional full-state
comparison of its own. All prior learned/equipped ordinary skills and resource
checks remain required. No production owner, progression gate, inventory
count, case deadline or acceptance scope changes.

The corrected holder, the current exact-state diagnostic helper and the
same-profile `TestHunters` helper compile with Java 21 against the actual
202-entry mapped runtime classpath. No native runtime pass is claimed for this
correction; the complete 74-case inventory still needs fresh execution.

## Historical NPC claim repair

The NPC fixture manually supplied level, potential, awakening power and ceiling,
then serialized the constructor's uninitialized derived power/economics. The
native profile loader clamps saved power to at least one, and the existing
growth decoder invokes `HunterProgressionRules.recalculatePower`. In the pinned
Hunter Society bytecode, that owner derives `power` and calls
`GuildEconomyRules.refreshHunterEconomics`, which updates the derived salary,
market value and economy version. The previous comparison spanned decode plus
claim repair and could attribute these known initialization changes to repair.

The fixture now calls that same native recalculation before its first snapshot.
The test additionally requires full encoded/decoded equality immediately after
native load, before attempting claim recovery. It retains full equality after
claim repair, exact sovereign/retainer equality, duplicate-ledger stability and
canonical-identity preservation. No NPC production logic or saved-owner rule is
changed, and no derived or historical field is removed from the comparison.
Bounded changed-key diagnostics identify the stage and field if a real remaining
serialization or recovery defect appears.

## Verification boundary

The changed production wrapper and both Alpha test holders compile with Java 21
against the actual cached mapped runtime and the companion same-profile helper.
Source inspection establishes why the previous fixture inputs or refusal path
could not satisfy their assertions. Only a fresh original native result can
establish that all required cases now pass; no native runtime pass is claimed by
this correction note.
