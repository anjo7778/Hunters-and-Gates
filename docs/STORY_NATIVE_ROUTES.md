# Native story routes, continuation and verified recovery

Audited against the current locked **SLR 1.3.3** and **SLR Dungeons 0.34.1-beta**
JARs, plus main `d720e76bd64d4cbbfe2e4fda9c7fdd85fd1d8cee` and the separate
Phase 3.17 history candidate. The bytecode and resource audit establishes API
behavior, not a newly passed Minecraft story playthrough.

## Three different events

| Event | Existing owner and evidence | Meaning |
|---|---|---|
| Initial Cartenon encounter | `net.solocraft.util.CartenonTempleManager`, `CartenonProgressSavedData`, `CartenonGateEntity` | The initial encounter can offer the native choice to become a Player. |
| Native Player System | `SololevelingModVariables.PlayerVariables.Player`, read through `NativeHunterAccess.isSystemPlayer` | The existing SLR progression flag. The story module must not assign it. |
| Return Double Dungeon trial | `fr.saruki.slrdungeons.trial.StatueTrialHandler` | A later combat trial, normally unlocked at native level 60; its configured requirement is read from the provider. Its `SystemAuthority` reward is distinct from the original Player flag. |

The earlier proposed sequence that treated the addon Architect's defeat as the
initial Player-System grant conflated these routes. The implementation must
observe them independently. Return-trial authority does not establish a new
human rank, true family Authority qualification, or God qualification.

## Initial encounter: actual existing path

The normal SLR route observes native boss completion in dimension paths
`dungeon_dimension_d`, `dungeon_dimension_c`, `dungeon_dimension_b`,
`dungeon_dimension_a`, `dungeon_dimension_s`, and `dungeon_dimension_snow`.
`CartenonProgressSavedData.recordDungeonClear` deduplicates distinct dungeon
tags. A new player's native target is 1–3 distinct eligible clears, deterministically
chosen from their UUID and persisted. The public native API does **not** expose
the current clear count or saved target. The journal therefore does not display
a reimplemented counter or presume that every addon dungeon counts.

`CartenonTempleManager.onDungeonBossDefeated` owns the eligible participant
checks, native instance allocation, gate offer, and actual gate spawn. The
separate `StoryModeIntroManager` handles SLR's scripted introduction; it is not
the same control as the Hunter Society starting-era selection. Existing
`StoryModeIntroManager` recovery methods repair its own missing boss/gate stages;
they are private and must not be called as an unrestricted retry API.

An initial `CartenonGateEntity` has an allowed-player set, an instance identity,
persistent entity save data, no distance despawn, and no timed expiry in its
own tick method. Interaction calls the existing `enterGate` route. A journal
sighting must come from a loaded gate within 32 blocks, visible to the player,
whose audience includes that player and whose native instance matches the
player's saved initial offer. No chunk loading or global gate search is used.
Failure to see it later means **not currently observed**, not destroyed or expired.

The native awakening choice requires the real pending-choice flag, temple
dimension and native story-eligibility checks. Its accepted path records
acceptance and sets the native Player flag. The journal observes both facts and
can reopen that already-earned native prompt. The answer still goes through the
original selection screen and native decision handler; journal continuation does
not answer it, set the Player flag or replay boss rewards.
An existing Player flag without an accepted encounter receipt is recorded as
existing native progression, not proof that this journal witnessed a victory.
The snapshot also reports the native intro-owner activity and a pending
awakening choice inside the matching native temple instance, so guidance can
defer to the existing prologue instead of directing that player elsewhere.

Native `resolve(playerId, false)` marks the initial choice resolved and declined.
The pinned native normal offer route excludes resolved players. A journal
defer/reopen choice is therefore separate from this native terminal decline.
Do not promise that declining the native System offer is currently retryable.
There is no suitable public native recovery API for arbitrary ordinary-route
offers. The bounded recovery service below supplies an integration for a gate
whose identity and permanent removal were actually observed. It never infers a
missing gate from an unloaded chunk or invents a fresh eligibility receipt.

## Explicit continuation and lost invitations

`NativeTempleRecovery.status(ServerPlayer)` is a server-thread read-only
projection. Its `Status` enum provides `actionable()` and a short `message()`.
`continueTemple(ServerPlayer)` is reserved for the authenticated player action
and returns `Result(Status status, boolean changed, String message)`. The service
rechecks all native state immediately before acting. Reading the journal and
periodic observation never enter the temple or restore a gate.

| Actionable state | Actual operation |
|---|---|
| `CHOICE_PENDING` | Sends the original native `CartenonAwakeningStateMessage(true)` only inside the player's positive matching temple instance, with the existing pending flag and `canResolveAwakening` approval. No pending/protection/decision field changes. |
| `GATE_READY` | Calls the existing `CartenonTempleManager.enterGate` for an alive, visible, allowed native gate within six blocks and matching the saved positive instance. Native construction, queueing, transfer and entry protection remain native. |
| `OFFER_RECOVERABLE` | Restores one native gate near the player in the Overworld after verified permanent removal, keeping the original owner, full allowed-player audience and native instance. It does not enter it automatically. |

The service receives real entity join and leave events. A gate is recorded only
when its serialized native owner/audience agrees with a positive native instance
and an actual existing `gateOffered` receipt. Two narrow read-only mixins expose
that receipt without exposing the mutable player map or calling the native
record-allocating helper. Finale gates and the separately owned scripted
introduction are excluded from ordinary-offer recovery.

The `huntersgates_cartenon_gate_recovery` SavedData checkpoint stores one canonical
gate identity per instance, its original audience, last dimension/position, and
observed presence. `KILLED`/`DISCARDED` destruction evidence permits a later
explicit recovery request. Chunk unload and dimension transfer record an
unconfirmed state; an absent UUID lookup alone never permits replacement.
Unknown or corrupt checkpoint schemas are retained verbatim and cannot authorize
recovery. A stale original entity that reappears after a successful replacement
is rejected only when its native instance, owner and entire audience match the
canonical receipt. Conflicting native identities pause recovery.

Recovery requires the requester to remain a living Survival recipient with the
same positive native offer, membership in the original audience, no existing
System and no resolved initial decision. A pending choice outside its recorded
temple is preserved and blocks recovery. The service performs an exact loaded
UUID lookup and at most 72 candidate positions within seven blocks of the player,
checking loaded chunks, solid ground, world border and collision. It does not
load search chunks, scan the world, alter terrain, reset the native offer,
allocate a new encounter, change party rights, or restore a declined decision.
A canceled entity insertion restores the original lost-gate checkpoint so that a
later safe retry remains possible.

Loaded native gates from older saves can acquire a recovery receipt through
their ordinary entity join. An older invitation whose gate disappeared before
any gate identity/removal was observed remains unverified; its saved positive
instance alone cannot reconstruct an unknown private audience. The journal
continues to show its last sighting without manufacturing evidence of destruction.

## Return trial: existing path

`StatueTrialHandler.onPlayerTick` periodically checks the native hunter level
against `requiredLevel(Level)` (`slrStatueTrialLevel`, fallback 60), unlocks the
trial and provides its reusable Commandments Tablet. The native tablet recipe
also exists. Native `enter(ServerPlayer)` retains difficulty checks, occupancy,
incompatible-activity checks, arena creation and return handling. The journal
should direct players to these existing controls.

Return-entry evidence requires the recorded native trial occupant to be physically
inside the saved Overworld hall bounds. The provider's `inTrial(Player)` alone
also includes queued construction and is not sufficient evidence of arrival.
The snapshot separately reads the exact native persisted
`slrdungeons_trial_unlocked` and `slrdungeons_trial_cleared` flags. The observer
reads those flags without calling getters that lazily insert player metadata.
`SystemAuthority.held(Player)` reads a different `slrdungeons_system_authority`
flag and is not used as initial System completion evidence.

The dungeon expansion already includes Architect cinematics, English and French
voice assets, narrative/music playback and a private System scene. Reuse those
owners during their scenes. Their existence does not establish a new original
campaign, complete NPC voice coverage or compatible face/lip animation.

## Era integration

The four saved starting-era IDs remain `FIRST_AWAKENING`, `DEVELOPING`,
`ESTABLISHED`, `VETERAN`. The roadmap requires First Awakening to retain ordinary
modern civilian cities, transport, government and services while Hunter-specific
institutions develop from early conditions. This is a founding-owner requirement;
reading the era does not implement that institutional maturity. No era grants the
player native levels or rewards, and Cartenon has no calendar lock on an era change.

The existing history owner exposes
`NativeChronicleRuntime.configured(MinecraftServer)` and
`WorldChronicle.initialEra()`. `NativeStoryBridge.eraId` reads that configured
**starting era** when its classes are present. No history configuration, absent
optional Society, or an incompatible API returns no era; it never invents
Established as a default. `WorldChronicle.recognizedEra(regionUuid)` is the
separate regional-development view and is not fabricated by the story module.
Calamity, Transcendence and Divine remain proposed crisis/story progression
labels rather than extra saved-era ordinal values.

The reconciled main source `86bfb6838065cc5703cf5fb989d1bc70b76e7c15` contains
those exact APIs and the existing founding owner. Its creation screen now retains
the selected era through its local draft and the existing atomic generation/history
transaction. The ordinary creation screen offers all four eras and defaults
to Original / First Awakening / Small (1,000), with an explicit Legacy mode.
The same default applies when its editor is not opened. New original drafts freeze
`EraFoundingPolicy` in the existing native generation transaction. Its saved
values drive the native actor/guild and Civic/Life projections; the picker alone
is not evidence that those projections have passed fresh-world acceptance.
Existing version-one settings retain their exact bytes and policy-free behavior.
See [ERA_FOUNDING_POLICY.md](ERA_FOUNDING_POLICY.md) for the binary contract,
actual source ownership, generated-history provenance and acceptance limits.

`StoryEraNativeGameTests` covers four explicitly labelled persisted-existing-world
contexts on the real `HunterSocietySavedData` owner. Each fixture installs the real
`WorldChronicle.existingWorld` record, checks the production adapter, serializes and
loads through the native save codec, then checks the genuinely deserialized record
through the same production adapter. It restores the previous native snapshot in
`finally`. These fixtures prove neither original-world roster founding nor its UI
authorization. They do not seed synthetic classes under the history owner's API.

`NativeEraFoundingPolicyGameTests` separately exercises new policy-bearing
generation/history transactions and the real native save codec for all four
eras, rejects a mismatched history before either owner changes, and preserves
unknown future policy bytes. Its native identity fixture verifies exact saved
UUID and committed founding cursor membership, including reload and foreign
same-name rejection. These are explicitly detached save-owner fixtures; they do
not substitute for a rendered new-world creation or population test.

## What this adapter does and does not certify

`NativeStoryBridge.observe(ServerPlayer)` reports native snapshots only on the
server thread. The native SavedData accessors may load their existing
records or allocate an empty in-memory container; observation does not append
progress entries or mark native outcomes. The optional dungeon classes are
isolated behind a mod-presence check, so their absence leaves the core journal
usable. No authority, permission, rank, learned power, XP, currency, damage,
item, encounter settlement or System grant is performed by this bridge.

The observer and recovery GameTests use explicit native fixtures to check
independent flags, unchanged native records, private gate audiences, instance
identity, local observation, physical return-hall admission, optional-provider
absence, permanent removal versus unload, saved receipt reload, stale duplicate
rejection, spawn-denial rollback, and original native prompt transport after
serialized player reconnect.

`StoryNativeRouteGameTests` separately exercises the native acquisition chain.
Its fixture prepares a Survival login, existing Sans ownership, safe ground and
registered native boss encounters. Actual attributed damage then kills tracked
native Ancient Golems, letting the existing death listeners and completion owner
earn the native 1–3-clear invitation. The test requests native gate entry, waits
for the original temple generator and transfer, obtains the pending choice
through native lethal-damage handling, and answers through the original native
selection handler. It checks native acceptance/System and preserved Sans
ownership without directly setting an offer, clear, pending choice or System
flag. Controlled fixture damage is integration evidence, not difficulty balance
or a rendered human playthrough. Test execution results belong to the exact-head
verification receipt; authored test source alone is not a passing result.
