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
| Mistaken rank evaluations | No ordinary reported-rank versus true-rank transition was verified in the inspected SLR/SLHS/expansion contracts. Searches for likely labels were followed by inspection of the gate rank, expiry, red-gate and dungeon definition paths; none supplied a demonstrated mistaken-evaluation lifecycle. | **Not claimed complete.** A red-gate surprise or a stronger rank-star enemy is not evidence of a persisted mistaken public assessment. A compatible native assessment/display hook and gameplay proof are still required if this variation is enabled. |
| Hidden double dungeons | The expansion contains `trial.StatueTrialHandler`, `StatueTrialData`, `CommandmentsTabletItem`, trial entry, architectural scenes, statue waves and story progression. It provides explicit `/slrdungeons trial enter` entry. | This is verified native **story/trial content**, not proof of an ordinary hidden non-puzzle second chamber. The addon does not silently substitute the statue puzzle for the roadmap's non-puzzle ordinary-dungeon requirement. That general variation remains unverified. |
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

`FIRE`, `ROAD_ACCIDENT`, and `ESCAPED_MONSTER` domain categories do not, by themselves,
prove automatic incident producers or dedicated fire-suppression gameplay. The
currently connected autonomous producer is the native gate-break lifecycle.
That distinction must remain visible in the overall acceptance matrix.

## Reproducing the audit

Run `javap -p -c -classpath <exact-jar> <fully-qualified-class>` against the class
names above, and verify the artifact hashes before comparing signatures. The
development toolchain uses the official 1.21.1 names; the mixin configuration is
`addon/src/main/resources/huntersgates.society.mixins.json`. Relevant addon sources
are in `citylife/` and `society/mixin/City*`.

The native tests are disposable integration fixtures. They must not be relabeled
as proof of natural world generation, ordinary fresh-world distribution, or
rendered full gameplay.
