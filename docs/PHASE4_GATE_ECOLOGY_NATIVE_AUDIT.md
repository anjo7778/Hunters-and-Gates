# Phase 4 gate ecology: exact native ownership and remaining acceptance

This is an audit of the development runtime, not a declaration that every Phase 4
ecology requirement has passed gameplay acceptance. The addon retains the native
gate, dungeon, reservation, combat outcome and reward owners. It attaches civilian
consequences and transport to committed native events.

## Inspected artifacts

| Artifact | SHA-256 |
|---|---|
| `SLR1.3.3.jar` | `06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb` |
| `SLHS-1.0.11.jar` | `f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd` |
| `slrdungeons-0.34.1-beta.jar` | `e11c44be97e7461913a83a6223432a6bf7377db1b33e27e466540ad3fe21b197` |

Evidence below comes from the actual class files, inspected with JDK 21
`javap -p -c`, including the invoked methods and persisted field names. Merely
finding a class name or a text string was not treated as proof of a feature.

## Coverage matrix

| Accepted requirement | Verified native implementation | Addon connection / acceptance boundary |
|---|---|---|
| Lifespans and deadlines | SLHS `compat.GateTimeCompatibility.gateLifetimeTicks()` multiplies the resolved server-tick day length by **10**. Its `PortalPerTickProcedureMixin` replaces the SLR lifetime constant and checks persisted `PortalLife` against that lifetime. Better Days configuration is explicitly interpreted by the native compatibility class. | Preserve that clock. The addon does not add a wall-clock expiry or another daily scheduler. Source audit confirms behavior; a fresh-world deadline playthrough is a separate acceptance item. |
| Native dungeon breaks | SLR `procedures.PortalPerTickProcedure` calls `GateBreakChanceProcedure.shouldBreak`. SLHS `PortalPerTickProcedureMixin` calls `GateBreakResponseManager.observeExpiredGate` at expiration. Expansion `DungeonBreakHandler.onGateTick` handles `DatapackGateEntity`, checks `PortalLife`, and guards repeated handling with `slrdungeons_broken`. | `CityGateBreakMixin` observes the native `tagEscapedMob` return, creating one idempotent city incident for the native incident UUID. It observes `resolveIncident` only after native resolution. No addon-generated duplicate gate or artificial win is introduced. |
| Actual break response | SLHS `GateBreakResponseManager.ensureResponse`, `driveCombat`, `resolveIncident`, operation recording and injury processing are native. Escapees carry `hs_gate_break_id`, rank, gate name and origin coordinates. `discoverPersistedBreaks` reconstructs incident membership from those entity tags. | Existing employees evacuate/treat civilians and dispatch finite zero-fare emergency trips. Source-owned road closures, native resolution and reconstruction are connected. `CityHunterEmergencyTravelMixin` makes selected native responders travel before the native anchor/targeting step proceeds. |
| Red gates | SLR has the native `RedGateEntity` and `SnowRedGateArenaManager`. Expansion `world.event.SurpriseRedGates` persists a `Decision` under a gate/dungeon key through `Answers`; `RedGateRuntime` applies native modifiers to dungeon mobs. Native gamerules include `slrSurpriseRedGates`, `slrSurpriseRedGatePercent`, and red-gate modifier controls. | Existing native generation/access/progression remains authoritative. A chance-based surprise decision is not replaced with a second addon roll. Source audit establishes the paths; a naturally generated surprise/red-gate journey is still separate rendered acceptance. |
| Mistaken rank evaluations | SLHS `GateEntryManager.buildSnapshot` computes actual-rank power, readiness and fare before returning the public snapshot. `confirmActiveEntry` commits the existing native occupancy and entry before returning. There was no separate upstream public-assessment record. | `GateAssessmentMixin` projects the separate persisted `huntersgates:gate_assessment` record after the native calculation. An eligible newly assessed gate has a deterministic 1-in-32 chance to be reported one rank lower. Native confirmation records the actual rank, observing player and tick once; native rank, fee, readiness and reward state remain authoritative. The new native regression covers this transition and native entity save/load; execution status is recorded below. |
| Hidden double dungeons | SLR's actual `DungeonDataManager`, `DungeonRuntimeGenerator`, `DatapackDungeonGateHandler` and `DungeonEncounterRuntime` support format-3 sequenced encounters and require **all** boss encounters to complete before native completion. The expansion's statue trial remains separate story/puzzle content. | The original `huntersgates:buried_annex` definition and generated structure contain two ordinary combat chambers. The existing native `GateSeeding.seedNear` operation substitutes it at 1-in-24 admitted D-rank locations; native frequency, cap, site allocation, gate binding and entry remain the owners. After the actual first boss death, the observer removes twelve authored seal blocks; the second native combat encounter and boss remain required. No statue puzzle, duplicate dungeon scheduler, custom clear or extra reward payment is used. |
| Escaped monsters and persistent threats | Expansion `DungeonBreakHandler` tags actual escapees and their escape time. Its `forgetOldEscapees` checks age 144,000 ticks and proximity within 160 blocks; camp members are excluded from that ordinary cleanup. `world.event.EscapeeCamps.noteBreak`, `pendingTick`, `form`, `enlist`, `campTick`, `grow`, `raid`, `reconcile`, `onJoin` and saved `CampData` implement bounded persistent camps and raids. | This is more than a one-time decorative spawn. It establishes native escape-to-camp persistence and subsequent raids. It does **not** prove arbitrary intercontinental migration or an addon country-wide monster population simulator. Native camp construction/protection behavior needs the same fresh-world protected-property review as other native world events. |

### Native chance policy that must remain explicit

`GateBreakChanceProcedure.shouldBreak` consults the maximum online player Hunter
rank. Gates at or below that rank can break directly; higher ranks use a
gap-based chance, a stored per-gate-family break-memory penalty, and a floor.
Story-introduction grace can prevent a break. SLHS also has a single-use
`hs_force_gate_break` override in its native mixin. The addon did not invent or
silently change these policies. They are not evidence that gate generation or
the whole world's rank distribution scales with the player.

## Dispatch integration

The pinned native runtime has three distinct dispatch paths:

1. `GateWorldRuntime.tryStartNpcRaid` pays the native guild operation cost,
   commits occupancy with `GateEntryManager.occupyForNpcGuild`, marks the native
   profiles, and starts a native live-raid timer. The addon attaches journeys
   after this successful commit. Its deferred resolution preserves the native
   duration and begins combat time after the participants arrive; it does not
   purchase or reserve the gate again.
2. `IndependentHunterWorldRuntime.setAnchor` previously moved a travelling
   profile's approach anchor directly near its assigned gate. The addon
   substitutes a journey for that travelling-only anchor update and defers the
   native due/near-gate checks while the attachment is pending. Local preparation
   and native raid ownership continue through the original runtime.
3. `GateBreakResponseManager` selects native responders and invokes
   `HunterPresenceManager.anchorProfileAt`. The addon returns pending until the
   responder's journey arrives; the native targeting/combat path then continues.

`HunterCityTravel` stores only an attachment: native Hunter UUID, native operation
or group UUID, entrance IDs, target, ticket, stage, checkpoint and native view UUID.
It uses the existing Society cycle and native `marketGold`. The actual native
`spawnAtAnchor`, `savePhysicalState` and `discardManaged` remain the physical
presence lifecycle. A physical passenger is the real `net.solocraft.entity.HunterEntity`.
The transport bridge keeps the exact existing view when boarding and preserves
its UUID across legitimate distant retirement/rematerialization.

## Civilian disaster and property boundary

The addon has native test evidence for independent civilian identities, native
save/load, employee and evacuee trips, finite emergency fares, conservation of
city money, overlapping source-owned road closures, hospital destinations,
resolution and recovery. Reconstruction records actual destroyed public block
states and replaces only loaded air after a delay, with a finite public budget.
It excludes protected private/leased properties, block entities, inventories and
replacement player blocks. The real explosion/reconstruction test checks a
private chest with possessions and a public replacement block explicitly.

The native gate-break lifecycle, actual native fire ticks, and actual native
vehicle collision transitions now supply distinct incident producers. An enum
or an elapsed civic cycle does not resolve any of these incidents.

### Actual fire response

`CityFireObservationMixin` observes the pinned vanilla `FireBlock.tick` entry.
`CityDisasterService.observedFire` accepts only a loaded, completed civic facility
with an existing property record. Player deeds, leased properties, and permanent
netherrack/magma hearth fires are excluded. Existing nearby reports are reused.
No random fire is created and no player structure is ignited by this service.

The existing Society/civilian pass assigns already employed firefighters and
medical workers, evacuates residents and creates the existing emergency trips.
The real firefighter Villager uses ordinary navigation after arriving at their
station. A visible fire requires that same living employee within six blocks and
line of sight; a routine label or absent view cannot extinguish it. The distant
lightweight worker advances its saved position by at most four blocks per civic
pass, only through loaded positions. Neither path requests new chunks.

Each suppression action removes one actual ordinary fire block and transfers
one gold from the incident country's finite public balance to the existing fire
station business. The 9 × 5 × 9 inspection is bounded; every affected horizontal
chunk must be loaded before absence of fire can resolve the incident. Suppression
rechecks private ownership/lease protection on each candidate block. It does not
replace building blocks, consume inventory, or award reconstruction for fire that
was never observed.

### Actual road accidents and recovery

`CityVehicleAccidentMixin` observes `AutomobileEntity.receiveVehicleCollisions`:
the native collision counter must newly transition to twelve and native measured
horizontal displacement must be at least 0.25 blocks. The first two spawn ticks
are excluded because native measured-position history has not settled. The
upstream routine already excludes its own hitboxes. Parked contact, ordinary
steering, a low-speed queue and a proximity roll cannot become accident evidence.
The incident source is the existing vehicle registration UUID and the loaded
body retains the incident UUID.

The existing transport owners halt the real native automobile, preserve the
original ticket and passenger identities, and preflight loaded local exits.
Private NPC and guild cars use the existing authenticated, paid roadside recovery
service. Player property retains explicit owner pickup/fare authorization.
Incident recovery proves the original registration, current native generation,
accident tag and saved source before excluding only its own road closure; another
incident or a manual closure remains effective. Stored native NBT contains the
original upgrades, UUID, wear, mileage and attached cargo. A missing/unloaded
entity alone is not a successful recovery.

Public recovery requires an actual assigned living police responder at the
scene, a completed loaded garage/parking/service destination, an existing
workshop business and a finite public fee transferred to that business. The
same observed scene responder remains present when their remote station chunk
is unloaded; the visibility check still requires a real nearby observer and
the existing density limit. The
native transport/recovery owner first preflights local exits and atomically
cancels the unfinished tickets. It refunds each existing account once; an
unboarded civilian retains their actual boarding approach. The same stopped
body stays at the scene while attendance or funding is missing. An accepted
recovery retires that body into exact native escrow and begins the saved timed
job. It remains `RECOVERING` until the paid route actually completes.
The incident resolves after actual
successful storage with native data and no loaded duplicate, or when the real
driver is observed clearing the scene. It never declares a missing vehicle
"recovered" merely because its chunk unloaded.

For public road freight, the actual parcel service preserves its original
serialized native item and components in the existing escrow. The interrupted
ticket can refund while the parcel remains `IN_TRANSIT` and unclaimable. A saved
attachment binds that parcel to the exact vehicle, incident and native generation.
Only a matching completed recovery receipt permits `RETURNED`, with collection
at the actual garage reached by the timed tow. The sender at the old departure
terminal and the original recipient cannot collect it there. The sender at the
recorded return terminal can claim the original stack once; the normal ticket
retirement and claim tombstone prevent another item or fare payout.

## Original hidden-dungeon asset and native ownership

`tools/generate_hidden_dungeon.py` deterministically generates the 29 × 9 × 47
Minecraft structure, four native SLR JSON resources, and
`asset-library/hidden-dungeon.json` with the structure's SHA-256. It uses only
Python's standard library and Minecraft block names. No upstream schematic,
scene, texture or source implementation is copied into the addon.

The two rooms have separate activation regions. The outer room has guards then
its warden; after that actual native boss dies, an ordinary passage opens to
the second room. Entering that room activates its stronger guards and keeper.
The native all-boss completion rule prevents the first boss from clearing the
instance. The observer only handles that first boss's death and selectively
removes the authored polished-deepslate seal, leaving other replacement blocks
and later player construction alone. SLR persists the instance, waves, real mob
UUIDs, participant set, clear and return-portal state.

Automatic selection runs only inside the existing native admitted seed call,
only for ordinary D-rank expansion offers, and only in an activated modern world.
It is deterministic by admitted location/world seed, so retrying a location or
opening a menu cannot reroll it. Other ranks and manual sigils retain their
original definitions. The native outward ordinary-gate announcement remains the
cover for the concealed variation; the saved actual dungeon binding is the
original addon definition.

## Added executable acceptance coverage

The following fixtures were added during the completion work. Their presence is
not a passing result; the consolidated run artifacts and
`PHASE4_ACCEPTANCE.md` record the executed result for the final source snapshot.

| Native fixture | Material behavior checked |
|---|---|
| `publicMistakenAssessmentPersistsWhileNativeRankFeesAndEntryRemainAuthoritative` | Transformed native snapshot, deterministic mistaken rank, unchanged actual-rank fee/power, native entry confirmation, one-time correction, entity save/load, preservation of future/malformed tags. |
| `actualFireDispatchRequiresPresentFundedFirefighterAndPreservesPrivateProperty` | Real native fire tick and deduplication, native wallet/deed protection, dispatch to a real employee, absent-worker refusal, actual loaded Villager suppression, exact conserved fee, private flame and chest preservation, native save/load. |
| `nativeTwoBossDungeonRevealsOrdinaryHiddenRoomWithoutEarlyClearOrDuplicateInstance` | Native reload validation and structure generation, real native guard/boss entities and deaths, seal reveal, separate second-room activation, native checkpoint, no first-boss clear, one final native instance, replacement-block preservation. |
| `nativeCollisionCreatesOneIncidentAndAuthorizedNpcRecoveryPreservesCargoAndOtherClosures` | Actual foreign native hitboxes, stationary-contact refusal, material displacement, deduplicated incident, original NPC funds, source/generation authorization, overlapping/manual closures, native cargo escrow, timed storage and incident outcome. |
| `realPublicBusCrashRequiresPaidAttendedRecoveryAndRefundsPassengersBesideOriginalVehicle` | Real bus and original passenger seats, safe local cancellation/refunds, reserved civilian body and boarding-anchor preservation, absent-responder and unfunded refusal, exact conserved public fee, overlapping/manual closures, timed native storage, exact cargo/UUID, no repeated fare or fee. |
| `crashedNativeFreightRetainsExactParcelUntilTimedRecoveryAndReturnsOnlyAtTheActualGarage` | Normal native parcel booking and exact fare, actual carrier collision, cancellation/refund with inaccessible escrow, saved vehicle/incident/generation binding, real responder and funded timed pickup, no early return, collection only by the sender at the actual recovery garage, exact worn/custom native stack and separate vehicle chest cargo, one claim. |

### Retained focused native recovery result

The three road-accident fixtures above passed together in the fresh-world
`focused-7` diagnostic: **3 tests, zero failures/errors/skips, 8.787 seconds**
of native test execution; the complete Gradle invocation exited successfully.
The retained [identity manifest](evidence/phase4-world-events-focused-7.json),
[native XML](evidence/phase4-world-events-focused-7.xml) and
[lossless compressed console log](evidence/phase4-world-events-focused-7.log.gz)
include source and compiled-class SHA-256 values.

That execution used production/helper source from
`54844ca2a6f6376dbcf7899f921a282f5f566018` plus the explicitly recorded modified
`NativeTransportWorldEventGameTests.java`. It is **not** a clean-commit result
for that earlier SHA, a complete native suite pass, or rendered gameplay
acceptance. Its runtime addon version was `0.5.0-alpha.3`; the subsequent
candidate version change is not attributed to this run.

The corrected fixture keeps a bounded 5-by-5 scene apron entity-ticking and
constructs its roads through the real generation kernel. Actual shallow
foreign hitbox contact and actual measured subject movement produce the
incident; parked contact is still rejected. Physics must bring the original
vehicle to rest before recovery. These are disposable fixture provisions,
released during cleanup, not production chunk tickets or bypasses of the
native stop, ownership, funding, passenger, cargo or closure checks.

## Reproducing the audit

Run `javap -p -c -classpath <exact-jar> <fully-qualified-class>` against the class
names above, and verify the artifact hashes before comparing signatures. The
development toolchain uses the official 1.21.1 names; the mixin configuration is
`addon/src/main/resources/huntersgates.society.mixins.json`. Relevant addon sources
are in `citylife/` and `society/mixin/City*`.

The native tests are disposable integration fixtures. They must not be relabeled
as proof of natural world generation, ordinary fresh-world distribution, or
rendered full gameplay.
