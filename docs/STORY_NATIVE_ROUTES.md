# Native story routes and observation contract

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
acceptance and sets the native Player flag. A journal can observe both facts;
it cannot execute the choice, grant the flag, mint a gate or replay boss rewards.
An existing Player flag without an accepted encounter receipt is recorded as
existing native progression, not proof that this journal witnessed a victory.
The snapshot also reports the native intro-owner activity and a pending
awakening choice inside the matching native temple instance, so guidance can
defer to the existing prologue instead of directing that player elsewhere.

Native `resolve(playerId, false)` marks the initial choice resolved and declined.
The pinned native normal offer route excludes resolved players. A journal
defer/reopen choice is therefore separate from this native terminal decline.
Do not promise that declining the native System offer is currently retryable.
Recovering a genuinely lost unentered gate while preserving its original
audience and instance needs a separately verified recovery integration. There
is no suitable public native recovery API for arbitrary ordinary-route offers.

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
`ESTABLISHED`, `VETERAN`. First Awakening retains ordinary modern civilian
cities, transport, government and services. It changes Hunter institutional
maturity, not the player's native level, rewards or a calendar lock on Cartenon.

The separate history implementation exposes
`NativeChronicleRuntime.configured(MinecraftServer)` and
`WorldChronicle.initialEra()`. `NativeStoryBridge.eraId` reads that configured
**starting era** when its classes are present. No history configuration, absent
optional Society, or an incompatible API returns no era; it never invents
Established as a default. `WorldChronicle.recognizedEra(regionUuid)` is the
separate regional-development view and is not fabricated by the story module.
Calamity, Transcendence and Divine remain proposed crisis/story progression
labels rather than extra saved-era ordinal values.

## What this adapter does and does not certify

`NativeStoryBridge.observe(ServerPlayer)` reports native snapshots only on the
server thread. The native SavedData accessors may load their existing
records or allocate an empty in-memory container; observation does not append
progress entries or mark native outcomes. The optional dungeon classes are
isolated behind a mod-presence check, so their absence leaves the core journal
usable. No authority, permission, rank, learned power, XP, currency, damage,
item, encounter settlement or System grant is performed by this bridge.

The GameTests use explicit native fixture setup to check independent flags,
unchanged native records, private gate audiences, instance identity, limited
local observation, physical return-hall admission and optional-provider absence. They do not simulate an
earned raid, attest initial-era world generation, or establish natural lost-gate
recovery. Those require their own native and rendered gameplay verification.
